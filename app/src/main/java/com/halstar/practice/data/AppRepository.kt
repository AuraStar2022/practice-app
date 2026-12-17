package com.halstar.practice.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.text.SimpleDateFormat

class AppRepository(context: Context) {
    private val appContext = context.applicationContext
    private val helper = QuizDbHelper(appContext)
    val settingsStore = SettingsStore(appContext)

    @Synchronized
    fun seedIfNeeded() {
        if (settingsStore.isBuiltinSeeded()) return
        val db = helper.writableDatabase
        val alreadyHasData = db.rawQuery("SELECT COUNT(*) FROM subjects", null).use { c ->
            c.moveToFirst()
            c.getInt(0) > 0
        }
        if (alreadyHasData) {
            // Upgrading from a version without the seeded flag: don't re-add deleted banks.
            settingsStore.markBuiltinSeeded()
            return
        }
        val bank = JSONObject(
            appContext.assets.open("builtin_bank.json").bufferedReader(Charsets.UTF_8).use { it.readText() },
        )
        val subjects = bank.optJSONArray("subjects") ?: JSONArray()
        db.beginTransaction()
        try {
            for (si in 0 until subjects.length()) {
                val subjectJson = subjects.optJSONObject(si) ?: continue
                val subjectName = subjectJson.optString("name").trim()
                if (subjectName.isEmpty()) continue
                val subjectId = db.insertOrThrow(
                    "subjects",
                    null,
                    ContentValues().apply {
                        put("name", subjectName)
                        put("builtin", 1)
                        put("sort_order", si)
                    },
                )
                val projects = subjectJson.optJSONArray("projects") ?: JSONArray()
                for (pi in 0 until projects.length()) {
                    val projectJson = projects.optJSONObject(pi) ?: continue
                    val projectName = projectJson.optString("name").trim()
                    if (projectName.isEmpty()) continue
                    val projectId = db.insertOrThrow(
                        "projects",
                        null,
                        ContentValues().apply {
                            put("subject_id", subjectId)
                            put("name", projectName)
                            put("builtin", 1)
                            put("sort_order", pi)
                            put("created_at", System.currentTimeMillis())
                        },
                    )
                    val questions = projectJson.optJSONArray("questions") ?: JSONArray()
                    for (qi in 0 until questions.length()) {
                        val q = questions.optJSONObject(qi) ?: continue
                        db.insertOrThrow(
                            "questions",
                            null,
                            ContentValues().apply {
                                put("project_id", projectId)
                                put("type", q.optString("type"))
                                put("stem", q.optString("stem"))
                                put("options", q.optJSONArray("options")?.toString() ?: "[]")
                                put("answers", q.optJSONArray("answers")?.toString() ?: "[]")
                                put("explanation", q.optString("explanation"))
                                put("sort_order", qi)
                            },
                        )
                    }
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        settingsStore.markBuiltinSeeded()
        db.close()
    }

    fun getSubjectsWithProjects(includeBuiltin: Boolean = true): List<SubjectWithProjects> {
        val db = helper.readableDatabase
        val subjects = mutableListOf<SubjectInfo>()
        db.rawQuery(
            "SELECT id, name, builtin FROM subjects ORDER BY sort_order, id",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                subjects.add(SubjectInfo(c.getLong(0), c.getString(1), c.getInt(2) == 1))
            }
        }
        val subjectNames = subjects.associate { it.id to it.name }
        val projectsBySubject = mutableMapOf<Long, MutableList<ProjectInfo>>()
        db.rawQuery(
            """
            SELECT p.id, p.subject_id, p.name, p.builtin,
                   COUNT(q.id) AS total,
                   COALESCE(SUM(CASE WHEN pr.mastered = 1 THEN 1 ELSE 0 END), 0) AS mastered,
                   COALESCE(SUM(CASE WHEN pr.mastered = 0
                       AND (COALESCE(pr.attempts, 0) > 0 OR COALESCE(pr.last_viewed_answer_at, 0) > 0)
                       THEN 1 ELSE 0 END), 0) AS unmastered
            FROM projects p
            LEFT JOIN questions q ON q.project_id = p.id
            LEFT JOIN progress pr ON pr.question_id = q.id
            GROUP BY p.id
            ORDER BY p.sort_order, p.id
            """.trimIndent(),
            null,
        ).use { c ->
            while (c.moveToNext()) {
                val subjectId = c.getLong(1)
                projectsBySubject.getOrPut(subjectId) { mutableListOf() }.add(
                    ProjectInfo(
                        id = c.getLong(0),
                        subjectId = subjectId,
                        name = c.getString(2),
                        builtin = c.getInt(3) == 1,
                        total = c.getInt(4),
                        mastered = c.getInt(5),
                        unanswered = c.getInt(4) - c.getInt(5) - c.getInt(6),
                        subjectName = subjectNames[subjectId] ?: "",
                    ),
                )
            }
        }
        val all = subjects.map { SubjectWithProjects(it, projectsBySubject[it.id] ?: emptyList()) }
        if (includeBuiltin) return all
        return all.mapNotNull { swp ->
            val visibleProjects = swp.projects.filter { !it.builtin }
            if (swp.subject.builtin && visibleProjects.isEmpty()) {
                null
            } else {
                SubjectWithProjects(swp.subject, visibleProjects)
            }
        }
    }

    fun getProjectDetail(projectId: Long): ProjectDetail? {
        val db = helper.readableDatabase
        val project = db.rawQuery(
            """
            SELECT p.id, p.subject_id, p.name, p.builtin, s.name
            FROM projects p JOIN subjects s ON s.id = p.subject_id
            WHERE p.id = ?
            """.trimIndent(),
            arrayOf(projectId.toString()),
        ).use { c ->
            if (!c.moveToFirst()) return null
            ProjectInfo(
                id = c.getLong(0),
                subjectId = c.getLong(1),
                name = c.getString(2),
                builtin = c.getInt(3) == 1,
                total = 0,
                mastered = 0,
                unanswered = 0,
                subjectName = c.getString(4),
            )
        }
        val questions = mutableListOf<Question>()
        db.rawQuery(
            """
            SELECT q.id AS q_id, q.project_id, q.type, q.stem, q.options, q.answers,
                   q.explanation, q.sort_order,
                   COALESCE(pr.mastered, 0) AS mastered,
                   COALESCE(pr.attempts, 0) AS attempts,
                   COALESCE(pr.correct_attempts, 0) AS correct_attempts,
                   COALESCE(pr.first_attempted, 0) AS first_attempted,
                   COALESCE(pr.first_correct, 0) AS first_correct,
                   CASE WHEN COALESCE(pr.last_viewed_answer_at, 0) > 0 THEN 1 ELSE 0 END AS viewed_answer
            FROM questions q
            LEFT JOIN progress pr ON pr.question_id = q.id
            WHERE q.project_id = ?
            ORDER BY q.sort_order, q.id
            """.trimIndent(),
            arrayOf(projectId.toString()),
        ).use { c ->
            while (c.moveToNext()) questions.add(c.toQuestion(includeNames = false))
        }
        return ProjectDetail(
            project = project.copy(
                total = questions.size,
                mastered = questions.count { it.masteryState == MasteryState.MASTERED },
                unanswered = questions.count { it.masteryState == MasteryState.UNANSWERED },
            ),
            questions = questions,
        )
    }

    fun getUnmasteredQuestions(subjectId: Long? = null): List<Question> {
        val db = helper.readableDatabase
        val out = mutableListOf<Question>()
        val subjectFilter = if (subjectId != null) "AND p.subject_id = ?" else ""
        val args = if (subjectId != null) arrayOf(subjectId.toString()) else null
        db.rawQuery(
            """
            SELECT q.id AS q_id, q.project_id, q.type, q.stem, q.options, q.answers,
                   q.explanation, q.sort_order,
                   COALESCE(pr.mastered, 0) AS mastered,
                   COALESCE(pr.attempts, 0) AS attempts,
                   COALESCE(pr.correct_attempts, 0) AS correct_attempts,
                   COALESCE(pr.first_attempted, 0) AS first_attempted,
                   COALESCE(pr.first_correct, 0) AS first_correct,
                   CASE WHEN COALESCE(pr.last_viewed_answer_at, 0) > 0 THEN 1 ELSE 0 END AS viewed_answer,
                   s.name AS subject_name, p.name AS project_name
            FROM questions q
            JOIN projects p ON p.id = q.project_id
            JOIN subjects s ON s.id = p.subject_id
            LEFT JOIN progress pr ON pr.question_id = q.id
            WHERE pr.mastered = 0
              AND (COALESCE(pr.attempts, 0) > 0 OR COALESCE(pr.last_viewed_answer_at, 0) > 0)
              $subjectFilter
            ORDER BY s.sort_order, s.id, p.sort_order, p.id, q.sort_order, q.id
            """.trimIndent(),
            args,
        ).use { c ->
            while (c.moveToNext()) out.add(c.toQuestion(includeNames = true))
        }
        return out
    }

    fun getSubjectQuestions(subjectId: Long): List<Question> {
        val db = helper.readableDatabase
        val out = mutableListOf<Question>()
        db.rawQuery(
            """
            SELECT q.id AS q_id, q.project_id, q.type, q.stem, q.options, q.answers,
                   q.explanation, q.sort_order,
                   COALESCE(pr.mastered, 0) AS mastered,
                   COALESCE(pr.attempts, 0) AS attempts,
                   COALESCE(pr.correct_attempts, 0) AS correct_attempts,
                   COALESCE(pr.first_attempted, 0) AS first_attempted,
                   COALESCE(pr.first_correct, 0) AS first_correct,
                   CASE WHEN COALESCE(pr.last_viewed_answer_at, 0) > 0 THEN 1 ELSE 0 END AS viewed_answer,
                   s.name AS subject_name, p.name AS project_name
            FROM questions q
            JOIN projects p ON p.id = q.project_id
            JOIN subjects s ON s.id = p.subject_id
            LEFT JOIN progress pr ON pr.question_id = q.id
            WHERE p.subject_id = ?
            ORDER BY p.sort_order, p.id, q.sort_order, q.id
            """.trimIndent(),
            arrayOf(subjectId.toString()),
        ).use { c ->
            while (c.moveToNext()) out.add(c.toQuestion(includeNames = true))
        }
        return out
    }

    fun recordAnswer(
        questionId: Long,
        correct: Boolean,
        mode: String,
        examSessionId: Long = 0L,
        timestamp: Long = System.currentTimeMillis(),
    ) {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            updateProgress(db, questionId, correct, mode, examSessionId, timestamp)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun markViewedAnswer(questionId: Long, timestamp: Long = System.currentTimeMillis()) {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            db.execSQL("INSERT OR IGNORE INTO progress(question_id, mastered) VALUES(?, 0)", arrayOf(questionId))
            db.execSQL(
                "UPDATE progress SET mastered = 0, last_viewed_answer_at = ? WHERE question_id = ?",
                arrayOf(timestamp, questionId),
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun createExamSession(
        projectId: Long,
        subjectId: Long,
        scopeType: String,
        title: String,
        startedAt: Long,
        finishedAt: Long,
        total: Int,
        objectiveTotal: Int,
        objectiveCorrect: Int,
        subjectiveTotal: Int,
        userDurationSec: Int,
    ): Long {
        val db = helper.writableDatabase
        return db.insertOrThrow(
            "exam_sessions",
            null,
            ContentValues().apply {
                put("project_id", projectId)
                put("subject_id", subjectId)
                put("scope_type", scopeType)
                put("title", title)
                put("started_at", startedAt)
                put("finished_at", finishedAt)
                put("total_questions", total)
                put("objective_total", objectiveTotal)
                put("objective_correct", objectiveCorrect)
                put("subjective_total", subjectiveTotal)
                put("subjective_marked", 0)
                put("subjective_correct", 0)
                put("user_duration_sec", userDurationSec)
            },
        )
    }

    fun recordExamSelfMark(
        questionId: Long,
        correct: Boolean,
        examSessionId: Long,
        timestamp: Long = System.currentTimeMillis(),
    ) {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            db.execSQL(
                "UPDATE exam_sessions SET subjective_marked = subjective_marked + 1, subjective_correct = subjective_correct + ? WHERE id = ?",
                arrayOf(if (correct) 1 else 0, examSessionId),
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun updateProgress(
        db: SQLiteDatabase,
        questionId: Long,
        correct: Boolean,
        mode: String,
        examSessionId: Long,
        timestamp: Long,
    ) {
        val nowCorrect = if (correct) 1 else 0
        var firstAttempted = 0
        var firstCorrect = 0
        db.rawQuery(
            "SELECT first_attempted, first_correct FROM progress WHERE question_id = ?",
            arrayOf(questionId.toString()),
        ).use { c ->
            if (c.moveToFirst()) {
                firstAttempted = c.getInt(0)
                firstCorrect = c.getInt(1)
            }
        }
        if (firstAttempted == 0) {
            firstAttempted = 1
            firstCorrect = nowCorrect
        }
        db.execSQL(
            "INSERT OR IGNORE INTO progress(question_id, mastered, first_attempted, first_correct, attempts, correct_attempts) VALUES(?, ?, ?, ?, 0, 0)",
            arrayOf<Any?>(questionId, nowCorrect, firstAttempted, firstCorrect),
        )
        db.execSQL(
            """
            UPDATE progress SET mastered = ?, first_attempted = ?, first_correct = ?,
                attempts = attempts + 1, correct_attempts = correct_attempts + ?, last_attempt_at = ?
            WHERE question_id = ?
            """.trimIndent(),
            arrayOf<Any?>(nowCorrect, firstAttempted, firstCorrect, nowCorrect, timestamp, questionId),
        )
        db.execSQL(
            "INSERT INTO attempts(question_id, correct, mode, exam_session_id, timestamp) VALUES(?, ?, ?, ?, ?)",
            arrayOf<Any?>(questionId, nowCorrect, mode, examSessionId, timestamp),
        )
    }

    fun getStats(excludeBuiltin: Boolean = false): StatsSummary {
        val db = helper.readableDatabase
        val builtinProjectFilter = if (excludeBuiltin) "AND p.builtin = 0" else ""
        var totalQuestions = 0
        var mastered = 0
        var unmastered = 0
        var covered = 0
        var totalAttempts = 0
        var totalCorrect = 0
        var firstAttempted = 0
        var firstCorrect = 0
        db.rawQuery(
            """
            SELECT COUNT(*) AS total,
                   COALESCE(SUM(CASE WHEN pr.mastered = 1 THEN 1 ELSE 0 END), 0) AS mastered,
                   COALESCE(SUM(CASE WHEN pr.mastered = 0
                       AND (COALESCE(pr.attempts, 0) > 0 OR COALESCE(pr.last_viewed_answer_at, 0) > 0)
                       THEN 1 ELSE 0 END), 0) AS unmastered,
                   COALESCE(SUM(CASE WHEN pr.attempts > 0 THEN 1 ELSE 0 END), 0) AS covered,
                   COALESCE(SUM(pr.attempts), 0) AS total_attempts,
                   COALESCE(SUM(pr.correct_attempts), 0) AS total_correct,
                   COALESCE(SUM(CASE WHEN pr.first_attempted = 1 THEN 1 ELSE 0 END), 0) AS first_attempted,
                   COALESCE(SUM(CASE WHEN pr.first_attempted = 1 AND pr.first_correct = 1 THEN 1 ELSE 0 END), 0) AS first_correct
            FROM questions q
            JOIN projects p ON p.id = q.project_id
            LEFT JOIN progress pr ON pr.question_id = q.id
            WHERE 1 = 1 $builtinProjectFilter
            """.trimIndent(),
            null,
        ).use { c ->
            if (c.moveToFirst()) {
                totalQuestions = c.getInt(0)
                mastered = c.getInt(1)
                unmastered = c.getInt(2)
                covered = c.getInt(3)
                totalAttempts = c.getInt(4)
                totalCorrect = c.getInt(5)
                firstAttempted = c.getInt(6)
                firstCorrect = c.getInt(7)
            }
        }
        val subjectStats = mutableListOf<StatBucket>()
        db.rawQuery(
            """
            SELECT s.name, COUNT(q.id), COALESCE(SUM(CASE WHEN pr.mastered = 1 THEN 1 ELSE 0 END), 0),
                   COALESCE(SUM(CASE WHEN pr.mastered = 0
                       AND (COALESCE(pr.attempts, 0) > 0 OR COALESCE(pr.last_viewed_answer_at, 0) > 0)
                       THEN 1 ELSE 0 END), 0),
                   COALESCE(SUM(pr.attempts), 0), COALESCE(SUM(pr.correct_attempts), 0)
            FROM subjects s
            LEFT JOIN projects p ON p.subject_id = s.id
            LEFT JOIN questions q ON q.project_id = p.id
            LEFT JOIN progress pr ON pr.question_id = q.id
            WHERE 1 = 1 $builtinProjectFilter
            GROUP BY s.id ORDER BY s.sort_order, s.id
            """.trimIndent(),
            null,
        ).use { c ->
            while (c.moveToNext()) {
                val total = c.getInt(1)
                if (excludeBuiltin && total == 0) continue
                val masteredCount = c.getInt(2)
                val unmasteredCount = c.getInt(3)
                subjectStats.add(
                    StatBucket(
                        name = c.getString(0),
                        parent = "",
                        total = total,
                        mastered = masteredCount,
                        unmastered = unmasteredCount,
                        unanswered = total - masteredCount - unmasteredCount,
                        attempts = c.getInt(4),
                        correct = c.getInt(5),
                    ),
                )
            }
        }
        val projectStats = mutableListOf<StatBucket>()
        db.rawQuery(
            """
            SELECT p.name, s.name, COUNT(q.id), COALESCE(SUM(CASE WHEN pr.mastered = 1 THEN 1 ELSE 0 END), 0),
                   COALESCE(SUM(CASE WHEN pr.mastered = 0
                       AND (COALESCE(pr.attempts, 0) > 0 OR COALESCE(pr.last_viewed_answer_at, 0) > 0)
                       THEN 1 ELSE 0 END), 0),
                   COALESCE(SUM(pr.attempts), 0), COALESCE(SUM(pr.correct_attempts), 0)
            FROM projects p
            JOIN subjects s ON s.id = p.subject_id
            LEFT JOIN questions q ON q.project_id = p.id
            LEFT JOIN progress pr ON pr.question_id = q.id
            WHERE 1 = 1 $builtinProjectFilter
            GROUP BY p.id ORDER BY s.sort_order, s.id, p.sort_order, p.id
            """.trimIndent(),
            null,
        ).use { c ->
            while (c.moveToNext()) {
                val total = c.getInt(2)
                val masteredCount = c.getInt(3)
                val unmasteredCount = c.getInt(4)
                projectStats.add(
                    StatBucket(
                        name = c.getString(0),
                        parent = c.getString(1),
                        total = total,
                        mastered = masteredCount,
                        unmastered = unmasteredCount,
                        unanswered = total - masteredCount - unmasteredCount,
                        attempts = c.getInt(5),
                        correct = c.getInt(6),
                    ),
                )
            }
        }
        val typeStats = mutableListOf<TypeStat>()
        db.rawQuery(
            """
            SELECT q.type, COUNT(*) AS total, COALESCE(SUM(CASE WHEN pr.mastered = 1 THEN 1 ELSE 0 END), 0),
                   COALESCE(SUM(CASE WHEN pr.mastered = 0
                       AND (COALESCE(pr.attempts, 0) > 0 OR COALESCE(pr.last_viewed_answer_at, 0) > 0)
                       THEN 1 ELSE 0 END), 0),
                   COALESCE(SUM(pr.attempts), 0), COALESCE(SUM(pr.correct_attempts), 0)
            FROM questions q
            JOIN projects p ON p.id = q.project_id
            LEFT JOIN progress pr ON pr.question_id = q.id
            WHERE 1 = 1 $builtinProjectFilter
            GROUP BY q.type
            """.trimIndent(),
            null,
        ).use { c ->
            while (c.moveToNext()) {
                val total = c.getInt(1)
                val masteredCount = c.getInt(2)
                val unmasteredCount = c.getInt(3)
                typeStats.add(
                    TypeStat(
                        type = QuestionType.fromKey(c.getString(0)),
                        total = total,
                        mastered = masteredCount,
                        unmastered = unmasteredCount,
                        unanswered = total - masteredCount - unmasteredCount,
                        attempts = c.getInt(4),
                        correct = c.getInt(5),
                    ),
                )
            }
        }
        typeStats.sortBy { it.type.ordinal }

        val daily = mutableListOf<DayStat>()
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        calendar.add(Calendar.DAY_OF_YEAR, -6)
        val startMillis = calendar.timeInMillis
        val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val labelFormat = SimpleDateFormat("MM-dd", Locale.US)
        val attemptMap = mutableMapOf<String, Pair<Int, Int>>()
        db.rawQuery(
            """
            SELECT a.timestamp, a.correct
            FROM attempts a
            JOIN questions q ON q.id = a.question_id
            JOIN projects p ON p.id = q.project_id
            WHERE a.timestamp >= ? AND a.mode != 'exam' AND a.exam_session_id = 0
            $builtinProjectFilter
            """.trimIndent(),
            arrayOf(startMillis.toString()),
        ).use { c ->
            while (c.moveToNext()) {
                val key = dayFormat.format(c.getLong(0))
                val old = attemptMap[key] ?: (0 to 0)
                attemptMap[key] = old.first + 1 to old.second + c.getInt(1)
            }
        }
        repeat(7) {
            val key = dayFormat.format(calendar.timeInMillis)
            val value = attemptMap[key] ?: (0 to 0)
            daily.add(DayStat(labelFormat.format(calendar.timeInMillis), value.first, value.second))
            calendar.add(Calendar.DAY_OF_YEAR, 1)
        }

        val exams = mutableListOf<ExamRecord>()
        db.rawQuery(
            """
            SELECT es.id, es.project_id, es.subject_id, es.scope_type, es.title,
                   COALESCE(p.name, ''), COALESCE(s.name, ''),
                   es.started_at, es.finished_at,
                   es.total_questions, es.objective_total, es.objective_correct,
                   es.subjective_total, es.subjective_marked, es.subjective_correct, es.user_duration_sec
            FROM exam_sessions es
            LEFT JOIN projects p ON p.id = es.project_id
            LEFT JOIN subjects s ON s.id = CASE
                WHEN es.scope_type = 'subject' THEN es.subject_id
                ELSE COALESCE(p.subject_id, es.subject_id)
            END
            WHERE 1 = 1
            ${if (excludeBuiltin) "AND COALESCE(s.builtin, 0) = 0 AND COALESCE(p.builtin, 0) = 0" else ""}
            ORDER BY es.finished_at DESC LIMIT 50
            """.trimIndent(),
            null,
        ).use { c ->
            while (c.moveToNext()) {
                exams.add(
                    ExamRecord(
                        id = c.getLong(0),
                        projectId = c.getLong(1),
                        subjectId = c.getLong(2),
                        scopeType = c.getString(3),
                        title = c.getString(4),
                        projectName = c.getString(5),
                        subjectName = c.getString(6),
                        startedAt = c.getLong(7),
                        finishedAt = c.getLong(8),
                        totalQuestions = c.getInt(9),
                        objectiveTotal = c.getInt(10),
                        objectiveCorrect = c.getInt(11),
                        subjectiveTotal = c.getInt(12),
                        subjectiveMarked = c.getInt(13),
                        subjectiveCorrect = c.getInt(14),
                        userDurationSec = c.getInt(15),
                    ),
                )
            }
        }
        val examCountSql = if (excludeBuiltin) {
            """
            SELECT COUNT(*)
            FROM exam_sessions es
            LEFT JOIN projects p ON p.id = es.project_id
            LEFT JOIN subjects s ON s.id = CASE
                WHEN es.scope_type = 'subject' THEN es.subject_id
                ELSE COALESCE(p.subject_id, es.subject_id)
            END
            WHERE COALESCE(s.builtin, 0) = 0 AND COALESCE(p.builtin, 0) = 0
            """.trimIndent()
        } else {
            "SELECT COUNT(*) FROM exam_sessions"
        }
        val examCount = db.rawQuery(examCountSql, null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }

        return StatsSummary(
            totalQuestions = totalQuestions,
            mastered = mastered,
            unmastered = unmastered,
            unanswered = totalQuestions - mastered - unmastered,
            covered = covered,
            totalAttempts = totalAttempts,
            totalCorrect = totalCorrect,
            firstAttempted = firstAttempted,
            firstCorrect = firstCorrect,
            subjectStats = subjectStats,
            projectStats = projectStats,
            typeStats = typeStats,
            daily = daily,
            exams = exams,
            examCount = examCount,
        )
    }

    fun createSubject(name: String): Long {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "学科名不能为空" }
        val db = helper.writableDatabase
        val sortOrder = db.rawQuery("SELECT COALESCE(MAX(sort_order), -1) + 1 FROM subjects", null).use { c ->
            c.moveToFirst()
            c.getInt(0)
        }
        return db.insertOrThrow(
            "subjects",
            null,
            ContentValues().apply {
                put("name", trimmed)
                put("builtin", 0)
                put("sort_order", sortOrder)
            },
        )
    }

    fun renameSubject(id: Long, name: String) {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "学科名不能为空" }
        helper.writableDatabase.update("subjects", ContentValues().apply { put("name", trimmed) }, "id = ?", arrayOf(id.toString()))
    }

    fun deleteSubject(id: Long) {
        val builtin = helper.readableDatabase.rawQuery(
            "SELECT builtin FROM subjects WHERE id = ?",
            arrayOf(id.toString()),
        ).use { c -> c.moveToFirst() && c.getInt(0) == 1 }
        check(!builtin) { "内置学科不能删除，可以在设置里隐藏内置题库" }
        helper.writableDatabase.delete("subjects", "id = ?", arrayOf(id.toString()))
    }

    fun createProject(subjectId: Long, name: String): Long {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "项目名不能为空" }
        val db = helper.writableDatabase
        val sortOrder = db.rawQuery(
            "SELECT COALESCE(MAX(sort_order), -1) + 1 FROM projects WHERE subject_id = ?",
            arrayOf(subjectId.toString()),
        ).use { c ->
            c.moveToFirst()
            c.getInt(0)
        }
        return db.insertOrThrow(
            "projects",
            null,
            ContentValues().apply {
                put("subject_id", subjectId)
                put("name", trimmed)
                put("builtin", 0)
                put("sort_order", sortOrder)
                put("created_at", System.currentTimeMillis())
            },
        )
    }

    fun renameProject(id: Long, name: String) {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "项目名不能为空" }
        helper.writableDatabase.update("projects", ContentValues().apply { put("name", trimmed) }, "id = ?", arrayOf(id.toString()))
    }

    fun deleteProject(id: Long) {
        val builtin = helper.readableDatabase.rawQuery(
            "SELECT builtin FROM projects WHERE id = ?",
            arrayOf(id.toString()),
        ).use { c -> c.moveToFirst() && c.getInt(0) == 1 }
        check(!builtin) { "内置题库不能删除，可以在设置里隐藏内置题库" }
        helper.writableDatabase.delete("projects", "id = ?", arrayOf(id.toString()))
    }

    fun createProjectWithQuestions(subjectId: Long, name: String, questions: List<QuestionDraft>): Long {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "项目名不能为空" }
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            val projectId = insertProjectWithQuestions(db, subjectId, trimmed, questions)
            db.setTransactionSuccessful()
            return projectId
        } finally {
            db.endTransaction()
        }
    }

    fun createSubjectWithProjectWithQuestions(
        subjectName: String,
        projectName: String,
        questions: List<QuestionDraft>,
    ): Pair<Long, Long> {
        val trimmedSubject = subjectName.trim()
        require(trimmedSubject.isNotEmpty()) { "学科名不能为空" }
        val trimmedProject = projectName.trim()
        require(trimmedProject.isNotEmpty()) { "项目名不能为空" }
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            val subjectSort = db.rawQuery("SELECT COALESCE(MAX(sort_order), -1) + 1 FROM subjects", null).use { c ->
                c.moveToFirst()
                c.getInt(0)
            }
            val subjectId = db.insertOrThrow(
                "subjects",
                null,
                ContentValues().apply {
                    put("name", trimmedSubject)
                    put("builtin", 0)
                    put("sort_order", subjectSort)
                },
            )
            val projectId = insertProjectWithQuestions(db, subjectId, trimmedProject, questions)
            db.setTransactionSuccessful()
            return subjectId to projectId
        } finally {
            db.endTransaction()
        }
    }

