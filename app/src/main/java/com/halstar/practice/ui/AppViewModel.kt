package com.halstar.practice.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.halstar.practice.data.AiImporter
import com.halstar.practice.data.AiSettings
import com.halstar.practice.data.ExamOptions
import com.halstar.practice.data.AppRepository
import com.halstar.practice.data.ProjectDetail
import com.halstar.practice.data.Question
import com.halstar.practice.data.QuestionDraft
import com.halstar.practice.data.StatsSummary
import com.halstar.practice.data.SubjectWithProjects
import com.halstar.practice.data.ThemeModes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = AppRepository(application)

    var subjects by mutableStateOf<List<SubjectWithProjects>>(emptyList())
        private set
    var stats by mutableStateOf<StatsSummary?>(null)
        private set
    var settings by mutableStateOf(AiSettings())
        private set
    var hideBuiltin by mutableStateOf(false)
        private set
    var themeMode by mutableStateOf(ThemeModes.SYSTEM)
        private set
    var ready by mutableStateOf(false)
        private set

    var importing by mutableStateOf(false)
        private set
    var importStatus by mutableStateOf<String?>(null)
        private set
    var importError by mutableStateOf<String?>(null)
        private set
    var lastImportedProjectId by mutableStateOf<Long?>(null)
        private set
    var lastImportedSubjectId by mutableStateOf<Long?>(null)
        private set

    init {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo.seedIfNeeded() }
            loadAll()
        }
    }

    private suspend fun loadAll() {
        val hidden = withContext(Dispatchers.IO) { repo.settingsStore.isHideBuiltin() }
        val theme = withContext(Dispatchers.IO) { repo.settingsStore.getThemeMode() }
        val (newSubjects, newStats, newSettings) = withContext(Dispatchers.IO) {
            Triple(
                repo.getSubjectsWithProjects(includeBuiltin = !hidden),
                repo.getStats(excludeBuiltin = hidden),
                repo.settingsStore.getSettings(),
            )
        }
        hideBuiltin = hidden
        themeMode = theme
        subjects = newSubjects
        stats = newStats
        settings = newSettings
        ready = true
    }

    fun refreshAll() {
        viewModelScope.launch { loadAll() }
    }

    fun updateHideBuiltin(hidden: Boolean) {
        repo.settingsStore.setHideBuiltin(hidden)
        hideBuiltin = hidden
        refreshAll()
    }

    fun updateThemeMode(mode: String) {
        repo.settingsStore.setThemeMode(mode)
        themeMode = when (mode) {
            ThemeModes.LIGHT, ThemeModes.DARK -> mode
            else -> ThemeModes.SYSTEM
        }
    }

    fun getExamOptions(): ExamOptions = repo.settingsStore.getExamOptions()

    fun saveExamOptions(options: ExamOptions) {
        repo.settingsStore.saveExamOptions(options)
    }

    suspend fun loadProjectDetail(projectId: Long): ProjectDetail? = withContext(Dispatchers.IO) {
        repo.getProjectDetail(projectId)
    }

    suspend fun loadUnmasteredQuestions(subjectId: Long? = null): List<Question> = withContext(Dispatchers.IO) {
        repo.getUnmasteredQuestions(subjectId)
    }

    suspend fun loadSubjectQuestions(subjectId: Long): List<Question> = withContext(Dispatchers.IO) {
        repo.getSubjectQuestions(subjectId)
    }

    suspend fun recordAnswer(questionId: Long, correct: Boolean, mode: String, examSessionId: Long = 0L) {
        withContext(Dispatchers.IO) { repo.recordAnswer(questionId, correct, mode, examSessionId) }
    }

    suspend fun markViewedAnswer(questionId: Long) {
        withContext(Dispatchers.IO) { repo.markViewedAnswer(questionId) }
    }

    fun getPracticeIndex(key: String): Int = repo.settingsStore.getPracticeIndex(key)

    fun savePracticeIndex(key: String, index: Int) {
        repo.settingsStore.savePracticeIndex(key, index)
    }

    fun resetPracticeIndex(key: String) {
        repo.settingsStore.resetPracticeIndex(key)
    }

    suspend fun createExamSession(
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
    ): Long = withContext(Dispatchers.IO) {
        repo.createExamSession(
            projectId, subjectId, scopeType, title, startedAt, finishedAt, total, objectiveTotal,
            objectiveCorrect, subjectiveTotal, userDurationSec,
        )
    }

    suspend fun recordExamSelfMark(questionId: Long, correct: Boolean, examSessionId: Long) {
        withContext(Dispatchers.IO) { repo.recordExamSelfMark(questionId, correct, examSessionId) }
    }

    suspend fun addSubject(name: String): Result<Unit> = runCatching {
        withContext(Dispatchers.IO) { repo.createSubject(name) }
    }.also { refreshAll() }.map { }

    suspend fun renameSubject(id: Long, name: String): Result<Unit> = runCatching {
        withContext(Dispatchers.IO) { repo.renameSubject(id, name) }
    }.also { refreshAll() }

    suspend fun deleteSubject(id: Long): Result<Unit> = runCatching {
        withContext(Dispatchers.IO) { repo.deleteSubject(id) }
    }.also { refreshAll() }

    suspend fun addProject(subjectId: Long, name: String): Result<Long> = runCatching {
        withContext(Dispatchers.IO) { repo.createProject(subjectId, name) }
    }.also { refreshAll() }

    suspend fun renameProject(id: Long, name: String): Result<Unit> = runCatching {
        withContext(Dispatchers.IO) { repo.renameProject(id, name) }
    }.also { refreshAll() }

    suspend fun deleteProject(id: Long): Result<Unit> = runCatching {
        withContext(Dispatchers.IO) { repo.deleteProject(id) }
    }.also { refreshAll() }

    suspend fun saveSettings(mode: String, baseUrl: String, model: String, newApiKey: String?): Result<Unit> =
        runCatching {
            val apiKey = newApiKey?.takeIf { it.isNotBlank() }
                ?: withContext(Dispatchers.IO) { repo.settingsStore.getApiKey() }
                ?: throw IllegalStateException("请填写 API key")
            val candidate = AiSettings(
                mode = mode,
                baseUrl = baseUrl,
                model = model,
                hasApiKey = true,
            )
            withContext(Dispatchers.IO) {
                AiImporter.testConnection(candidate, apiKey)
            }
            withContext(Dispatchers.IO) {
                repo.settingsStore.saveSettings(mode, baseUrl, model)
                if (!newApiKey.isNullOrBlank()) repo.settingsStore.saveApiKey(newApiKey)
            }
            settings = withContext(Dispatchers.IO) { repo.settingsStore.getSettings() }
        }

    suspend fun clearApiKey(): Result<Unit> = runCatching {
        withContext(Dispatchers.IO) { repo.settingsStore.clearApiKey() }
        settings = withContext(Dispatchers.IO) { repo.settingsStore.getSettings() }
    }

    fun startImport(
        uri: Uri,
        sourceName: String,
        subjectId: Long?,
        newSubjectName: String?,
        projectName: String,
    ) {
        if (importing) return
        importing = true
        importError = null
        lastImportedProjectId = null
        lastImportedSubjectId = null
        importStatus = "正在准备工作…"
        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                if (newSubjectName != null) {
                    val exists = withContext(Dispatchers.IO) {
                        repo.getSubjectsWithProjects().any { it.subject.name == newSubjectName }
                    }
                    if (exists) {
                        throw IllegalStateException("学科已存在，请换一个名字或选择导入到原有学科")
                    }
                } else if (subjectId == null) {
                    throw IllegalStateException("请选择要导入到的学科")
                }
                val currentSettings = withContext(Dispatchers.IO) { repo.settingsStore.getSettings() }
                val apiKey = withContext(Dispatchers.IO) { repo.settingsStore.getApiKey() }
                if (apiKey.isNullOrBlank()) {
                    throw IllegalStateException("请先在设置里保存 API key")
                }
                importStatus = "正在提取文字…"
                val text = withContext(Dispatchers.IO) {
                    com.halstar.practice.data.DocumentExtractor.extractText(app, uri, sourceName)
                }
                val chunks = AiImporter.chunkText(text)
                if (chunks.isEmpty()) {
                    throw IllegalStateException("没有从文件中提取到文字（暂不支持扫描件/图片）")
                }
                val all = mutableListOf<QuestionDraft>()
                chunks.forEachIndexed { index, chunk ->
                    importStatus = "AI 正在解析第 ${index + 1}/${chunks.size} 段…"
                    val drafts = withContext(Dispatchers.IO) {
                        AiImporter.requestChunk(currentSettings, apiKey, chunk)
                    }
                    all.addAll(drafts)
                }
                val deduped = all.distinctBy {
                    it.type.key + "|" + it.stem.lowercase(Locale.ROOT).replace(Regex("\\s+"), "")
                }
                if (deduped.isEmpty()) {
                    throw IllegalStateException("AI 没有解析出题目，请检查文件内容或更换模型")
                }
                importStatus = "正在保存题目…"
                val (savedSubjectId, projectId) = withContext(Dispatchers.IO) {
                    if (newSubjectName != null) {
                        repo.createSubjectWithProjectWithQuestions(newSubjectName, projectName, deduped)
                    } else {
                        val targetSubjectId = subjectId
                            ?: throw IllegalStateException("请选择要导入到的学科")
                        targetSubjectId to repo.createProjectWithQuestions(targetSubjectId, projectName, deduped)
                    }
                }
                lastImportedSubjectId = savedSubjectId
                lastImportedProjectId = projectId
                importStatus = null
                refreshAll()
            } catch (e: Exception) {
                importError = e.message ?: "导入失败"
                importStatus = null
            } finally {
                importing = false
            }
        }
    }

    fun clearImportState() {
        importStatus = null
        importError = null
        lastImportedProjectId = null
        lastImportedSubjectId = null
    }
}
