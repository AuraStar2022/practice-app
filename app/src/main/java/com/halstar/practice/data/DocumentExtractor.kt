package com.halstar.practice.data

import android.content.Context
import android.net.Uri
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.StringReader
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Extracts plain text from PDF, DOCX, or a ZIP containing PDF/DOCX files.
 * The content type is detected from the file name and, as a fallback, from the stream header.
 */
object DocumentExtractor {
    private val supportedExtension = Regex("(?i)\\.(pdf|docx|zip)$")

    fun displayBaseName(fileName: String): String =
        fileName.replace(supportedExtension, "").trim().ifBlank { "导入题库" }

    fun extractText(context: Context, uri: Uri, displayName: String): String {
        val lower = displayName.lowercase(Locale.ROOT)
        return when {
            lower.endsWith(".pdf") -> openOrThrow(context, uri).use { PdfExtractor.extractText(it) }
            lower.endsWith(".docx") -> openOrThrow(context, uri).use { extractDocx(it) }
            lower.endsWith(".zip") -> openOrThrow(context, uri).use { extractZip(it) }
            else -> extractDetected(context, uri)
        }
    }

    private fun openOrThrow(context: Context, uri: Uri): InputStream =
        context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("无法打开文件")

    private fun extractDetected(context: Context, uri: Uri): String {
        val header = openOrThrow(context, uri).use { input ->
            val bytes = ByteArray(8)
            val read = input.read(bytes)
            bytes.copyOf(read.coerceIn(0, bytes.size))
        }
        return when {
            header.size >= 4 && header[0] == '%'.code.toByte() && header[1] == 'P'.code.toByte() &&
                header[2] == 'D'.code.toByte() && header[3] == 'F'.code.toByte() ->
                openOrThrow(context, uri).use { PdfExtractor.extractText(it) }

            header.size >= 2 && header[0] == 'P'.code.toByte() && header[1] == 'K'.code.toByte() -> {
                val kind = openOrThrow(context, uri).use { input ->
                    ZipInputStream(input).use { zip ->
                        var hasDocumentXml = false
                        var hasSupportedFile = false
                        var entry = zip.nextEntry
                        while (entry != null) {
                            val name = entry.name.lowercase(Locale.ROOT)
                            if (!entry.isDirectory) {
                                if (name == "word/document.xml") hasDocumentXml = true
                                if (name.endsWith(".pdf") || name.endsWith(".docx")) hasSupportedFile = true
                            }
                            entry = zip.nextEntry
                        }
                        when {
                            hasDocumentXml -> "docx"
                            hasSupportedFile -> "zip"
                            else -> "unknown"
                        }
                    }
                }
                when (kind) {
                    "docx" -> openOrThrow(context, uri).use { extractDocx(it) }
                    "zip" -> openOrThrow(context, uri).use { extractZip(it) }
                    else -> throw IllegalStateException("压缩包里没有找到 PDF 或 DOCX 文件")
                }
            }

            else -> throw IllegalStateException("不支持的文件格式，请选择 PDF、DOCX 或 ZIP")
        }
    }

    fun extractDocx(input: InputStream): String {
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name.equals("word/document.xml", ignoreCase = true)) {
                    val xml = zip.readBytes().toString(Charsets.UTF_8)
                    val text = parseDocxXml(xml).trim()
                    if (text.isBlank()) throw IllegalStateException("DOCX 中没有可提取的文字")
                    return text
                }
                entry = zip.nextEntry
            }
        }
        throw IllegalStateException("无效的 DOCX 文件")
    }

    fun extractZip(input: InputStream): String {
        val parts = mutableListOf<String>()
        var firstError: String? = null
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val name = entry.name.lowercase(Locale.ROOT)
                    val supported = name.endsWith(".pdf") || name.endsWith(".docx")
                    if (supported) {
                        val bytes = zip.readBytes()
                        runCatching {
                            when {
                                name.endsWith(".pdf") -> PdfExtractor.extractText(ByteArrayInputStream(bytes))
                                else -> extractDocx(ByteArrayInputStream(bytes))
                            }
                        }.onSuccess { text ->
                            if (text.isNotBlank()) parts.add(text)
                        }.onFailure { error ->
                            if (firstError == null) firstError = error.message
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        if (parts.isEmpty()) {
            throw IllegalStateException(firstError ?: "压缩包里没有找到 PDF 或 DOCX 文件")
        }
        return parts.joinToString("\n\n")
    }

    private fun parseDocxXml(xml: String): String {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = false
        factory.isExpandEntityReferences = false
        val document = factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
        val builder = StringBuilder()
        collectElement(document.documentElement, builder)
        return builder.toString()
            .replace(Regex("[ \t]+\n"), "\n")
            .replace(Regex("\n{3,}"), "\n\n")
    }

    private fun collectElement(element: Element, builder: StringBuilder) {
        when (element.tagName.substringAfter(':')) {
            "t" -> {
                builder.append(element.textContent)
                return
            }

            "tab" -> builder.append('\t')
            "br", "cr" -> builder.append('\n')
            "p" -> {
                collectChildren(element, builder)
                builder.append('\n')
                return
            }

            "tc" -> {
                collectChildren(element, builder)
                builder.append('\t')
                return
            }

            "tr" -> {
                collectChildren(element, builder)
                builder.append('\n')
                return
            }
        }
        collectChildren(element, builder)
    }

    private fun collectChildren(element: Element, builder: StringBuilder) {
        var child = element.firstChild
        while (child != null) {
            if (child.nodeType == Node.ELEMENT_NODE) {
                collectElement(child as Element, builder)
            }
            child = child.nextSibling
        }
    }
}
