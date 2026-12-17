package com.halstar.practice.data

data class ImportChapter(
    val title: String,
    val text: String,
)

data class ImportChunk(
    val chapterIndex: Int,
    val chapterTitle: String,
    val chunkIndex: Int,
    val text: String,
)

/**
 * Splits a long extracted document into chapters (each becomes one project) and then into
 * AI-sized chunks. It is intentionally conservative: only short, heading-like lines start a
 * new chapter, repeated page headers are ignored, and almost-empty table-of-contents entries
 * are dropped.
 */
object ImportTextPlanner {
    private const val MAX_HEADING_LENGTH = 80
    private const val MIN_CHAPTER_BODY_CHARS = 20
    private const val MIN_PREAMBLE_CHARS = 60

    private val mainHeadingPatterns = listOf(
        Regex("^第\\s*[一二三四五六七八九十百千万零〇两0-9]+\\s*(章|篇|讲|单元|部分)\\s*.*$"),
        Regex("^(专题|模块)\\s*[一二三四五六七八九十百千万零〇两0-9]+\\s*.*$"),
        Regex("^(Chapter|Unit|Part)\\s+([0-9]+|[IVXLCDM]+)\\b.*$", RegexOption.IGNORE_CASE),
        Regex("^(绪论|导论|引言)(\\s*[:：].*|\\s+.*)?$"),
    )

    private val sectionHeadingPatterns = listOf(
        Regex("^第\\s*[一二三四五六七八九十百千万零〇两0-9]+\\s*节\\s*.*$"),
    )

    private val trailingPageNumber = Regex("(\\s+[·.…]+\\s*|\\s+|[·.…]+)\\d{1,4}$")

    fun splitChapters(rawText: String, fallbackTitle: String): List<ImportChapter> {
        val normalized = rawText.replace("\r\n", "\n").replace('\r', '\n')
        if (normalized.isBlank()) return emptyList()
        val fallback = fallbackTitle.trim().ifBlank { "导入题库" }
        val lines = normalized.split('\n')
        val patterns = when {
            lines.any { headingTitle(it, mainHeadingPatterns) != null } -> mainHeadingPatterns
            lines.any { headingTitle(it, sectionHeadingPatterns) != null } -> sectionHeadingPatterns
            else -> return listOf(ImportChapter(fallback, normalized.trim()))
        }

        val chapters = mutableListOf<ImportChapter>()
        val preamble = StringBuilder()
        val body = StringBuilder()
        var currentTitle: String? = null
        var currentNormalized: String? = null

        fun flushChapter() {
            val title = currentTitle ?: return
            val content = body.toString().trim()
            if (content.length >= MIN_CHAPTER_BODY_CHARS) {
                chapters.add(ImportChapter(title, "$title\n$content"))
            }
            currentTitle = null
            currentNormalized = null
            body.clear()
        }

        for (rawLine in lines) {
            val heading = headingTitle(rawLine, patterns)
            if (heading != null) {
                val normalizedTitle = normalizeTitle(heading)
                if (currentTitle != null && normalizedTitle == currentNormalized) {
                    // Repeated running page header; keep the chapter going without duplicating it.
                    continue
                }
                flushChapter()
                currentTitle = heading
                currentNormalized = normalizedTitle
                body.clear()
                continue
            }
            if (currentTitle == null) {
                preamble.append(rawLine).append('\n')
            } else {
                body.append(rawLine).append('\n')
            }
        }
        flushChapter()

        val result = mutableListOf<ImportChapter>()
        val preambleText = preamble.toString().trim()
        if (chapters.isNotEmpty() && preambleText.length >= MIN_PREAMBLE_CHARS) {
            result.add(ImportChapter(fallback, preambleText))
        }
        result.addAll(chapters)
        return if (result.isEmpty()) {
            listOf(ImportChapter(fallback, normalized.trim()))
        } else {
            result
        }
    }

    fun planChunks(chapters: List<ImportChapter>): List<ImportChunk> {
        val chunks = mutableListOf<ImportChunk>()
        chapters.forEachIndexed { chapterIndex, chapter ->
            val chapterChunks = AiImporter.chunkText(chapter.text)
            chapterChunks.forEachIndexed { chunkIndex, text ->
                chunks.add(
                    ImportChunk(
                        chapterIndex = chapterIndex,
                        chapterTitle = chapter.title,
                        chunkIndex = chunkIndex,
                        text = text,
                    ),
                )
            }
        }
        return chunks
    }

    private fun headingTitle(line: String, patterns: List<Regex>): String? {
        val trimmed = line.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_HEADING_LENGTH) return null
        if (trimmed.any { it in "。！？!?；;" }) return null
        if (patterns.none { it.matches(trimmed) }) return null
        val cleaned = trimmed
            .replace(Regex("\\s+"), " ")
            .replace(trailingPageNumber, "")
            .trim()
        return cleaned.ifEmpty { trimmed }
    }

    private fun normalizeTitle(title: String): String =
        title.lowercase().replace(Regex("[\\s:：·.…]+"), "")
}
