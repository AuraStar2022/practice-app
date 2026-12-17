package com.halstar.practice.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DocumentExtractorTest {
    private fun zipOf(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun docxWith(vararg paragraphs: String): ByteArray {
        val body = paragraphs.joinToString("") { text ->
            "<w:p><w:r><w:t>$text</w:t></w:r></w:p>"
        }
        val xml = """<?xml version="1.0" encoding="UTF-8"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>$body</w:body>
            </w:document>""".trimIndent()
        return zipOf("word/document.xml" to xml.toByteArray(Charsets.UTF_8))
    }

    @Test
    fun extractsParagraphsFromDocx() {
        val docx = docxWith("第一道题", "第二道题")
        val text = DocumentExtractor.extractDocx(ByteArrayInputStream(docx))
        assertTrue(text.contains("第一道题"))
        assertTrue(text.contains("第二道题"))
        assertTrue(text.indexOf("第一道题") < text.indexOf("第二道题"))
    }

    @Test
    fun extractsDocxEntriesInsideZipAndIgnoresOtherFiles() {
        val zip = zipOf(
            "a.docx" to docxWith("A题库"),
            "readme.txt" to "ignored".toByteArray(),
            "folder/b.docx" to docxWith("B题库"),
        )
        val text = DocumentExtractor.extractZip(ByteArrayInputStream(zip))
        assertTrue(text.contains("A题库"))
        assertTrue(text.contains("B题库"))
        assertTrue(text.indexOf("A题库") < text.indexOf("B题库"))
    }

    @Test
    fun derivesBaseNameForSupportedFormats() {
        assertEquals("期末题库", DocumentExtractor.displayBaseName("期末题库.pdf"))
        assertEquals("期末题库", DocumentExtractor.displayBaseName("期末题库.DOCX"))
        assertEquals("期末题库", DocumentExtractor.displayBaseName("期末题库.zip"))
    }
}
