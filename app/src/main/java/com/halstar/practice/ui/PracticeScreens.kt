package com.halstar.practice.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.halstar.practice.data.ExamOptions
import com.halstar.practice.data.ProjectDetail
import com.halstar.practice.data.ProjectInfo
import com.halstar.practice.data.MasteryState
import com.halstar.practice.data.Question
import com.halstar.practice.data.QuestionType
import com.halstar.practice.data.SubjectWithProjects
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.verticalScrollBar
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun PracticeHomeScreen(
    vm: AppViewModel,
    onOpenSubject: (Long) -> Unit,
) {
    val listState = rememberLazyListState()
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().scrollEdgeHaptic(listState),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { PageHeader("刷题") }
        item { Spacer(Modifier.height(4.dp)) }
        item { SectionLabel("学科") }
        if (vm.subjects.isEmpty()) {
            item { Text("还没有学科，去“我的 → 题库管理”里新建吧", color = MiuixTheme.colorScheme.onSurfaceVariantSummary) }
        }
        items(vm.subjects, key = { it.subject.id }) { subject ->
            SubjectCard(subject, onClick = { onOpenSubject(subject.subject.id) })
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun SubjectCard(subject: SubjectWithProjects, onClick: () -> Unit) {
    Card(insideMargin = AppCardPadding, 
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        pressFeedbackType = PressFeedbackType.Sink,
        colors = CardDefaults.defaultColors(
            color = MiuixTheme.colorScheme.surfaceContainer,
            contentColor = MiuixTheme.colorScheme.onSurfaceContainer,
        ),
    ) {
        Column {
            Text(text = subject.subject.name, style = MiuixTheme.textStyles.headline2)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${subject.projects.size} 个项目 · ${subject.total} 题 · 已掌握 ${subject.mastered} · 未作答 ${subject.unanswered}",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
fun SubjectScreen(
    vm: AppViewModel,
    subjectId: Long,
    onBack: () -> Unit,
    onOpenProject: (Long) -> Unit,
    onOpenUnmastered: () -> Unit,
    onOpenExam: (Boolean, String, Int) -> Unit,
) {
    val context = LocalContext.current
    val dropdownController = LocalDropdownController.current
    val subject = vm.subjects.firstOrNull { it.subject.id == subjectId }
    val initialExamOptions = remember { vm.getExamOptions() }
    var examShuffle by remember { mutableStateOf(initialExamOptions.shuffle) }
    var sampleMode by remember { mutableStateOf(initialExamOptions.sampleMode) }
    var sampleText by remember {
        mutableStateOf(
            if (initialExamOptions.sampleValue > 0) {
                initialExamOptions.sampleValue.toString()
            } else {
                when (initialExamOptions.sampleMode) {
                    "percent" -> "50"
                    "count" -> minOf(20, (subject?.total ?: 1).coerceAtLeast(1)).toString()
                    else -> ""
                }
            },
        )
    }
    var showExamOptions by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    fun persistOptions() {
        vm.saveExamOptions(
            ExamOptions(
                shuffle = examShuffle,
                sampleMode = sampleMode,
                sampleValue = if (sampleMode == "all") 0 else sampleText.toIntOrNull() ?: 0,
            ),
        )
    }

    fun selectSampleMode(mode: String) {
        sampleMode = mode
        val total = subject?.total ?: 0
        sampleText = when (mode) {
            "percent" -> "50"
            "count" -> minOf(20, total.coerceAtLeast(1)).toString()
            else -> ""
        }
        persistOptions()
    }

    Column(Modifier.fillMaxSize()) {
        DetailTopBar(
            title = subject?.subject?.name ?: "学科",
            onBack = onBack,
            subtitle = if (subject != null) "${subject.projects.size} 个项目" else "",
        )
        if (subject == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth().scrollEdgeHaptic(listState),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Card(
                        insideMargin = AppCardPadding,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (subject.unmastered == 0) {
                                Toast.makeText(context, "这个学科没有未掌握的题目", Toast.LENGTH_SHORT).show()
                            } else {
                                onOpenUnmastered()
                            }
                        },
                        pressFeedbackType = PressFeedbackType.Tilt,
                        colors = CardDefaults.defaultColors(
                            color = MiuixTheme.colorScheme.primaryContainer,
                            contentColor = MiuixTheme.colorScheme.onPrimaryContainer,
                        ),
                    ) {
                        Column {
                            Text(text = "未掌握专项", style = MiuixTheme.textStyles.headline2)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "未掌握 ${subject.unmastered} 题 · 未作答 ${subject.unanswered} 题",
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
                item {
                    Card(insideMargin = AppCardPadding, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.animateContentSize(tween(200)),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = "学科考试", style = MiuixTheme.textStyles.headline2)
                                    Text(
                                        text = "${subject.total} 题 · 正计时",
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                                CompactTextButton(
                                    text = if (showExamOptions) "收起" else "选项",
                                    onClick = { showExamOptions = !showExamOptions },
                                )
                            }
                            if (showExamOptions) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = "考试顺序",
                                            style = MiuixTheme.textStyles.body2,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OrderSwitch(
                                            shuffle = examShuffle,
                                            onChange = {
                                                examShuffle = it
                                                persistOptions()
                                            },
                                        )
                                    }
                                    if (examShuffle) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = "抽题方式",
                                                style = MiuixTheme.textStyles.body2,
                                                modifier = Modifier.weight(1f),
                                            )
                                            DropdownValueButton(
                                                text = when (sampleMode) {
                                                    "percent" -> "按百分比"
                                                    "count" -> "按题数"
                                                    else -> "全部题目"
                                                },
                                                onClick = { bounds ->
                                                    dropdownController?.open(
                                                        options = listOf("全部题目", "按百分比", "按题数"),
                                                        selectedIndex = when (sampleMode) {
                                                            "percent" -> 1
                                                            "count" -> 2
                                                            else -> 0
                                                        },
                                                        anchorBounds = bounds,
                                                    ) { index ->
                                                        selectSampleMode(
                                                            when (index) {
                                                                1 -> "percent"
                                                                2 -> "count"
                                                                else -> "all"
                                                            },
                                                        )
                                                    }
                                                },
                                            )
                                        }
                                        if (sampleMode != "all") {
                                            MiuixTextField(
                                                value = sampleText,
                                                onValueChange = { value ->
                                                    sampleText = value.filter { it.isDigit() }.take(3)
                                                },
                                                label = if (sampleMode == "percent") {
                                                    "抽题比例（1-100%）"
                                                } else {
                                                    "抽题数量（1-${subject.total}）"
                                                },
                                                singleLine = true,
                                                keyboardType = KeyboardType.Number,
                                            )
                                        }
                                    }
                                }
                            }
                            SecondaryButton(
                                text = "开始考试",
                                onClick = {
                                    if (examShuffle && sampleMode != "all") {
                                        val value = sampleText.toIntOrNull()
                                        if (sampleMode == "percent" && (value == null || value !in 1..100)) {
                                            Toast.makeText(context, "请输入 1～100 之间的百分比", Toast.LENGTH_SHORT).show()
                                            return@SecondaryButton
                                        }
                                        if (sampleMode == "count" && (value == null || value !in 1..subject.total)) {
                                            Toast.makeText(context, "请输入 1～${subject.total} 之间的题数", Toast.LENGTH_SHORT).show()
                                            return@SecondaryButton
                                        }
                                    }
                                    val mode = if (examShuffle) sampleMode else "all"
                                    val sampleValue = if (mode == "all") 0 else sampleText.toIntOrNull() ?: 0
                                    persistOptions()
                                    onOpenExam(examShuffle, mode, sampleValue)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                if (subject.projects.isEmpty()) {
                    item {
                        Text(
                            text = "这个学科还没有项目",
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                } else {
                    item { SectionLabel("项目") }
                    items(subject.projects, key = { it.id }) { project ->
                        ProjectCard(project = project, onClick = { onOpenProject(project.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectCard(project: ProjectInfo, onClick: () -> Unit) {
    Card(insideMargin = AppCardPadding, 
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        pressFeedbackType = PressFeedbackType.Sink,
        colors = CardDefaults.defaultColors(
            color = MiuixTheme.colorScheme.surfaceContainer,
            contentColor = MiuixTheme.colorScheme.onSurfaceContainer,
        ),
    ) {
        Column {
            Text(text = project.name, style = MiuixTheme.textStyles.headline2)
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (project.total > 0) {
                    "${project.total} 题 · 已掌握 ${project.mastered} · 未作答 ${project.unanswered}"
                } else {
                    "暂无题目"
                },
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
fun ProjectScreen(
    vm: AppViewModel,
    projectId: Long,
    onBack: () -> Unit,
    onOpenPractice: (Boolean, String) -> Unit,
) {
    var detail by remember { mutableStateOf<ProjectDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var practiceShuffle by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    LaunchedEffect(projectId) {
        val result = runCatching { vm.loadProjectDetail(projectId) }
        detail = result.getOrNull()
        error = result.exceptionOrNull()?.message
        loading = false
    }
    Column(Modifier.fillMaxSize()) {
        ScrollableTitleTopBar(title = detail?.project?.name ?: "项目", onBack = onBack)
        if (loading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (detail == null) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(20.dp)) {
                Text(error ?: "项目不存在", color = MiuixTheme.colorScheme.error)
            }
        } else {
            val d = detail!!
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEdgeHaptic(scrollState)
                    .verticalScroll(scrollState)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = d.project.subjectName,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                if (d.questions.isEmpty()) {
                    Text(
                        text = "这个项目还没有题目，可以在“我的 → 外部题库导入”里导入，或在题库管理里添加项目。",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "练习顺序",
                            style = MiuixTheme.textStyles.body2,
                            modifier = Modifier.weight(1f),
                        )
                        OrderSwitch(
                            shuffle = practiceShuffle,
                            onChange = { practiceShuffle = it },
                        )
                    }
                    PrimaryButton(
                        text = if (practiceShuffle) "乱序练习" else "顺序练习",
                        onClick = {
                            onOpenPractice(practiceShuffle, if (practiceShuffle) "乱序练习" else "顺序练习")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@OptIn(top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi::class)
@Composable
fun BrowseScreen(vm: AppViewModel, projectId: Long?, subjectId: Long?, onBack: () -> Unit) {
    var questions by remember { mutableStateOf<List<Question>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var showSearchBar by remember { mutableStateOf(true) }
    val listState = rememberLazyListState()
    LaunchedEffect(projectId, subjectId) {
        val result = runCatching {
            when {
                projectId != null -> vm.loadProjectDetail(projectId)?.questions ?: emptyList()
                subjectId != null -> vm.loadSubjectQuestions(subjectId)
                else -> emptyList()
            }
        }
        questions = result.getOrDefault(emptyList())
        error = result.exceptionOrNull()?.message
        loading = false
    }
    LaunchedEffect(query) {
        listState.scrollToItem(0)
        showSearchBar = true
    }
    LaunchedEffect(listState) {
        var previousIndex = listState.firstVisibleItemIndex
        var previousOffset = listState.firstVisibleItemScrollOffset
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (index, offset) ->
                if (index > previousIndex || (index == previousIndex && offset > previousOffset)) {
                    showSearchBar = false
                } else if (index < previousIndex || (index == previousIndex && offset < previousOffset)) {
                    showSearchBar = true
                }
                previousIndex = index
                previousOffset = offset
            }
    }
    val visibleQuestions = remember(questions, query) {
        val keyword = query.trim()
        if (keyword.isEmpty()) {
            questions
        } else {
            questions.filter { question ->
                question.stem.contains(keyword, ignoreCase = true) ||
                    question.options.any { it.contains(keyword, ignoreCase = true) } ||
                    question.answers.any { it.contains(keyword, ignoreCase = true) } ||
                    question.explanation.contains(keyword, ignoreCase = true)
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        DetailTopBar(title = "题目与答案", onBack = onBack)
        if (loading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (error != null) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(20.dp)) {
                Text(error.orEmpty(), color = MiuixTheme.colorScheme.error)
            }
        } else if (questions.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(20.dp)) {
                Text("还没有题目", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(tween(180)),
            ) {
                if (showSearchBar) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 8.dp),
                    ) {
                        MiuixTextField(
                            value = query,
                            onValueChange = { query = it },
                            label = "搜索题目",
                            singleLine = true,
                        )
                    }
                }
            }
            if (visibleQuestions.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth().padding(20.dp)) {
                    Text("没有找到相关题目", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScrollBar(
                            state = listState,
                            trackPadding = PaddingValues(vertical = 8.dp),
                        )
                        .scrollEdgeHaptic(listState),
                    contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(visibleQuestions, key = { _, q -> q.id }) { index, question ->
                        BrowseQuestionCard(question, index + 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowseQuestionCard(question: Question, displayIndex: Int) {
    var expanded by remember(question.id) { mutableStateOf(false) }
    Card(insideMargin = AppCardPadding, modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            QuestionStem(question, displayIndex)
            if (question.type == QuestionType.SINGLE_CHOICE ||
                question.type == QuestionType.MULTIPLE_CHOICE ||
                question.type == QuestionType.TRUE_FALSE
            ) {
                question.options.forEachIndexed { index, text ->
                    val label = optionLabel(index)
                    OptionRow(
                        label = label,
                        text = text,
                        enabled = false,
                        showCorrect = expanded && label in question.answers,
                    )
                }
            }
            if (question.type == QuestionType.FILL_BLANK) {
                Text(
                    text = "填空答案：${question.answers.joinToString(" / ").ifBlank { "暂无参考答案" }}",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            AnimatedTextButton(
                text = if (expanded) "隐藏答案" else "显示答案",
                onClick = { expanded = !expanded },
            )
            if (expanded) {
                AnswerCard(question)
            }
        }
    }
}

@Composable
fun PracticeScreen(
    vm: AppViewModel,
    projectId: Long?,
    subjectId: Long?,
    onlyUnmastered: Boolean,
    shuffle: Boolean,
    title: String,
    onBack: () -> Unit,
) {
    var questions by remember { mutableStateOf<List<Question>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var index by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    val answerStates = remember { mutableStateMapOf<Long, PracticeAnswerState>() }
    val resumeKey = if (projectId != null && !onlyUnmastered && !shuffle) "project_${projectId}_sequence" else null
    LaunchedEffect(projectId, subjectId, onlyUnmastered, shuffle) {
        val result = runCatching {
            val loaded = if (projectId != null) {
                val detail = vm.loadProjectDetail(projectId)
                detail?.questions?.filter {
                    !onlyUnmastered || it.masteryState == MasteryState.UNMASTERED
                } ?: emptyList()
            } else if (subjectId != null) {
                vm.loadSubjectQuestions(subjectId).filter {
                    !onlyUnmastered || it.masteryState == MasteryState.UNMASTERED
                }
            } else {
                vm.loadUnmasteredQuestions(null)
            }
            if (shuffle) loaded.shuffled() else loaded
        }
        questions = result.getOrDefault(emptyList())
        answerStates.clear()
        questions.forEach { answerStates[it.id] = PracticeAnswerState() }
        error = result.exceptionOrNull()?.message
        index = if (resumeKey != null && questions.isNotEmpty()) {
            vm.getPracticeIndex(resumeKey).coerceIn(0, questions.lastIndex)
        } else {
            0
        }
        loading = false
    }
    Column(Modifier.fillMaxSize()) {
        DetailTopBar(
            title = title,
            onBack = onBack,
            subtitle = if (!loading && questions.isNotEmpty() && !finished) "${index + 1} / ${questions.size}" else "",
        )
        if (loading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (questions.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(20.dp)) {
                Text(error ?: "没有可练习的题目", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
        } else if (finished) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                Card(insideMargin = AppCardPadding, modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("练习完成", style = MiuixTheme.textStyles.title2)
                        Text("共完成 ${questions.size} 题", style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        PrimaryButton(text = "返回", onClick = onBack, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        } else {
            val question = questions[index]
            key(question.id) {
                PracticeQuestionContent(
                    vm = vm,
                    question = question,
                    displayIndex = index + 1,
                    state = answerStates[question.id] ?: PracticeAnswerState(),
                    hasPrevious = index > 0,
                    isLast = index >= questions.lastIndex,
                    onPrevious = {
                        if (index > 0) {
                            val previous = index - 1
                            if (resumeKey != null) vm.savePracticeIndex(resumeKey, previous)
                            index = previous
                        }
                    },
                    onNext = {
                        if (index >= questions.lastIndex) {
                            if (resumeKey != null) vm.resetPracticeIndex(resumeKey)
                            finished = true
                        } else {
                            val next = index + 1
                            if (resumeKey != null) vm.savePracticeIndex(resumeKey, next)
                            index = next
                        }
                    },
                    onAnswered = {
                        if (resumeKey != null) {
                            val next = (index + 1).coerceAtMost(questions.lastIndex)
                            vm.savePracticeIndex(resumeKey, next)
                        }
                    },
                )
            }
        }
    }
}

private class PracticeAnswerState {
    var selected by mutableStateOf<Set<String>>(emptySet())
    var fillText by mutableStateOf("")
    var subjectiveText by mutableStateOf("")
    var showReference by mutableStateOf(false)
    var submitted by mutableStateOf(false)
    var result by mutableStateOf<Boolean?>(null)
    var busy by mutableStateOf(false)
}

@Composable
private fun PracticeQuestionContent(
    vm: AppViewModel,
    question: Question,
    displayIndex: Int,
    state: PracticeAnswerState,
    hasPrevious: Boolean,
    isLast: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onAnswered: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val hapticFeedback = LocalHapticFeedback.current
    val scrollState = rememberScrollState()
    val auto = question.isAutoGradable
    val canSubmit = if (question.type == QuestionType.FILL_BLANK) {
        state.fillText.isNotBlank()
    } else {
        state.selected.isNotEmpty()
    }

    fun viewAnswer() {
        if (state.showReference) return
        state.showReference = true
        if (!state.busy) {
            state.busy = true
            scope.launch {
                vm.markViewedAnswer(question.id)
                state.busy = false
            }
        }
    }

    fun submitAuto() {
        if (state.busy || !auto) return
        val correct = objectiveIsCorrect(question, state.selected, state.fillText) ?: false
        state.busy = true
        scope.launch {
            vm.recordAnswer(question.id, correct, "practice")
            state.submitted = true
            state.result = correct
            state.showReference = true
            state.busy = false
            hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
            onAnswered()
        }
    }

    fun selfMark(correct: Boolean) {
        if (state.busy || state.submitted) return
        state.busy = true
        scope.launch {
            vm.recordAnswer(question.id, correct, "practice")
            state.submitted = true
            state.result = correct
            state.busy = false
            hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
            onAnswered()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .scrollEdgeHaptic(scrollState)
            .verticalScroll(scrollState)
            .padding(20.dp)
            .imePadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        QuestionStem(question, displayIndex)
        if (question.type == QuestionType.SINGLE_CHOICE ||
            question.type == QuestionType.MULTIPLE_CHOICE ||
            question.type == QuestionType.TRUE_FALSE
        ) {
            question.options.forEachIndexed { optionIndex, text ->
                val label = optionLabel(optionIndex)
                val isSelected = label in state.selected
                val isCorrect = label in question.answers
                val selectionEnabled = !state.submitted && (!state.showReference || auto)
                OptionRow(
                    label = label,
                    text = text,
                    selected = isSelected,
                    showCorrect = state.showReference && isCorrect,
                    showWrong = state.showReference && isSelected && !isCorrect,
                    enabled = selectionEnabled,
                    onClick = {
                        if (question.type == QuestionType.MULTIPLE_CHOICE) {
                            state.selected = if (isSelected) state.selected - label else state.selected + label
                        } else {
                            state.selected = setOf(label)
                        }
                    },
                )
            }
        }
        if (question.type == QuestionType.FILL_BLANK) {
            MiuixTextField(
                value = state.fillText,
                onValueChange = { state.fillText = it },
                label = "输入答案",
                enabled = !state.submitted && (!state.showReference || auto),
                singleLine = true,
                keyboardType = KeyboardType.Text,
            )
        }
        if (question.type == QuestionType.JUDGMENT_EXPLAIN ||
            question.type == QuestionType.SHORT_ANSWER ||
            question.type == QuestionType.ESSAY
        ) {
            MiuixTextField(
                value = state.subjectiveText,
                onValueChange = { state.subjectiveText = it },
                label = "你的答案（可选）",
                enabled = !state.submitted && !state.showReference,
                singleLine = false,
                maxLines = 6,
                keyboardType = KeyboardType.Text,
            )
        }
        if (state.showReference) {
            if (!state.submitted) {
                Text(
                    text = "查看答案后，本题已记为未掌握；重做答对可以恢复掌握。",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            AnswerCard(question)
        }
        if (state.result != null) {
            Text(
                text = if (state.result == true) "回答正确，已标记为掌握" else "未掌握，继续加油",
                style = MiuixTheme.textStyles.body2,
                color = if (state.result == true) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.error,
            )
        }
        if (!state.submitted && auto) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(
                    text = "提交",
                    onClick = { submitAuto() },
                    enabled = canSubmit && !state.busy,
                    modifier = Modifier.weight(1f),
                )
                if (!state.showReference) {
                    AnimatedTextButton(
                        text = "看答案",
                        onClick = { viewAnswer() },
                        enabled = !state.busy,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        if (!state.submitted && !auto && !state.showReference) {
            PrimaryButton(
                text = "提交并看答案",
                onClick = { viewAnswer() },
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (!state.submitted && state.showReference && !auto) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(
                    text = "答对/掌握",
                    onClick = { selfMark(true) },
                    enabled = !state.busy,
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(
                    text = "答错/未掌握",
                    onClick = { selfMark(false) },
                    enabled = !state.busy,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SecondaryButton(
                text = "上一题",
                onClick = onPrevious,
                enabled = hasPrevious && !state.busy,
                modifier = Modifier.weight(1f),
            )
            SecondaryButton(
                text = if (isLast) "完成" else "下一题",
                onClick = onNext,
                enabled = !state.busy,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}
