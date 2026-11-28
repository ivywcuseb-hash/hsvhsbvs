package com.example.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.InputStreamReader
import java.util.zip.ZipInputStream

sealed interface ParsedDocumentPayload {
    data class ExtractedText(
        val fileName: String,
        val formatLabel: String,
        val contentText: String
    ) : ParsedDocumentPayload

    data class BinaryDocument(
        val fileName: String,
        val mimeType: String,
        val bytes: ByteArray
    ) : ParsedDocumentPayload
}

object DocumentParser {
    private const val MAX_DOCUMENT_BYTES = 18 * 1024 * 1024
    private const val MAX_EXTRACTED_CHARS = 85_000

    suspend fun parseUri(context: Context, uri: Uri): ParsedDocumentPayload = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val rawMime = resolver.getType(uri).orEmpty()
        var fileName = "مستند"
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    fileName = cursor.getString(idx) ?: fileName
                }
            }
        }

        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("تعذر فتح الملف المختار.")
        if (bytes.size > MAX_DOCUMENT_BYTES) {
            throw IllegalArgumentException("حجم الملف يتجاوز الحد الأقصى المسموح به (18 ميجابايت).")
        }

        val lowerName = fileName.lowercase()
        val isDocx = rawMime == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" ||
            lowerName.endsWith(".docx")
        val isLegacyDoc = rawMime == "application/msword" || lowerName.endsWith(".doc")
        val isPdf = rawMime == "application/pdf" || lowerName.endsWith(".pdf")
        val isTextLike = rawMime.startsWith("text/") ||
            rawMime == "application/json" ||
            rawMime == "application/xml" ||
            listOf(
                ".txt", ".md", ".csv", ".json", ".xml", ".kt", ".java", ".py",
                ".js", ".ts", ".html", ".css", ".dart", ".sql", ".cpp", ".c", ".yaml", ".yml"
            ).any { lowerName.endsWith(it) }

        when {
            isDocx -> {
                val text = extractDocxText(bytes)
                if (text.isBlank()) {
                    throw IllegalStateException("تعذر استخراج نص مقروء من ملف Word المختار.")
                }
                ParsedDocumentPayload.ExtractedText(
                    fileName = fileName,
                    formatLabel = "Word (.docx)",
                    contentText = text.take(MAX_EXTRACTED_CHARS)
                )
            }
            isLegacyDoc -> {
                val fallback = extractPrintableLegacyDocStrings(bytes)
                if (fallback.isBlank()) {
                    throw IllegalStateException("ملفات .doc القديمة ثنائية؛ يرجى حفظ الملف بصيغة .docx أو .pdf لتحليله بدقة.")
                }
                ParsedDocumentPayload.ExtractedText(
                    fileName = fileName,
                    formatLabel = "Word (.doc)",
                    contentText = fallback.take(MAX_EXTRACTED_CHARS)
                )
            }
            isTextLike -> {
                val text = bytes.toString(Charsets.UTF_8).trim()
                if (text.isBlank()) {
                    throw IllegalStateException("الملف النصي فارغ.")
                }
                ParsedDocumentPayload.ExtractedText(
                    fileName = fileName,
                    formatLabel = "ملف نصي / برمجي",
                    contentText = text.take(MAX_EXTRACTED_CHARS)
                )
            }
            isPdf -> {
                ParsedDocumentPayload.BinaryDocument(
                    fileName = fileName,
                    mimeType = "application/pdf",
                    bytes = bytes
                )
            }
            else -> {
                val mime = rawMime.ifBlank { "application/octet-stream" }
                ParsedDocumentPayload.BinaryDocument(
                    fileName = fileName,
                    mimeType = mime,
                    bytes = bytes
                )
            }
        }
    }

    private fun extractDocxText(docxBytes: ByteArray): String {
        val sb = StringBuilder()
        ZipInputStream(ByteArrayInputStream(docxBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "word/document.xml") {
                    val xmlBytes = zis.readBytes()
                    parseWordDocumentXml(xmlBytes, sb)
                    break
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return sb.toString().replace(Regex("""\n{3,}"""), "\n\n").trim()
    }

    private fun parseWordDocumentXml(xmlBytes: ByteArray, out: StringBuilder) {
        val factory = XmlPullParserFactory.newInstance().apply {
            isNamespaceAware = false
        }
        val parser = factory.newPullParser()
        parser.setInput(InputStreamReader(ByteArrayInputStream(xmlBytes), Charsets.UTF_8))

        var eventType = parser.eventType
        var insideTextTag = false
        while (eventType != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name.orEmpty()
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when {
                        tag == "w:t" || tag.endsWith(":t") || tag == "t" -> insideTextTag = true
                        tag == "w:tab" || tag.endsWith(":tab") -> out.append('\t')
                        tag == "w:br" || tag.endsWith(":br") -> out.append('\n')
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideTextTag && !parser.text.isNullOrEmpty()) {
                        out.append(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    when {
                        tag == "w:t" || tag.endsWith(":t") || tag == "t" -> insideTextTag = false
                        tag == "w:p" || tag.endsWith(":p") -> out.append('\n')
                    }
                }
            }
            eventType = parser.next()
        }
    }

    private fun extractPrintableLegacyDocStrings(bytes: ByteArray): String {
        val decoded = bytes.toString(Charsets.UTF_8)
        val cleaned = decoded
            .filter { ch -> ch == '\n' || ch == ' ' || ch in '\u0020'..'\u007E' || ch in '\u0600'..'\u06FF' }
            .replace(Regex("""[^\p{L}\p{N}\s.,:;!?؟،\-_/()\[\]]{3,}"""), "\n")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()
        return if (cleaned.length >= 24) cleaned else ""
    }
}
