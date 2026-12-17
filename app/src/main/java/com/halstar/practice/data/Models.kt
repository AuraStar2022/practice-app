package com.halstar.practice.data

enum class QuestionType(val key: String, val label: String, val autoGradable: Boolean) {
    SINGLE_CHOICE("single_choice", "单选", true),
    MULTIPLE_CHOICE("multiple_choice", "多选", true),
    TRUE_FALSE("true_false", "判断", true),
    FILL_BLANK("fill_blank", "填空", true),
    JUDGMENT_EXPLAIN("judgment_explain", "判断说明", false),
    SHORT_ANSWER("short_answer", "简答", false),
    ESSAY("essay", "论述", false);

    companion object {
        fun fromKey(key: String?): QuestionType =
            entries.firstOrNull { it.key == key } ?: SHORT_ANSWER
    }
}

enum class MasteryState {
    UNANSWERED,
    UNMASTERED,
    MASTERED,
}

data class QuestionDraft(
    val type: QuestionType,
    val stem: String,
    val options: List<String>,
    val answers: List<String>,
    val explanation: String = "",
)

data class Question(
    val id: Long,
    val projectId: Long,
    val type: QuestionType,
    val stem: String,
    val options: List<String>,
    val answers: List<String>,
    val explanation: String,
    val order: Int,
    val mastered: Boolean = false,
    val attempts: Int = 0,
    val correctAttempts: Int = 0,
    val firstAttempted: Boolean = false,
    val firstCorrect: Boolean = false,
    val viewedAnswer: Boolean = false,
    val projectName: String = "",
    val subjectName: String = "",
) {
    val isAutoGradable: Boolean
        get() = when (type) {
            QuestionType.SINGLE_CHOICE,
            QuestionType.MULTIPLE_CHOICE,
            QuestionType.TRUE_FALSE -> answers.isNotEmpty() && options.size >= 2
            QuestionType.FILL_BLANK -> answers.isNotEmpty()
            else -> false
        }

    val masteryState: MasteryState
        get() = when {
            mastered -> MasteryState.MASTERED
            attempts > 0 || viewedAnswer -> MasteryState.UNMASTERED
            else -> MasteryState.UNANSWERED
        }
}

data class SubjectInfo(val id: Long, val name: String, val builtin: Boolean)

data class ProjectInfo(
    val id: Long,
    val subjectId: Long,
    val name: String,
    val builtin: Boolean,
    val total: Int,
    val mastered: Int,
    val unanswered: Int,
    val subjectName: String,
)

data class SubjectWithProjects(
    val subject: SubjectInfo,
    val projects: List<ProjectInfo>,
) {
    val total: Int get() = projects.sumOf { it.total }
    val mastered: Int get() = projects.sumOf { it.mastered }
    val unanswered: Int get() = projects.sumOf { it.unanswered }
    val unmastered: Int get() = (total - mastered - unanswered).coerceAtLeast(0)
}

data class ProjectDetail(
    val project: ProjectInfo,
    val questions: List<Question>,
)

data class StatBucket(
    val name: String,
    val parent: String = "",
    val total: Int,
    val mastered: Int,
    val unmastered: Int,
    val unanswered: Int,
    val attempts: Int,
    val correct: Int,
)

data class TypeStat(
    val type: QuestionType,
    val total: Int,
    val mastered: Int,
    val unmastered: Int,
    val unanswered: Int,
    val attempts: Int,
    val correct: Int,
)

data class DayStat(val label: String, val attempts: Int, val correct: Int)

data class ExamRecord(
    val id: Long,
    val projectId: Long,
    val subjectId: Long = 0L,
    val scopeType: String = "project",
    val title: String = "",
    val projectName: String,
    val subjectName: String,
    val startedAt: Long,
    val finishedAt: Long,
    val totalQuestions: Int,
    val objectiveTotal: Int,
    val objectiveCorrect: Int,
    val subjectiveTotal: Int,
    val subjectiveMarked: Int,
    val subjectiveCorrect: Int,
    val userDurationSec: Int,
)

data class StatsSummary(
    val totalQuestions: Int,
    val mastered: Int,
    val unmastered: Int,
    val unanswered: Int,
    val covered: Int,
    val totalAttempts: Int,
    val totalCorrect: Int,
    val firstAttempted: Int,
    val firstCorrect: Int,
    val subjectStats: List<StatBucket>,
    val projectStats: List<StatBucket>,
    val typeStats: List<TypeStat>,
    val daily: List<DayStat>,
    val exams: List<ExamRecord>,
    val examCount: Int = exams.size,
)

data class AiSettings(
    val mode: String = MODE_DEEPSEEK,
    val baseUrl: String = DEFAULT_DEEPSEEK_BASE,
    val model: String = DEFAULT_DEEPSEEK_MODEL,
    val hasApiKey: Boolean = false,
) {
    companion object {
        const val MODE_DEEPSEEK = "deepseek"
        const val MODE_CUSTOM = "custom"
        const val DEFAULT_DEEPSEEK_BASE = "https://api.deepseek.com/v1"
        const val DEFAULT_DEEPSEEK_MODEL = "deepseek-flash"
        const val DEFAULT_CUSTOM_BASE = "https://api.openai.com/v1"
        const val DEFAULT_CUSTOM_MODEL = "gpt-4o-mini"
    }
}

data class ExamOptions(
    val shuffle: Boolean = true,
    val sampleMode: String = "all",
    val sampleValue: Int = 0,
)
