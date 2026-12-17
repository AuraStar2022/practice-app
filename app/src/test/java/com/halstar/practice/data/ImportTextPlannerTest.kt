package com.halstar.practice.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportTextPlannerTest {
    private val body = "这是本章的正文内容，包含若干道题目和答案，用于验证章节切分与分块逻辑。".repeat(3)
    private val body1 = "这是绪论章节的正文，包含若干道题目和答案。".repeat(4)
    private val body2 = "这是实践章节的正文，包含若干道题目和答案。".repeat(4)

    @Test
    fun splitsChaptersAndDropsTocFragments() {
        val text = """
            目录
            第一章 绪论 ........ 1
            第二章 实践 ........ 10
            第一章 绪论
            $body1
            第一章 绪论
            第二章 实践
            $body2
        """.trimIndent()
        val chapters = ImportTextPlanner.splitChapters(text, "导入题库")
        assertEquals(2, chapters.size)
        assertEquals("第一章 绪论", chapters[0].title)
        assertEquals("第二章 实践", chapters[1].title)
        assertTrue(chapters[0].text.contains("绪论章节的正文"))
        assertTrue(chapters[1].text.contains("实践章节的正文"))
        // A repeated running page header must not split the chapter again.
        assertEquals(1, chapters[0].text.lines().count { it.trim() == "第一章 绪论" })
    }

    @Test
    fun fallsBackToSingleChapterWhenNoHeadings() {
        val text = "这里没有任何章节标题，只有一整段题目和答案。" + body
        val chapters = ImportTextPlanner.splitChapters(text, "我的题库")
        assertEquals(1, chapters.size)
        assertEquals("我的题库", chapters[0].title)
        assertEquals(text.trim(), chapters[0].text)
    }

    @Test
    fun usesSectionsWhenThereAreNoChapterHeadings() {
        val text = """
            第一节 集合
            ${body}第一节集合正文
            第二节 函数
            ${body}第二节函数正文
        """.trimIndent()
        val chapters = ImportTextPlanner.splitChapters(text, "导入题库")
        assertEquals(2, chapters.size)
        assertEquals("第一节 集合", chapters[0].title)
        assertEquals("第二节 函数", chapters[1].title)
        assertTrue(chapters[0].text.contains("第一节集合正文"))
        assertTrue(chapters[1].text.contains("第二节函数正文"))
    }

    @Test
    fun keepsChapterOrderAndChunkOrder() {
        val longBody = "题目内容。".repeat(4000)
        val text = "第一章 长章节\n$longBody\n第二章 短章节\n$body"
        val chapters = ImportTextPlanner.splitChapters(text, "导入题库")
        val chunks = ImportTextPlanner.planChunks(chapters)
        assertTrue(chunks.size >= 3)
        assertEquals(chunks.map { it.chapterIndex }.sorted(), chunks.map { it.chapterIndex })
        val firstChapterChunks = chunks.filter { it.chapterIndex == 0 }
        assertTrue(firstChapterChunks.size >= 2)
        assertEquals(firstChapterChunks.indices.toList(), firstChapterChunks.map { it.chunkIndex })
        assertTrue(chunks.filter { it.chapterIndex == 1 }.all { it.chapterTitle == "第二章 短章节" })
    }
}
