package com.halstar.practice.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class QuizDbHelper(context: Context) : SQLiteOpenHelper(context, "shuati.db", null, 2) {
    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE subjects(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL UNIQUE,
                builtin INTEGER NOT NULL DEFAULT 0,
                sort_order INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE projects(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                subject_id INTEGER NOT NULL,
                name TEXT NOT NULL,
                builtin INTEGER NOT NULL DEFAULT 0,
                sort_order INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                FOREIGN KEY(subject_id) REFERENCES subjects(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE questions(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                project_id INTEGER NOT NULL,
                type TEXT NOT NULL,
                stem TEXT NOT NULL,
                options TEXT NOT NULL DEFAULT '[]',
                answers TEXT NOT NULL DEFAULT '[]',
                explanation TEXT NOT NULL DEFAULT '',
                sort_order INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(project_id) REFERENCES projects(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE progress(
                question_id INTEGER PRIMARY KEY,
                mastered INTEGER NOT NULL DEFAULT 0,
                first_attempted INTEGER NOT NULL DEFAULT 0,
                first_correct INTEGER NOT NULL DEFAULT 0,
                attempts INTEGER NOT NULL DEFAULT 0,
                correct_attempts INTEGER NOT NULL DEFAULT 0,
                last_attempt_at INTEGER NOT NULL DEFAULT 0,
                last_viewed_answer_at INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(question_id) REFERENCES questions(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE attempts(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                question_id INTEGER NOT NULL,
                correct INTEGER NOT NULL,
                mode TEXT NOT NULL,
                exam_session_id INTEGER NOT NULL DEFAULT 0,
                timestamp INTEGER NOT NULL,
                FOREIGN KEY(question_id) REFERENCES questions(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE exam_sessions(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                project_id INTEGER NOT NULL DEFAULT 0,
                subject_id INTEGER NOT NULL DEFAULT 0,
                scope_type TEXT NOT NULL DEFAULT 'project',
                title TEXT NOT NULL DEFAULT '',
                started_at INTEGER NOT NULL,
                finished_at INTEGER NOT NULL,
                total_questions INTEGER NOT NULL,
                objective_total INTEGER NOT NULL,
                objective_correct INTEGER NOT NULL,
                subjective_total INTEGER NOT NULL,
                subjective_marked INTEGER NOT NULL DEFAULT 0,
                subjective_correct INTEGER NOT NULL DEFAULT 0,
                user_duration_sec INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX idx_projects_subject ON projects(subject_id)")
        db.execSQL("CREATE INDEX idx_questions_project ON questions(project_id)")
        db.execSQL("CREATE INDEX idx_attempts_timestamp ON attempts(timestamp)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.beginTransaction()
            try {
                // v2: exams support subject scope (project_id may be 0), and exams no
                // longer contribute to mastery/attempt statistics.
                db.execSQL(
                    """
                    CREATE TABLE exam_sessions_new(
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        project_id INTEGER NOT NULL DEFAULT 0,
                        subject_id INTEGER NOT NULL DEFAULT 0,
                        scope_type TEXT NOT NULL DEFAULT 'project',
                        title TEXT NOT NULL DEFAULT '',
                        started_at INTEGER NOT NULL,
                        finished_at INTEGER NOT NULL,
                        total_questions INTEGER NOT NULL,
                        objective_total INTEGER NOT NULL,
                        objective_correct INTEGER NOT NULL,
                        subjective_total INTEGER NOT NULL,
                        subjective_marked INTEGER NOT NULL DEFAULT 0,
                        subjective_correct INTEGER NOT NULL DEFAULT 0,
                        user_duration_sec INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO exam_sessions_new(
                        id, project_id, subject_id, scope_type, title,
                        started_at, finished_at, total_questions, objective_total,
                        objective_correct, subjective_total, subjective_marked,
                        subjective_correct, user_duration_sec
                    )
                    SELECT es.id, es.project_id, COALESCE(p.subject_id, 0), 'project',
                           COALESCE(p.name, ''), es.started_at, es.finished_at,
                           es.total_questions, es.objective_total, es.objective_correct,
                           es.subjective_total, es.subjective_marked, es.subjective_correct,
                           es.user_duration_sec
                    FROM exam_sessions es
                    LEFT JOIN projects p ON p.id = es.project_id
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE exam_sessions")
                db.execSQL("ALTER TABLE exam_sessions_new RENAME TO exam_sessions")

                // Remove old exam attempts and rebuild progress from practice attempts only.
                db.execSQL("DELETE FROM attempts WHERE mode = 'exam' OR exam_session_id > 0")
                db.execSQL(
                    """
                    UPDATE progress SET
                        attempts = (SELECT COUNT(*) FROM attempts a WHERE a.question_id = progress.question_id),
                        correct_attempts = (SELECT COUNT(*) FROM attempts a WHERE a.question_id = progress.question_id AND a.correct = 1),
                        first_attempted = CASE WHEN EXISTS(SELECT 1 FROM attempts a WHERE a.question_id = progress.question_id) THEN 1 ELSE 0 END,
                        first_correct = COALESCE((SELECT a.correct FROM attempts a WHERE a.question_id = progress.question_id ORDER BY a.timestamp ASC, a.id ASC LIMIT 1), 0),
                        last_attempt_at = COALESCE((SELECT MAX(a.timestamp) FROM attempts a WHERE a.question_id = progress.question_id), 0),
                        mastered = CASE
                            WHEN progress.last_viewed_answer_at > COALESCE((SELECT MAX(a.timestamp) FROM attempts a WHERE a.question_id = progress.question_id), 0)
                                THEN 0
                            ELSE COALESCE((SELECT a.correct FROM attempts a WHERE a.question_id = progress.question_id ORDER BY a.timestamp DESC, a.id DESC LIMIT 1), 0)
                        END
                    """.trimIndent(),
                )
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }
}
