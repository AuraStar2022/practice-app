package com.halstar.practice.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.halstar.practice.data.AiImporter
import com.halstar.practice.data.AiSettings
import com.halstar.practice.data.ExamOptions
import com.halstar.practice.data.ImportTextPlanner
import com.halstar.practice.data.AppRepository
import com.halstar.practice.data.ProjectDetail
import com.halstar.practice.data.Question
import com.halstar.practice.data.QuestionDraft
import com.halstar.practice.data.StatsSummary
import com.halstar.practice.data.SubjectWithProjects
import com.halstar.practice.data.ThemeModes
import com.halstar.practice.data.UpdateChecker
import com.halstar.practice.data.UpdateIntervals
import com.halstar.practice.data.UpdateRelease
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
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
    var updateInterval by mutableStateOf(UpdateIntervals.OFF)
        private set
    var pendingUpdate by mutableStateOf<UpdateRelease?>(null)
        private set
    private var updateChecking = false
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
    var importTotal by mutableIntStateOf(0)
        private set
    var importDone by mutableIntStateOf(0)
        private set

    init {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo.seedIfNeeded() }
            loadAll()
            checkForUpdatesIfDue()
        }
    }

    private suspend fun loadAll() {
        val hidden = withContext(Dispatchers.IO) { repo.settingsStore.isHideBuiltin() }
        val theme = withContext(Dispatchers.IO) { repo.settingsStore.getThemeMode() }
        val updateIntervalValue = withContext(Dispatchers.IO) { repo.settingsStore.getUpdateInterval() }
        val (newSubjects, newStats, newSettings) = withContext(Dispatchers.IO) {
            Triple(
                repo.getSubjectsWithProjects(includeBuiltin = !hidden),
                repo.getStats(excludeBuiltin = hidden),
                repo.settingsStore.getSettings(),
            )
        }
        hideBuiltin = hidden
        themeMode = theme
        updateInterval = normalizeUpdateInterval(updateIntervalValue)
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

    fun updateUpdateInterval(value: String) {
        val normalized = normalizeUpdateInterval(value)
        repo.settingsStore.setUpdateInterval(normalized)
        updateInterval = normalized
        if (normalized != UpdateIntervals.OFF) checkForUpdatesIfDue()
    }

    fun dismissUpdate() {
        pendingUpdate = null
    }

    private fun normalizeUpdateInterval(value: String): String = when (value) {
        UpdateIntervals.OFF, UpdateIntervals.DAYS_15, UpdateIntervals.MONTHS_3 -> value
        else -> UpdateIntervals.OFF
    }

    fun checkForUpdatesIfDue(force: Boolean = false) {
        if (updateChecking) return
        val intervalMs = when (updateInterval) {
            UpdateIntervals.DAYS_15 -> 15L * 24 * 60 * 60 * 1000
            UpdateIntervals.MONTHS_3 -> 90L * 24 * 60 * 60 * 1000
            else -> return
        }
        val now = System.currentTimeMillis()
        val lastCheck = repo.settingsStore.getLastUpdateCheck()
        if (!force && lastCheck > 0 && now - lastCheck < intervalMs) return
        updateChecking = true
        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val currentVersion = runCatching {
                    app.packageManager.getPackageInfo(app.packageName, 0).versionName
                }.getOrNull().orEmpty().ifBlank { "1.0" }
                val release = withContext(Dispatchers.IO) { UpdateChecker.fetchLatestRelease() }
                if (UpdateChecker.isNewer(release.tagName, currentVersion)) {
                    pendingUpdate = release
                }
                repo.settingsStore.setLastUpdateCheck(System.currentTimeMillis())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Network errors are silent; the next launch will try again.
            } finally {
                updateChecking = false
            }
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
        importTotal = 0
        importDone = 0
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
                importStatus = "正在按章节整理…"
                val chapters = withContext(Dispatchers.Default) {
                    ImportTextPlanner.splitChapters(text, projectName)
                }
                val segments = withContext(Dispatchers.Default) {
                    ImportTextPlanner.planChunks(chapters)
                }
                if (segments.isEmpty()) {
                    throw IllegalStateException("没有从文件中提取到可解析的内容（暂不支持扫描件/图片）")
                }
                importTotal = segments.size
                importStatus = "AI 正在解析（0/${segments.size}）…"
                val draftsBySegment: List<List<QuestionDraft>> = coroutineScope {
                    val semaphore = Semaphore(IMPORT_CONCURRENCY)
                    segments.mapIndexed { index, segment ->
                        async(Dispatchers.IO) {
                            semaphore.withPermit {
                                val drafts = requestChunkWithRetry(
                                    currentSettings,
                                    apiKey,
                                    segment.text,
                                    index + 1,
                                )
                                withContext(Dispatchers.Main.immediate) {
                                    importDone += 1
                                    importStatus = "AI 正在解析（$importDone/${segments.size}）…"
                                }
                                drafts
                            }
                        }
                    }.awaitAll()
                }
                val projects = buildProjects(chapters, segments, draftsBySegment)
                if (projects.isEmpty()) {
                    throw IllegalStateException("AI 没有解析出题目，请检查文件内容或更换模型")
                }
                importStatus = "正在保存 ${projects.size} 个项目…"
                val (savedSubjectId, projectIds) = withContext(Dispatchers.IO) {
                    if (newSubjectName != null) {
                        repo.createSubjectWithProjectsWithQuestions(newSubjectName, projects)
                    } else {
                        val targetSubjectId = subjectId
                            ?: throw IllegalStateException("请选择要导入到的学科")
                        targetSubjectId to repo.createProjectsWithQuestions(targetSubjectId, projects)
                    }
                }
                lastImportedSubjectId = savedSubjectId
                lastImportedProjectId = projectIds.firstOrNull()
                importStatus = null
                refreshAll()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                importError = e.message ?: "导入失败"
                importStatus = null
            } finally {
                importing = false
            }
        }
    }

    private suspend fun requestChunkWithRetry(
        settings: AiSettings,
        apiKey: String,
        chunk: String,
        segmentNumber: Int,
    ): List<QuestionDraft> {
        var lastError: Throwable? = null
        repeat(2) { attempt ->
            try {
                return withContext(Dispatchers.IO) {
                    AiImporter.requestChunk(settings, apiKey, chunk)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (attempt == 0) delay(1200)
            }
        }
        throw IllegalStateException("第 ${segmentNumber} 段解析失败：${lastError?.message ?: "未知错误"}")
    }

    private fun buildProjects(
        chapters: List<com.halstar.practice.data.ImportChapter>,
        segments: List<com.halstar.practice.data.ImportChunk>,
        draftsBySegment: List<List<QuestionDraft>>,
    ): List<Pair<String, List<QuestionDraft>>> {
        val chunkIndicesByChapter = mutableMapOf<Int, MutableList<Int>>()
        segments.forEachIndexed { index, segment ->
            chunkIndicesByChapter.getOrPut(segment.chapterIndex) { mutableListOf() }.add(index)
        }
        val seenQuestions = mutableSetOf<String>()
        val usedNames = mutableSetOf<String>()
        val projects = mutableListOf<Pair<String, List<QuestionDraft>>>()
        chapters.forEachIndexed { chapterIndex, chapter ->
            val chunkIndices = chunkIndicesByChapter[chapterIndex] ?: return@forEachIndexed
            val chapterDrafts = chunkIndices.sorted().flatMap { draftsBySegment[it] }
            val unique = chapterDrafts.filter { draft ->
                val key = draft.type.key + "|" +
                    draft.stem.lowercase(Locale.ROOT).replace(Regex("\\s+"), "")
                seenQuestions.add(key)
            }
            if (unique.isEmpty()) return@forEachIndexed
            val baseName = chapter.title.trim().take(80).ifBlank { "导入项目" }
            var name = baseName
            var suffix = 2
            while (!usedNames.add(name)) {
                name = baseName.take(70) + "（${suffix}）"
                suffix += 1
            }
            projects.add(name to unique)
        }
        return projects
    }

    fun clearImportState() {
        importStatus = null
        importError = null
        lastImportedProjectId = null
        lastImportedSubjectId = null
        importTotal = 0
        importDone = 0
    }

    companion object {
        private const val IMPORT_CONCURRENCY = 3
    }
}
