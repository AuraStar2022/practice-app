package com.halstar.practice.ui

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.halstar.practice.data.AiSettings
import com.halstar.practice.data.UpdateIntervals
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.CallOutMenu
import top.yukonga.miuix.kmp.icon.symbol.OpenWithOtherApp
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    var mode by remember { mutableStateOf(vm.settings.mode) }
    var baseUrl by remember { mutableStateOf(vm.settings.baseUrl) }
    var model by remember { mutableStateOf(vm.settings.model) }
    var apiKey by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(!vm.settings.hasApiKey) }
    var apiKeyError by remember { mutableStateOf<String?>(null) }
    var modeAnchor by remember { mutableStateOf(Rect.Zero) }
    var themeAnchor by remember { mutableStateOf(Rect.Zero) }
    var updateAnchor by remember { mutableStateOf(Rect.Zero) }
    val hasKey = vm.settings.hasApiKey
    val dropdownController = LocalDropdownController.current
    val hapticFeedback = LocalHapticFeedback.current

    fun selectMode(newMode: String) {
        val previous = mode
        mode = newMode
        if (previous != newMode) {
            if (newMode == AiSettings.MODE_DEEPSEEK) {
                baseUrl = AiSettings.DEFAULT_DEEPSEEK_BASE
                if (model.isBlank() || model == AiSettings.DEFAULT_CUSTOM_MODEL) model = AiSettings.DEFAULT_DEEPSEEK_MODEL
            } else {
                baseUrl = AiSettings.DEFAULT_CUSTOM_BASE
                if (model.isBlank() || model == AiSettings.DEFAULT_DEEPSEEK_MODEL) model = AiSettings.DEFAULT_CUSTOM_MODEL
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .scrollEdgeHaptic(scrollState)
            .verticalScroll(scrollState)
            .padding(20.dp)
            .imePadding(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PageHeader("设置")
        // All AI settings live in this single block; future features get their own cards.
        Card(insideMargin = AppCardPadding, modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (!editing) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "API 已保存",
                            style = MiuixTheme.textStyles.body1,
                            modifier = Modifier.weight(1f),
                        )
                        CompactTextButton(text = "编辑", onClick = { editing = true })
                    }
                } else {
                    Card(
                        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                            dropdownController?.open(
                                options = listOf("DeepSeek", "其他 API"),
                                selectedIndex = if (mode == AiSettings.MODE_DEEPSEEK) 0 else 1,
                                anchorBounds = modeAnchor,
                            ) { index ->
                                selectMode(if (index == 0) AiSettings.MODE_DEEPSEEK else AiSettings.MODE_CUSTOM)
                            }
                        },
                        pressFeedbackType = PressFeedbackType.Sink,
                        colors = CardDefaults.defaultColors(
                            color = MiuixTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MiuixTheme.colorScheme.onSurfaceContainer,
                        ),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "接口模式",
                                    style = MiuixTheme.textStyles.headline2,
                                )
                                Text(
                                    text = "选择 AI 接口模式",
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.onGloballyPositioned { modeAnchor = it.boundsInWindow() },
                            ) {
                                Text(
                                    text = if (mode == AiSettings.MODE_DEEPSEEK) "DeepSeek" else "其他 API",
                                    style = MiuixTheme.textStyles.body1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                Icon(
                                    imageVector = MiuixIcons.Symbol.CallOutMenu.toImageVector(),
                                    contentDescription = "选择接口模式",
                                    modifier = Modifier.size(18.dp),
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                    MiuixTextField(
                        value = if (mode == AiSettings.MODE_DEEPSEEK) AiSettings.DEFAULT_DEEPSEEK_BASE else baseUrl,
                        onValueChange = { if (mode == AiSettings.MODE_CUSTOM) baseUrl = it },
                        label = if (mode == AiSettings.MODE_DEEPSEEK) "API 地址（DeepSeek 固定）" else "API 地址（https://.../v1）",
                        enabled = mode == AiSettings.MODE_CUSTOM,
                        keyboardType = KeyboardType.Uri,
                    )
                    MiuixTextField(
                        value = model,
                        onValueChange = { model = it },
                        label = "模型名",
                        keyboardType = KeyboardType.Ascii,
                    )
                    PasswordTextField(
                        value = apiKey,
                        onValueChange = {
                            apiKey = it
                            if (apiKeyError != null) apiKeyError = null
                        },
                        label = if (hasKey) "API Key（留空则不修改）" else "API Key",
                        modifier = if (apiKeyError != null) {
                            Modifier.border(
                                width = 2.dp,
                                color = MiuixTheme.colorScheme.error,
                                shape = RoundedCornerShape(16.dp),
                            )
                        } else {
                            Modifier
                        },
                    )
                    if (apiKeyError != null) {
                        Text(
                            text = apiKeyError.orEmpty(),
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.error,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (hasKey) "当前状态：已保存（加密）" else "当前状态：未设置",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                        if (hasKey) {
                            CompactTextButton(
                                text = "清除",
                                onClick = {
                                    scope.launch {
                                        val result = vm.clearApiKey()
                                        if (result.isSuccess) {
                                            apiKey = ""
                                            editing = true
                                            Toast.makeText(context, "API Key 已清除", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(
                                                context,
                                                result.exceptionOrNull()?.message ?: "清除失败",
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                    }
                                },
                            )
                        }
                    }
                    PrimaryButton(
                        text = if (saving) "保存中…" else "保存设置",
                        onClick = {
                            if (!hasKey && apiKey.isBlank()) {
                                apiKeyError = "请填写 API key"
                                return@PrimaryButton
                            }
                            val effectiveBase = if (mode == AiSettings.MODE_DEEPSEEK) {
                                AiSettings.DEFAULT_DEEPSEEK_BASE
                            } else {
                                baseUrl.trim()
                            }
                            val effectiveModel = model.trim().ifEmpty {
                                if (mode == AiSettings.MODE_DEEPSEEK) AiSettings.DEFAULT_DEEPSEEK_MODEL
                                else AiSettings.DEFAULT_CUSTOM_MODEL
                            }
                            if (mode == AiSettings.MODE_CUSTOM && !effectiveBase.startsWith("https://")) {
                                Toast.makeText(context, "API 地址必须以 https:// 开头", Toast.LENGTH_SHORT).show()
                            } else if (effectiveModel.isEmpty()) {
                                Toast.makeText(context, "模型名不能为空", Toast.LENGTH_SHORT).show()
                            } else {
                                saving = true
                                scope.launch {
                                    val result = vm.saveSettings(
                                        mode = mode,
                                        baseUrl = effectiveBase,
                                        model = effectiveModel,
                                        newApiKey = apiKey.takeIf { it.isNotBlank() },
                                    )
                                    saving = false
                                    if (result.isSuccess) {
                                        apiKey = ""
                                        apiKeyError = null
                                        editing = false
                                        Toast.makeText(context, "设置已保存", Toast.LENGTH_SHORT).show()
                                    } else {
                                        apiKeyError = result.exceptionOrNull()?.message ?: "保存失败"
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !saving,
                    )
                    Text(
                        text = "API key 只保存在本机，使用 Android Keystore 加密，不明文落盘；AI 请求由本机直接发往所选接口。",
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }

        Card(
            insideMargin = AppCardPadding,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                dropdownController?.open(
                    options = themeModeOptions(),
                    selectedIndex = themeModeIndex(vm.themeMode),
                    anchorBounds = themeAnchor,
                ) { index -> vm.updateThemeMode(themeModeFromIndex(index)) }
            },
            pressFeedbackType = PressFeedbackType.Sink,
            colors = CardDefaults.defaultColors(
                color = MiuixTheme.colorScheme.surfaceContainer,
                contentColor = MiuixTheme.colorScheme.onSurfaceContainer,
            ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "主题", style = MiuixTheme.textStyles.headline2)
                    Text(
                        text = "选择应用主题",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.onGloballyPositioned { themeAnchor = it.boundsInWindow() },
                ) {
                    Text(
                        text = themeModeLabel(vm.themeMode),
                        style = MiuixTheme.textStyles.body1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Icon(
                        imageVector = MiuixIcons.Symbol.CallOutMenu.toImageVector(),
                        contentDescription = "选择主题",
                        modifier = Modifier.size(18.dp),
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
        Card(insideMargin = AppCardPadding, modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "隐藏内置题库", style = MiuixTheme.textStyles.headline2)
                    Text(
                        text = "隐藏后内置学科和项目不再显示",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Switch(
                    checked = vm.hideBuiltin,
                    onCheckedChange = { vm.updateHideBuiltin(it) },
                )
            }
        }
        Card(
            insideMargin = AppCardPadding,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                context.startActivity(Intent(context, UsageGuideActivity::class.java))
            },
            pressFeedbackType = PressFeedbackType.Sink,
            colors = CardDefaults.defaultColors(
                color = MiuixTheme.colorScheme.surfaceContainer,
                contentColor = MiuixTheme.colorScheme.onSurfaceContainer,
            ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "使用教程", style = MiuixTheme.textStyles.headline2)
                    Text(
                        text = "刷题、考试、导入和设置说明",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Icon(
                    imageVector = MiuixIcons.Symbol.OpenWithOtherApp.toImageVector(),
                    contentDescription = "打开使用教程",
                    modifier = Modifier.size(18.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        Card(
            insideMargin = AppCardPadding,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                dropdownController?.open(
                    options = listOf("关闭自动更新", "15天", "3个月"),
                    selectedIndex = when (vm.updateInterval) {
                        UpdateIntervals.OFF -> 0
                        UpdateIntervals.MONTHS_3 -> 2
                        else -> 1
                    },
                    anchorBounds = updateAnchor,
                ) { index ->
                    vm.updateUpdateInterval(
                        when (index) {
                            0 -> UpdateIntervals.OFF
                            2 -> UpdateIntervals.MONTHS_3
                            else -> UpdateIntervals.DAYS_15
                        },
                    )
                }
            },
            pressFeedbackType = PressFeedbackType.Sink,
            colors = CardDefaults.defaultColors(
                color = MiuixTheme.colorScheme.surfaceContainer,
                contentColor = MiuixTheme.colorScheme.onSurfaceContainer,
            ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "自动更新", style = MiuixTheme.textStyles.headline2)
                    Text(
                        text = "定期向 GitHub 检查新版本",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.onGloballyPositioned { updateAnchor = it.boundsInWindow() },
                ) {
                    Text(
                        text = when (vm.updateInterval) {
                            UpdateIntervals.OFF -> "关闭自动更新"
                            UpdateIntervals.MONTHS_3 -> "3个月"
                            else -> "15天"
                        },
                        style = MiuixTheme.textStyles.body1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Icon(
                        imageVector = MiuixIcons.Symbol.CallOutMenu.toImageVector(),
                        contentDescription = "选择自动更新间隔",
                        modifier = Modifier.size(18.dp),
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
        Card(
            insideMargin = AppCardPadding,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                context.startActivity(Intent(context, AboutActivity::class.java))
            },
            pressFeedbackType = PressFeedbackType.Sink,
            colors = CardDefaults.defaultColors(
                color = MiuixTheme.colorScheme.surfaceContainer,
                contentColor = MiuixTheme.colorScheme.onSurfaceContainer,
            ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "关于", style = MiuixTheme.textStyles.headline2)
                    Text(
                        text = "版本信息与作者",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Icon(
                    imageVector = MiuixIcons.Symbol.OpenWithOtherApp.toImageVector(),
                    contentDescription = "打开关于",
                    modifier = Modifier.size(18.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
fun MineScreen(
    vm: AppViewModel,
    onOpenImport: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenManage: () -> Unit,
) {
    val stats = vm.stats
    val subjectCount = vm.subjects.size
    val projectCount = vm.subjects.sumOf { it.projects.size }
    val listState = rememberLazyListState()
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().scrollEdgeHaptic(listState),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { PageHeader("我的") }
        item { Spacer(Modifier.height(4.dp)) }
        item {
            MenuCard(
                title = "外部题库导入",
                subtitle = "选择 PDF / DOCX / ZIP，用 AI 整理成题库",
                onClick = onOpenImport,
            )
        }
        item {
            MenuCard(
                title = "数据统计",
                subtitle = "已覆盖 ${stats?.covered ?: 0}/${stats?.totalQuestions ?: 0} 题，查看学习情况",
                onClick = onOpenStats,
            )
        }
        item {
            MenuCard(
                title = "题库管理",
                subtitle = "$subjectCount 个学科 · $projectCount 个项目",
                onClick = onOpenManage,
            )
        }
        item {
            Text(
                text = "题库数据保存在本机，应用不登录、不云同步。",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun MenuCard(title: String, subtitle: String, onClick: () -> Unit) {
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
            Text(text = title, style = MiuixTheme.textStyles.headline2)
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
