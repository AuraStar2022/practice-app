package com.halstar.practice.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiImporterTest {
    @Test
    fun parsesFencedJsonAndNormalizesQuestionTypes() {
        val response = """
            ```json
            {"questions":[
              {"type":"single_choice","stem":"1. 下列正确的是？","options":["A. 甲","B. 乙"],"answers":["A"]},
              {"type":"multiple_choice","stem":"多选题","options":["甲","乙","丙"],"answers":["A","C"]},
              {"type":"true_false","stem":"判断","options":["正确","错误"],"answers":["正确"]},
              {"type":"short_answer","stem":"请简述知识点","options":[],"answers":["原文知识点"]}
            ]}
            ```
        """.trimIndent()
        val parsed = AiImporter.parseQuestions(response)
        assertEquals(4, parsed.size)
        assertEquals(QuestionType.SINGLE_CHOICE, parsed[0].type)
        assertEquals(listOf("甲", "乙"), parsed[0].options)
        assertEquals(listOf("A"), parsed[0].answers)
        assertEquals(listOf("A", "C"), parsed[1].answers)
        assertEquals(QuestionType.TRUE_FALSE, parsed[2].type)
        assertEquals(listOf("A"), parsed[2].answers)
        assertEquals(QuestionType.SHORT_ANSWER, parsed[3].type)
        assertEquals(listOf("原文知识点"), parsed[3].answers)
    }

    @Test
    fun keepsMissingAnswersEmptyInsteadOfFabricatingThem() {
        val response = """{"questions":[{"type":"single_choice","stem":"没有答案","options":["甲","乙"],"answers":[]}]}"""
        val parsed = AiImporter.parseQuestions(response)
        assertEquals(1, parsed.size)
        assertTrue(parsed[0].answers.isEmpty())
    }

    @Test
    fun acceptsChineseTypeLabelsAndDropsOptionPrefixes() {
        val response = """{"questions":[{"type":"多项选择题","stem":"多选题","options":["A. 选项一","B. 选项二","C. 选项三"],"answers":"AB"}]}"""
        val parsed = AiImporter.parseQuestions(response)
        assertEquals(QuestionType.MULTIPLE_CHOICE, parsed[0].type)
        assertEquals(listOf("选项一", "选项二", "选项三"), parsed[0].options)
        assertEquals(listOf("A", "B"), parsed[0].answers)
    }

    @Test
    fun acceptsBooleanAnswerForTrueFalse() {
        val response = """{"questions":[{"type":"判断题","stem":"这是一道判断题","options":["正确","错误"],"answer":true}]}"""
        val parsed = AiImporter.parseQuestions(response)
        assertEquals(QuestionType.TRUE_FALSE, parsed[0].type)
        assertEquals(listOf("A"), parsed[0].answers)
    }

    @Test
    fun splitsLongTextIntoBoundedChunks() {
        val text = (1..1200).joinToString("\n") { "第${it}行测试文本" }
        val chunks = AiImporter.chunkText(text)
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.length <= 5000 })
        assertTrue(chunks.all { it.isNotBlank() })
    }

    @Test
    fun rejectsInsecureCustomEndpoint() {
        val settings = AiSettings(
            mode = AiSettings.MODE_CUSTOM,
            baseUrl = "http://example.com/v1",
            model = "mock-model",
        )
        val failed = runCatching { AiImporter.endpoint(settings) }
        assertTrue(failed.isFailure)
        assertFalse(failed.exceptionOrNull()?.message.isNullOrBlank())
    }
}
