package com.halstar.practice.ui

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.halstar.practice.data.DocumentExtractor
import com.halstar.practice.data.ProjectInfo
import com.halstar.practice.data.SubjectInfo
import com.halstar.practice.data.SubjectWithProjects
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ManageScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    onOpenBrowseSubject: (Long) -> Unit,
    onOpenBrowseProject: (Long) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var renameSubject by remember { mutableStateOf<SubjectInfo?>(null) }
    var addProjectFor by remember { mutableStateOf<SubjectInfo?>(null) }
    var renameProject by remember { mutableStateOf<ProjectInfo?>(null) }
    var deleteSubject by remember { mutableStateOf<SubjectInfo?>(null) }
    var deleteProject by remember { mutableStateOf<ProjectInfo?>(null) }
    val listState = rememberLazyListState()

    fun showResult(result: Result<*>) {
        if (result.isFailure) {
            Toast.makeText(
                context,
                result.exceptionOrNull()?.message ?: "操作失败",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    Column(Modifier.fillMaxSize()) {
        DetailTopBar(title = "题库管理", onBack = onBack)
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().scrollEdgeHaptic(listState),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = "内置题库不可删除；可以在设置里隐藏内置题库。",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            items(vm.subjects, key = { it.subject.id }) { subject ->
                SubjectManageCard(
                    subject = subject,
                    onAddProject = { addProjectFor = subject.subject },
                    onRenameSubject = { renameSubject = subject.subject },
                    onDeleteSubject = { deleteSubject = subject.subject },
                    onRenameProject = { renameProject = it },
                    onDeleteProject = { deleteProject = it },
                    onBrowseSubject = { onOpenBrowseSubject(subject.subject.id) },
                    onBrowseProject = { onOpenBrowseProject(it) },
                )
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }

    renameSubject?.let { subject ->
        TextInputDialog(
            title = "重命名学科",
            initial = subject.name,
            label = "学科名",
            onDismiss = { renameSubject = null },
            onConfirm = { name ->
                renameSubject = null
                scope.launch { showResult(vm.renameSubject(subject.id, name)) }
            },
        )
    }
    addProjectFor?.let { subject ->
        TextInputDialog(
            title = "新建项目",
            initial = "",
            label = "项目名",
            onDismiss = { addProjectFor = null },
            onConfirm = { name ->
                addProjectFor = null
                scope.launch { showResult(vm.addProject(subject.id, name)) }
            },
        )
    }
    renameProject?.let { project ->
        TextInputDialog(
            title = "重命名项目",
            initial = project.name,
            label = "项目名",
            onDismiss = { renameProject = null },
            onConfirm = { name ->
                renameProject = null
                scope.launch { showResult(vm.renameProject(project.id, name)) }
            },
        )
    }
    deleteSubject?.let { subject ->
        ConfirmDialog(
            title = "删除学科",
            message = "删除“${subject.name}”会同时删除它下面的所有项目和题目，且不能恢复。",
            confirmLabel = "删除",
            danger = true,
            onDismiss = { deleteSubject = null },
            onConfirm = {
                deleteSubject = null
                scope.launch { showResult(vm.deleteSubject(subject.id)) }
            },
        )
    }
    deleteProject?.let { project ->
        ConfirmDialog(
            title = "删除项目",
            message = "删除“${project.name}”会同时删除其中的题目和学习记录，且不能恢复。",
            confirmLabel = "删除",
            danger = true,
            onDismiss = { deleteProject = null },
            onConfirm = {
                deleteProject = null
                scope.launch { showResult(vm.deleteProject(project.id)) }
            },
        )
    }
}

@Composable
private fun SubjectManageCard(
    subject: SubjectWithProjects,
    onAddProject: () -> Unit,
    onRenameSubject: () -> Unit,
    onDeleteSubject: () -> Unit,
    onRenameProject: (ProjectInfo) -> Unit,
    onDeleteProject: (ProjectInfo) -> Unit,
    onBrowseSubject: () -> Unit,
    onBrowseProject: (Long) -> Unit,
) {
    var expanded by remember(subject.subject.id) { mutableStateOf(false) }
    var editing by remember(subject.subject.id) { mutableStateOf(false) }
    val hapticFeedback = LocalHapticFeedback.current
    Card(
        insideMargin = AppCardPadding,
        modifier = Modifier.fillMaxWidth(),
        onClick = onBrowseSubject,
        pressFeedbackType = PressFeedbackType.Sink,
    ) {
        Column(
            modifier = Modifier.animateContentSize(tween(220)),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = subject.subject.name,
                        style = MiuixTheme.textStyles.headline2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            if (subject.subject.builtin) append("内置 · ")
                            append("${subject.projects.size} 个项目 · ${subject.total} 题")
                        },
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                CompactTextButton(
                    text = if (editing) "保存" else "编辑",
                    onClick = { editing = !editing },
                )
                CompactTextButton(
                    text = if (expanded) "收起" else "展开",
                    onClick = { expanded = !expanded },
                )
            }
            if (editing) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CompactTextButton(text = "新增项目", onClick = onAddProject, modifier = Modifier.weight(1f))
                    CompactTextButton(text = "重命名", onClick = onRenameSubject, modifier = Modifier.weight(1f))
                    if (!subject.subject.builtin) {
                        CompactTextButton(text = "删除", onClick = onDeleteSubject, modifier = Modifier.weight(1f))
                    }
                }
            }
            if (expanded) {
                if (subject.projects.isEmpty()) {
                    Text(
                        text = "暂无项目",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        subject.projects.forEach { project ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                                        onBrowseProject(project.id)
                                    },
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = project.name, style = MiuixTheme.textStyles.body1)
                                    Text(
                                        text = "${project.total} 题 · 未作答 ${project.unanswered}",
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                                if (editing) {
                                    CompactTextButton(text = "重命名", onClick = { onRenameProject(project) })
                                    if (!project.builtin) {
                                        CompactTextButton(text = "删除", onClick = { onDeleteProject(project) })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ImportScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    onImported: (Long, Long) -> Unit,
) {
    val context = LocalContext.current
    val dropdownController = LocalDropdownController.current
    var uri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var createNewSubject by remember { mutableStateOf(true) }
    var newSubjectName by remember { mutableStateOf("") }
    var selectedSubjectId by remember { mutableStateOf<Long?>(null) }
    val scrollState = rememberScrollState()

    val subjectPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val id = result.data?.getLongExtra(SubjectPickerActivity.EXTRA_SUBJECT_ID, -1L) ?: -1L
            if (id > 0) selectedSubjectId = id
        }
    }

    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) {
            uri = picked
            val display = queryDisplayName(context, picked) ?: "导入题库.pdf"
            fileName = display
            val baseName = DocumentExtractor.displayBaseName(display)
            if (newSubjectName.isBlank()) newSubjectName = baseName
            vm.clearImportState()
        }
    }

    LaunchedEffect(vm.lastImportedProjectId) {
        val id = vm.lastImportedProjectId
        if (id != null) {
            val subjectId = vm.lastImportedSubjectId ?: selectedSubjectId ?: 0L
            vm.clearImportState()
            onImported(id, subjectId)
        }
    }

    val selectedSubject = vm.subjects.firstOrNull { it.subject.id == selectedSubjectId }?.subject
    val hasApiKey = vm.settings.hasApiKey
    val canImport = !vm.importing && uri != null && hasApiKey &&
        if (createNewSubject) newSubjectName.isNotBlank() else selectedSubjectId != null
    val actualProgress = if (vm.importTotal > 0) {
        vm.importDone.toFloat() / vm.importTotal
    } else {
        0f
    }
    val shownProgress by animateFloatAsState(
        targetValue = actualProgress,
        animationSpec = tween(durationMillis = 1200, easing = LinearEasing),
        label = "importProgress",
    )

    Column(Modifier.fillMaxSize()) {
        DetailTopBar(title = "外部题库导入", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .scrollEdgeHaptic(scrollState)
                .verticalScroll(scrollState)
                .padding(20.dp)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Card(insideMargin = AppCardPadding, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(text = "题库文件", style = MiuixTheme.textStyles.headline2)
                    if (fileName.isNotBlank()) {
                        Text(
                            text = fileName,
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    SecondaryButton(
                        text = if (uri == null) "选择文件" else "重新选择",
                        onClick = {
                            fileLauncher.launch(
                                arrayOf(
                                    "application/pdf",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "application/zip",
                                    "application/x-zip-compressed",
                                    "application/octet-stream",
                                ),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !vm.importing,
                    )
                }
            }
            Card(insideMargin = AppCardPadding, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "导入方式", style = MiuixTheme.textStyles.body1)
                            Text(
                                text = if (createNewSubject) "默认新建一个学科" else "加入已有学科",
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        DropdownValueButton(
                            text = if (createNewSubject) "新建学科" else "原有学科",
                            onClick = { bounds ->
                                dropdownController?.open(
                                    options = listOf("新建学科", "导入到原有学科"),
                                    selectedIndex = if (createNewSubject) 0 else 1,
                                    anchorBounds = bounds,
                                ) { index -> createNewSubject = index == 0 }
                            },
                        )
                    }
                    if (createNewSubject) {
                        MiuixTextField(
                            value = newSubjectName,
                            onValueChange = { newSubjectName = it },
                            label = "学科名",
                            enabled = !vm.importing,
                        )
                    } else {
                        SecondaryButton(
                            text = selectedSubject?.name ?: "选择目标学科",
                            onClick = {
                                subjectPickerLauncher.launch(
                                    Intent(context, SubjectPickerActivity::class.java),
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !vm.importing,
                        )
                    }
                }
            }
            if (!hasApiKey) {
                Card(
                    insideMargin = AppCardPadding,
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.defaultColors(
                        color = MiuixTheme.colorScheme.errorContainer,
                        contentColor = MiuixTheme.colorScheme.onErrorContainer,
                    ),
                ) {
                    Text(
                        text = "API 未配置，请先到设置里保存 API key",
                        style = MiuixTheme.textStyles.body2,
                    )
                }
            }
            if (vm.importStatus != null) {
                Card(insideMargin = AppCardPadding, modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator()
                            Text(text = vm.importStatus.orEmpty(), style = MiuixTheme.textStyles.body2)
                        }
                        if (vm.importTotal > 0) {
                            LinearProgressIndicator(
                                progress = { shownProgress },
                                height = 3.dp,
                            )
                            Text(
                                text = "正在解析题目，请稍作等待…",
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }
            if (vm.importError != null) {
                Card(
                    insideMargin = AppCardPadding,
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.defaultColors(
                        color = MiuixTheme.colorScheme.errorContainer,
                        contentColor = MiuixTheme.colorScheme.onErrorContainer,
                    ),
                ) {
                    Text(text = vm.importError.orEmpty(), style = MiuixTheme.textStyles.body2)
                }
            }
            PrimaryButton(
                text = if (vm.importing) "正在导入…" else "开始导入",
                onClick = {
                    val currentUri = uri ?: return@PrimaryButton
                    if (createNewSubject) {
                        val subjectName = newSubjectName.trim()
                        vm.startImport(currentUri, fileName, null, subjectName, subjectName)
                    } else {
                        val subjectId = selectedSubjectId ?: return@PrimaryButton
                        val name = DocumentExtractor.displayBaseName(fileName)
                        vm.startImport(currentUri, fileName, subjectId, null, name)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = canImport,
            )
        }
    }
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
    val projection = arrayOf(OpenableColumns.DISPLAY_NAME)
    return runCatching {
        context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) cursor.getString(index) else null
            } else {
                null
            }
        }
    }.getOrNull()
}