    fun createProjectsWithQuestions(
        subjectId: Long,
        projects: List<Pair<String, List<QuestionDraft>>>,
    ): List<Long> {
        require(projects.isNotEmpty()) { "没有可保存的项目" }
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            val ids = projects.map { (name, questions) ->
                val trimmed = name.trim()
                require(trimmed.isNotEmpty()) { "项目名不能为空" }
                insertProjectWithQuestions(db, subjectId, trimmed, questions)
            }
            db.setTransactionSuccessful()
            return ids
        } finally {
            db.endTransaction()
        }
    }

    fun createSubjectWithProjectsWithQuestions(
        subjectName: String,
        projects: List<Pair<String, List<QuestionDraft>>>,
    ): Pair<Long, List<Long>> {
        val trimmedSubject = subjectName.trim()
        require(trimmedSubject.isNotEmpty()) { "学科名不能为空" }
        require(projects.isNotEmpty()) { "没有可保存的项目" }
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            val subjectSort = db.rawQuery("SELECT COALESCE(MAX(sort_order), -1) + 1 FROM subjects", null).use { c ->
                c.moveToFirst()
                c.getInt(0)
            }
            val subjectId = db.insertOrThrow(
                "subjects",
                null,
                ContentValues().apply {
                    put("name", trimmedSubject)
                    put("builtin", 0)
                    put("sort_order", subjectSort)
                },
            )
            val ids = projects.map { (name, questions) ->
                val trimmed = name.trim()
                require(trimmed.isNotEmpty()) { "项目名不能为空" }
                insertProjectWithQuestions(db, subjectId, trimmed, questions)
            }
            db.setTransactionSuccessful()
            return subjectId to ids
        } finally {
            db.endTransaction()
        }
    }

    private fun insertProjectWithQuestions(
        db: SQLiteDatabase,
        subjectId: Long,
        name: String,
        questions: List<QuestionDraft>,
    ): Long {
        val sortOrder = db.rawQuery(
            "SELECT COALESCE(MAX(sort_order), -1) + 1 FROM projects WHERE subject_id = ?",
            arrayOf(subjectId.toString()),
        ).use { c ->
            c.moveToFirst()
            c.getInt(0)
        }
        val projectId = db.insertOrThrow(
            "projects",
            null,
            ContentValues().apply {
                put("subject_id", subjectId)
                put("name", name)
                put("builtin", 0)
                put("sort_order", sortOrder)
                put("created_at", System.currentTimeMillis())
            },
        )
        questions.forEachIndexed { index, q ->
            db.insertOrThrow(
                "questions",
                null,
                ContentValues().apply {
                    put("project_id", projectId)
                    put("type", q.type.key)
                    put("stem", q.stem)
                    put("options", JSONArray(q.options).toString())
                    put("answers", JSONArray(q.answers).toString())
                    put("explanation", q.explanation)
                    put("sort_order", index)
                },
            )
        }
        return projectId
    }

    private fun Cursor.toQuestion(includeNames: Boolean): Question = Question(
        id = getLong(getColumnIndexOrThrow("q_id")),
        projectId = getLong(getColumnIndexOrThrow("project_id")),
        type = QuestionType.fromKey(getString(getColumnIndexOrThrow("type"))),
        stem = getString(getColumnIndexOrThrow("stem")) ?: "",
        options = parseStringArray(getString(getColumnIndexOrThrow("options"))),
        answers = parseStringArray(getString(getColumnIndexOrThrow("answers"))),
        explanation = getString(getColumnIndexOrThrow("explanation")) ?: "",
        order = getInt(getColumnIndexOrThrow("sort_order")),
        mastered = getInt(getColumnIndexOrThrow("mastered")) == 1,
        attempts = getInt(getColumnIndexOrThrow("attempts")),
        correctAttempts = getInt(getColumnIndexOrThrow("correct_attempts")),
        firstAttempted = getInt(getColumnIndexOrThrow("first_attempted")) == 1,
        firstCorrect = getInt(getColumnIndexOrThrow("first_correct")) == 1,
        viewedAnswer = getInt(getColumnIndexOrThrow("viewed_answer")) == 1,
        projectName = if (includeNames) getString(getColumnIndexOrThrow("project_name")) ?: "" else "",
        subjectName = if (includeNames) getString(getColumnIndexOrThrow("subject_name")) ?: "" else "",
    )

    private fun parseStringArray(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).map { array.optString(it) }.filter { it.isNotEmpty() }
        }.getOrDefault(emptyList())
    }
}
