package com.halstar.practice.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ModelsTest {
    private fun question(
        mastered: Boolean = false,
        attempts: Int = 0,
        viewedAnswer: Boolean = false,
    ) = Question(
        id = 1,
        projectId = 1,
        type = QuestionType.SINGLE_CHOICE,
        stem = "测试题",
        options = listOf("甲", "乙"),
        answers = listOf("A"),
        explanation = "",
        order = 0,
        mastered = mastered,
        attempts = attempts,
        viewedAnswer = viewedAnswer,
    )

    @Test
    fun newQuestionIsUnanswered() {
        assertEquals(MasteryState.UNANSWERED, question().masteryState)
    }

    @Test
    fun answeredButNotMasteredIsUnmastered() {
        assertEquals(MasteryState.UNMASTERED, question(attempts = 1).masteryState)
    }

    @Test
    fun viewedAnswerIsUnmastered() {
        assertEquals(MasteryState.UNMASTERED, question(viewedAnswer = true).masteryState)
    }

    @Test
    fun masteredWinsOverAttempts() {
        assertEquals(MasteryState.MASTERED, question(mastered = true, attempts = 3).masteryState)
    }
}
