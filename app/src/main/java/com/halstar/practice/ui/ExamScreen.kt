package com.halstar.practice.ui

import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.halstar.practice.data.ProjectDetail
import com.halstar.practice.data.Question
import com.halstar.practice.data.QuestionType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale

@Composable
fun ExamScreen(
    vm: AppViewModel,
    projectId: Long?,
    subjectId: Long?,
    initialShuffle: Boolean,
    sampleMode: String,
    sampleValue: Int,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var examTitle by remember { mutableStateOf("") }
    var examScopeType by remember { mutableStateOf(if (projectId != null) "project" else "subject") }
    var examSubjectId by remember { mutableStateOf(subjectId ?: 0L) }
    var examProjectId by remember { mutableStateOf(projectId ?: 0L) }
    var questions by remember { mutableStateOf<List<Question>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var submitted by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var sessionId by remember { mutableStateOf<Long?>(null) }
    var usedSeconds by remember { mutableIntStateOf(0) }
    var showSubmitConfirm by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    val selectedMap = remember { mutableStateMapOf<Long, Set<String>>() }
    val textMap = remember { mutableStateMapOf<Long, String>() }
    val resultMap = remember { mutableStateMapOf<Long, Boolean>() }
    val startedAtWall = remember { System.currentTimeMillis() }
    val startedElapsed = remember { SystemClock.elapsedRealtime() }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    val examListState = rememberLazyListState()

    LaunchedEffect(projectId, subjectId, initialShuffle, sampleMode, sampleValue) {
        val result = runCatching {
            if (projectId != null) {
                val detail = vm.loadProjectDetail(projectId)
                examTitle = detail?.project?.name ?: "项目"
                examSubjectId = detail?.project?.subjectId ?: 0L
                detail?.questions ?: emptyList()
            } else {
                val sid = subjectId ?: error("缺少学科")
                examTitle = vm.subjects.firstOrNull { it.subject.id == sid }?.subject?.name ?: "学科"
                examSubjectId = sid
                vm.loadSubjectQuestions(sid)
            }
        }
        val loaded = result.getOrDefault(emptyList())
        questions = if (initialShuffle) {
            val shuffled = loaded.shuffled()
            if (loaded.isEmpty()) {
                shuffled
            } else {
                when (sampleMode) {
                    "percent" -> {
                        val count = ((loaded.size * sampleValue + 99) / 100).coerceIn(1, loaded.size)
                        shuffled.take(count)
                    }

                    "count" -> shuffled.take(sampleValue.coerceIn(1, loaded.size))
                    else -> shuffled
                }
            }
        } else {
            loaded
        }
        error = result.exceptionOrNull()?.message
        loading = false
    }

    fun submitExam() {
        if (submitting || submitted || questions.isEmpty()) return
        submitting = true
        val autoQuestions = questions.filter { it.isAutoGradable }
        val objectiveResults = mutableMapOf<Long, Boolean>()
        var objectiveCorrect = 0
        autoQuestions.forEach { q ->
            val correct = objectiveIsCorrect(
                q,
                selectedMap[q.id].orEmpty(),
                textMap[q.id].orEmpty(),
            ) ?: false
            objectiveResults[q.id] = correct
            if (correct) objectiveCorrect += 1
        }
        val subjectiveTotal = questions.size - autoQuestions.size
        val elapsed = ((SystemClock.elapsedRealtime() - startedElapsed) / 1000L).toInt()
        scope.launch {
            try {
                val sid = vm.createExamSession(
                    projectId = examProjectId,
                    subjectId = examSubjectId,
                    scopeType = examScopeType,
                    title = if (examScopeType == "subject") "$examTitle · 学科考试" else examTitle,
                    startedAt = startedAtWall,
                    finishedAt = System.currentTimeMillis(),
                    total = questions.size,
                    objectiveTotal = autoQuestions.size,
                    objectiveCorrect = objectiveCorrect,
                    subjectiveTotal = subjectiveTotal,
                    userDurationSec = elapsed,
                )
                resultMap.putAll(objectiveResults)
                sessionId = sid
                usedSeconds = elapsed
                submitted = true
                vm.refreshAll()
            } catch (e: Exception) {
                Toast.makeText(context, e.message ?: "交卷失败", Toast.LENGTH_SHORT).show()
            } finally {
                submitting = false
            }
        }
    }

    LaunchedEffect(submitted, questions.isNotEmpty()) {
        if (submitted || questions.isEmpty()) return@LaunchedEffect
        while (true) {
            elapsedSeconds = ((SystemClock.elapsedRealtime() - startedElapsed) / 1000L).toInt()
            delay(250)
        }
    }

    BackHandler(enabled = !submitting) {
        if (submitted) onBack() else showExitConfirm = true
    }

    fun selfMark(question: Question, correct: Boolean) {
        val sid = sessionId ?: return
        if (resultMap.containsKey(question.id)) return
        scope.launch {
            vm.recordExamSelfMark(question.id, correct, sid)
            resultMap[question.id] = correct
        }
    }

    Column(Modifier.fillMaxSize()) {
        DetailTopBar(
            title = if (examTitle.isNotBlank()) {
                if (examScopeType == "subject") "$examTitle · 学科考试" else "$examTitle · 考试"
            } else {
                "考试模式"
            },
            onBack = { if (submitted) onBack() else showExitConfirm = true },
            subtitle = when {
                loading -> ""
                submitted -> "已交卷"
                else -> "已用时 ${formatRemaining(elapsedSeconds)}"
            },
        )
        if (loading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (questions.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(20.dp)) {
                Text(
                    text = error ?: if (examScopeType == "subject") "这个学科还没有题目" else "这个项目还没有题目",
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        } else if (!submitted) {
            val answeredCount = questions.count { question ->
                when (question.type) {
                    QuestionType.SINGLE_CHOICE,
                    QuestionType.MULTIPLE_CHOICE,
                    QuestionType.TRUE_FALSE -> selectedMap[question.id].orEmpty().isNotEmpty()
                    QuestionType.FILL_BLANK,
                    QuestionType.JUDGMENT_EXPLAIN,
                    QuestionType.SHORT_ANSWER,
                    QuestionType.ESSAY -> textMap[question.id].orEmpty().isNotBlank()
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "已答 $answeredCount / ${questions.size}",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "正计时",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            LazyColumn(
                state = examListState,
                modifier = Modifier.weight(1f).fillMaxWidth().scrollEdgeHaptic(examListState),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(questions, key = { _, q -> q.id }) { index, question ->
                    ExamQuestionCard(
                        question = question,
                        index = index + 1,
                        selected = selectedMap[question.id].orEmpty(),
                        text = textMap[question.id].orEmpty(),
                        onSelectedChange = { selectedMap[question.id] = it },
                        onTextChange = { textMap[question.id] = it },
                    )
                }
            }
            Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
                PrimaryButton(
                    text = if (submitting) "正在交卷…" else "交卷",
                    onClick = { showSubmitConfirm = true },
                    enabled = !submitting,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            ExamResultList(
                questions = questions,
                selectedMap = selectedMap,
                textMap = textMap,
                resultMap = resultMap,
                usedSeconds = usedSeconds,
                submitting = submitting,
                onSelfMark = { question, correct -> selfMark(question, correct) },
                onBack = onBack,
                backLabel = if (examScopeType == "subject") "返回学科" else "返回项目",
                modifier = Modifier.weight(1f),
            )
        }
    }

    if (showSubmitConfirm) {
        val unanswered = questions.count { question ->
            when (question.type) {
                QuestionType.SINGLE_CHOICE,
                QuestionType.MULTIPLE_CHOICE,
                QuestionType.TRUE_FALSE -> selectedMap[question.id].orEmpty().isEmpty()
                QuestionType.FILL_BLANK,
                QuestionType.JUDGMENT_EXPLAIN,
                QuestionType.SHORT_ANSWER,
                QuestionType.ESSAY -> textMap[question.id].orEmpty().isBlank()
            }
        }
        ConfirmDialog(
            title = "交卷",
            message = if (unanswered > 0) "还有 $unanswered 题未作答，确定交卷吗？" else "确定交卷吗？",
            confirmLabel = "交卷",
            onDismiss = { showSubmitConfirm = false },
            onConfirm = {
                showSubmitConfirm = false
                submitExam()
            },
        )
    }

    if (showExitConfirm) {
        ConfirmDialog(
            title = "退出考试",
            message = "退出后本次考试不会保存，确定退出吗？",
            confirmLabel = "退出",
            danger = true,
            onDismiss = { showExitConfirm = false },
            onConfirm = {
                showExitConfirm = false
                onBack()
            },
        )
    }
}

private fun formatRemaining(seconds: Int): String {
    val s = seconds.coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d", s / 60, s % 60)
}

@Composable
private fun ExamQuestionCard(
    question: Question,
    index: Int,
    selected: Set<String>,
    text: String,
    onSelectedChange: (Set<String>) -> Unit,
    onTextChange: (String) -> Unit,
) {
    Card(insideMargin = AppCardPadding, modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            QuestionStem(question, index)
            if (question.type == QuestionType.SINGLE_CHOICE ||
                question.type == QuestionType.MULTIPLE_CHOICE ||
                question.type == QuestionType.TRUE_FALSE
            ) {
                question.options.forEachIndexed { optionIndex, optionText ->
                    val label = optionLabel(optionIndex)
                    val isSelected = label in selected
                    OptionRow(
                        label = label,
                        text = optionText,
                        selected = isSelected,
                        enabled = true,
                        onClick = {
                            if (question.type == QuestionType.MULTIPLE_CHOICE) {
                                onSelectedChange(if (isSelected) selected - label else selected + label)
                            } else {
                                onSelectedChange(setOf(label))
                            }
                        },
                    )
                }
            }
            if (question.type == QuestionType.FILL_BLANK) {
                MiuixTextField(
                    value = text,
                    onValueChange = onTextChange,
                    label = "输入答案",
                    singleLine = true,
                    keyboardType = KeyboardType.Text,
                )
            }
            if (question.type == QuestionType.JUDGMENT_EXPLAIN ||
                question.type == QuestionType.SHORT_ANSWER ||
                question.type == QuestionType.ESSAY
            ) {
                MiuixTextField(
                    value = text,
                    onValueChange = onTextChange,
                    label = "写出你的答案（可选）",
                    singleLine = false,
                    maxLines = 6,
                    keyboardType = KeyboardType.Text,
                )
            }
        }
    }
}

@Composable
private fun ExamResultList(
    questions: List<Question>,
    selectedMap: Map<Long, Set<String>>,
    textMap: Map<Long, String>,
    resultMap: Map<Long, Boolean>,
    usedSeconds: Int,
    submitting: Boolean,
    onSelfMark: (Question, Boolean) -> Unit,
    onBack: () -> Unit,
    backLabel: String = "返回项目",
    modifier: Modifier = Modifier,
) {
    val objectiveQuestions = questions.filter { it.isAutoGradable }
    val subjectiveQuestions = questions.filter { !it.isAutoGradable }
    val objectiveCorrect = objectiveQuestions.count { resultMap[it.id] == true }
    val subjectiveMarked = subjectiveQuestions.count { resultMap.containsKey(it.id) }
    val subjectiveCorrect = subjectiveQuestions.count { resultMap[it.id] == true }
    val allMarked = subjectiveMarked == subjectiveQuestions.size
    val overallCorrect = objectiveCorrect + subjectiveCorrect
    val listState = rememberLazyListState()
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth().scrollEdgeHaptic(listState),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(insideMargin = AppCardPadding, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("成绩", style = MiuixTheme.textStyles.title2)
                    Text(
                        text = "客观题：$objectiveCorrect / ${objectiveQuestions.size}（自动判定）",
                        style = MiuixTheme.textStyles.body2,
                    )
                    Text(
                        text = "主观题：已自评 $subjectiveMarked / ${subjectiveQuestions.size}，答对 $subjectiveCorrect",
                        style = MiuixTheme.textStyles.body2,
                    )
                    if (allMarked) {
                        Text(
                            text = "总分：$overallCorrect / ${questions.size}（${formatPercent(overallCorrect, questions.size)}）",
                            style = MiuixTheme.textStyles.headline2,
                        )
                    } else {
                        Text(
                            text = "主观题全部自评后显示总分",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    Text(
                        text = "用时：${formatDuration(usedSeconds)}",
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
        item {
            Text(
                text = "逐题回顾",
                style = MiuixTheme.textStyles.title3,
            )
        }
        itemsIndexed(questions, key = { _, q -> q.id }) { index, question ->
            ExamReviewCard(
                question = question,
                index = index + 1,
                selected = selectedMap[question.id].orEmpty(),
                text = textMap[question.id].orEmpty(),
                result = resultMap[question.id],
                onSelfMark = { correct -> onSelfMark(question, correct) },
            )
        }
        item {
            PrimaryButton(
                text = backLabel,
                onClick = onBack,
                enabled = !submitting,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun ExamReviewCard(
    question: Question,
    index: Int,
    selected: Set<String>,
    text: String,
    result: Boolean?,
    onSelfMark: (Boolean) -> Unit,
) {
    Card(insideMargin = AppCardPadding, modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            QuestionStem(question, index)
            if (question.type == QuestionType.SINGLE_CHOICE ||
                question.type == QuestionType.MULTIPLE_CHOICE ||
                question.type == QuestionType.TRUE_FALSE
            ) {
                question.options.forEachIndexed { optionIndex, optionText ->
                    val label = optionLabel(optionIndex)
                    val isSelected = label in selected
                    val isCorrectOption = label in question.answers
                    OptionRow(
                        label = label,
                        text = optionText,
                        selected = isSelected,
                        showCorrect = result != null && isCorrectOption,
                        showWrong = result == false && isSelected && !isCorrectOption,
                        enabled = false,
                    )
                }
            }
            if (question.type == QuestionType.FILL_BLANK &&
                text.isNotBlank()
            ) {
                Text(
                    text = "你的作答：$text",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            if ((question.type == QuestionType.JUDGMENT_EXPLAIN ||
                    question.type == QuestionType.SHORT_ANSWER ||
                    question.type == QuestionType.ESSAY) && text.isNotBlank()
            ) {
                Text(
                    text = "你的作答：$text",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            AnswerCard(question)
            if (question.type.autoGradable && question.isAutoGradable) {
                Text(
                    text = if (result == true) "回答正确" else "回答错误",
                    style = MiuixTheme.textStyles.body2,
                    color = if (result == true) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.error,
                )
            } else if (!question.isAutoGradable) {
                if (result == null) {
                    if (question.type.autoGradable) {
                        Text(
                            text = "该题没有参考答案，请自评",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    } else {
                        Text(
                            text = "请对照参考答案自评",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PrimaryButton(
                            text = "答对/掌握",
                            onClick = { onSelfMark(true) },
                            modifier = Modifier.weight(1f),
                        )
                        SecondaryButton(
                            text = "答错/未掌握",
                            onClick = { onSelfMark(false) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Text(
                        text = if (result == true) "已自评：掌握" else "已自评：未掌握",
                        style = MiuixTheme.textStyles.body2,
                        color = if (result == true) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
