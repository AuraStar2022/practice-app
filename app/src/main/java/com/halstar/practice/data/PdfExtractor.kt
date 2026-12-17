package com.halstar.practice.data

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper

object PdfExtractor {
    fun extractText(context: Context, uri: Uri): String {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("无法打开 PDF 文件")
        return stream.use { input -> extractText(input) }
    }

    fun extractText(input: java.io.InputStream): String {
        PDDocument.load(input).use { doc ->
            if (doc.isEncrypted) {
                throw IllegalStateException("不支持加密的 PDF")
            }
            val stripper = PDFTextStripper()
            stripper.sortByPosition = true
            return stripper.getText(doc).trim()
        }
    }
}
