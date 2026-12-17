package com.halstar.practice.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.halstar.practice.data.MasteryState
import com.halstar.practice.data.Question
import com.halstar.practice.data.QuestionType
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.Normalizer
import java.util.Locale

val AppCardPadding = PaddingValues(16.dp)

@Composable
fun DetailTopBar(title: String, onBack: (() -> Unit)? = null, subtitle: String = "") {
    SmallTopAppBar(
        title = title,
        subtitle = subtitle,
        defaultWindowInsetsPadding = false,
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                        contentDescription = "返回",
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        },
    )
}

@Composable
fun ScrollableTitleTopBar(title: String, onBack: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MiuixTheme.colorScheme.surface)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                    contentDescription = "返回",
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Text(
            text = title,
            style = MiuixTheme.textStyles.title3,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

@Composable
fun PageHeader(title: String, subtitle: String = "") {
    Column {
        Text(text = title, style = MiuixTheme.textStyles.title1)
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
fun SectionLabel(text: String) {
    SmallTitle(text = text)
}

@Composable
fun LoadingBox(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        top.yukonga.miuix.kmp.basic.CircularProgressIndicator()
    }
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(insideMargin = AppCardPadding, modifier = modifier) {
        Column {
            Text(
                text = label,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(4.dp))
            Text(text = value, style = MiuixTheme.textStyles.title2)
        }
    }
}

@Composable
fun TextInputDialog(
    title: String,
    initial: String,
    label: String,
    confirmLabel: String = "确定",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    val confirmInteraction = remember { MutableInteractionSource() }
    val confirmScale = pressScale(confirmInteraction)
    Dialog(onDismissRequest = onDismiss) {
        Card(insideMargin = AppCardPadding, modifier = Modifier.fillMaxWidth()) {
            Text(text = title, style = MiuixTheme.textStyles.headline2)
            Spacer(Modifier.height(12.dp))
            TextField(
                value = text,
                onValueChange = { text = it },
                label = label,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnimatedTextButton(
                    text = "取消",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { onConfirm(text.trim()) },
                    enabled = text.isNotBlank(),
                    modifier = Modifier.weight(1f).graphicsLayer {
                        scaleX = confirmScale
                        scaleY = confirmScale
                    },
                    interactionSource = confirmInteraction,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(confirmLabel)
                }
            }
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "确定",
    danger: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val confirmInteraction = remember { MutableInteractionSource() }
    val confirmScale = pressScale(confirmInteraction)
    Dialog(onDismissRequest = onDismiss) {
        Card(insideMargin = AppCardPadding, modifier = Modifier.fillMaxWidth()) {
            Text(text = title, style = MiuixTheme.textStyles.headline2)
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnimatedTextButton(
                    text = "取消",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f).graphicsLayer {
                        scaleX = confirmScale
                        scaleY = confirmScale
                    },
                    interactionSource = confirmInteraction,
                    colors = if (danger) {
                        ButtonDefaults.buttonColors(
                            color = MiuixTheme.colorScheme.error,
                            contentColor = MiuixTheme.colorScheme.onError,
                        )
                    } else {
                        ButtonDefaults.buttonColorsPrimary()
                    },
                ) {
                    Text(confirmLabel)
                }
            }
        }
    }
}

@Composable
fun TypeBadge(type: QuestionType) {
    Box(
        modifier = Modifier
            .background(MiuixTheme.colorScheme.secondaryContainer, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = type.label,
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSecondaryContainer,
        )
    }
}

@Composable
fun MasteryBadge(state: MasteryState) {
    val background = when (state) {
        MasteryState.MASTERED -> MiuixTheme.colorScheme.primaryContainer
        MasteryState.UNMASTERED -> MiuixTheme.colorScheme.errorContainer
        MasteryState.UNANSWERED -> MiuixTheme.colorScheme.surfaceContainerHigh
    }
    val content = when (state) {
        MasteryState.MASTERED -> MiuixTheme.colorScheme.onPrimaryContainer
        MasteryState.UNMASTERED -> MiuixTheme.colorScheme.onErrorContainer
        MasteryState.UNANSWERED -> MiuixTheme.colorScheme.onSurfaceVariantSummary
    }
    val label = when (state) {
        MasteryState.MASTERED -> "已掌握"
        MasteryState.UNMASTERED -> "未掌握"
        MasteryState.UNANSWERED -> "未作答"
    }
    Box(
        modifier = Modifier
            .background(background, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2,
            color = content,
        )
    }
}

fun optionLabel(index: Int): String = ('A' + index).toString()

@Composable
fun QuestionStem(question: Question, index: Int? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (question.projectName.isNotBlank()) {
            Text(
                text = listOf(question.subjectName, question.projectName).filter { it.isNotBlank() }.joinToString(" · "),
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (index != null) {
                Text(
                    text = "$index.",
                    style = MiuixTheme.textStyles.title3,
                )
            }
            TypeBadge(question.type)
        }
        Text(
            text = question.stem,
            style = MiuixTheme.textStyles.body1,
        )
    }
}

@Composable
fun OptionRow(
    label: String,
    text: String,
    selected: Boolean = false,
    showCorrect: Boolean = false,
    showWrong: Boolean = false,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val colorScheme = MiuixTheme.colorScheme
    val background = when {
        showCorrect -> colorScheme.primaryContainer
        showWrong -> colorScheme.errorContainer
        selected -> colorScheme.primaryContainer
        else -> colorScheme.surfaceContainerHigh
    }
    val contentColor = when {
        showCorrect -> colorScheme.onPrimaryContainer
        showWrong -> colorScheme.onErrorContainer
        selected -> colorScheme.onPrimaryContainer
        else -> colorScheme.onSurface
    }
    Card(insideMargin = AppCardPadding, 
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.defaultColors(color = background, contentColor = contentColor),
        onClick = if (enabled && onClick != null) onClick else null,
        pressFeedbackType = if (enabled && onClick != null) PressFeedbackType.Sink else PressFeedbackType.None,
    ) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "$label.",
                style = MiuixTheme.textStyles.body1,
                color = contentColor,
            )
            Text(
                text = text,
                style = MiuixTheme.textStyles.body1,
                color = contentColor,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun AnswerCard(question: Question) {
    Card(insideMargin = AppCardPadding, modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "答案",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                text = correctAnswerText(question),
                style = MiuixTheme.textStyles.body2,
            )
            if (question.explanation.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "解析",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Text(
                    text = question.explanation,
                    style = MiuixTheme.textStyles.body2,
                )
            }
        }
    }
}

fun correctAnswerText(question: Question): String {
    if (question.answers.isEmpty()) return "暂无参考答案"
    return when (question.type) {
        QuestionType.SINGLE_CHOICE,
        QuestionType.MULTIPLE_CHOICE,
        QuestionType.TRUE_FALSE -> {
            val labels = question.answers.flatMap { answer ->
                val trimmed = answer.trim()
                if (trimmed.length > 1 && trimmed.all { it in 'A'..'F' }) {
                    trimmed.map { it.toString() }
                } else {
                    listOf(trimmed)
                }
            }
            labels.joinToString("    ") { label ->
                val idx = label.firstOrNull()?.let { it - 'A' } ?: -1
                if (idx in question.options.indices) "$label. ${question.options[idx]}" else label
            }
        }

        QuestionType.FILL_BLANK -> question.answers.joinToString(" / ")
        else -> question.answers.joinToString("\n")
    }
}

fun normalizeFillAnswer(value: String): String {
    val nfkc = Normalizer.normalize(value, Normalizer.Form.NFKC).lowercase(Locale.ROOT)
    return nfkc.filter { it.isLetterOrDigit() }
}

fun objectiveIsCorrect(question: Question, selected: Set<String>, text: String): Boolean? {
    if (!question.isAutoGradable) return null
    return when (question.type) {
        QuestionType.SINGLE_CHOICE,
        QuestionType.TRUE_FALSE -> selected.size == 1 && selected.first() == question.answers.firstOrNull()

        QuestionType.MULTIPLE_CHOICE -> selected.toSet() == question.answers.toSet()
        QuestionType.FILL_BLANK -> {
            val normalized = normalizeFillAnswer(text)
            normalized.isNotEmpty() && question.answers.any { normalizeFillAnswer(it) == normalized }
        }

        else -> null
    }
}

fun formatPercent(numerator: Int, denominator: Int): String {
    if (denominator <= 0) return "—"
    return String.format(Locale.US, "%.1f%%", numerator * 100.0 / denominator)
}

fun formatDuration(seconds: Int): String {
    val s = seconds.coerceAtLeast(0)
    val minutes = s / 60
    val remaining = s % 60
    return if (minutes > 0) "${minutes}分${remaining}秒" else "${remaining}秒"
}

@Composable
fun MiuixTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    maxLines: Int = if (singleLine) 1 else 5,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = singleLine,
        maxLines = maxLines,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = visualTransformation,
    )
}

@Composable
fun PasswordTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    MiuixTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier = modifier,
        visualTransformation = PasswordVisualTransformation(),
    )
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = pressScale(interactionSource)
    Button(
        onClick = onClick,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        enabled = enabled,
        interactionSource = interactionSource,
        colors = ButtonDefaults.buttonColors(),
    ) {
        Text(text = text)
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = pressScale(interactionSource)
    Button(
        onClick = onClick,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        enabled = enabled,
        interactionSource = interactionSource,
        colors = ButtonDefaults.buttonColorsPrimary(),
    ) {
        Text(text = text)
    }
}

@Composable
fun AnimatedTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = pressScale(interactionSource)
    TextButton(
        text = text,
        onClick = onClick,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        enabled = enabled,
        interactionSource = interactionSource,
    )
}

@Composable
fun CompactTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = pressScale(interactionSource)
    TextButton(
        text = text,
        onClick = onClick,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        enabled = enabled,
        cornerRadius = 10.dp,
        minWidth = 0.dp,
        minHeight = 30.dp,
        insideMargin = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
        textStyle = MiuixTheme.textStyles.footnote1,
        interactionSource = interactionSource,
    )
}

@Composable
fun SegmentedSwitch(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MiuixTheme.colorScheme.surfaceContainerHigh)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val scale by animateFloatAsState(
                targetValue = if (pressed) 0.95f else 1f,
                animationSpec = spring(dampingRatio = 0.55f, stiffness = 650f),
                label = "segmentScale",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        if (selected) MiuixTheme.colorScheme.primaryContainer else Color.Transparent,
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                    ) { onSelect(index) }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MiuixTheme.textStyles.footnote1,
                    color = if (selected) {
                        MiuixTheme.colorScheme.onPrimaryContainer
                    } else {
                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                    },
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun OrderSwitch(
    shuffle: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val controller = LocalDropdownController.current
    DropdownValueButton(
        text = if (shuffle) "乱序" else "顺序",
        onClick = { bounds ->
            controller?.open(
                options = listOf("顺序", "乱序"),
                selectedIndex = if (shuffle) 1 else 0,
                anchorBounds = bounds,
            ) { index -> onChange(index == 1) }
        },
        modifier = modifier,
    )
}

@Composable
private fun pressScale(interactionSource: MutableInteractionSource): Float {
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    return animateFloatAsState(
        targetValue = when {
            pressed -> 0.94f
            focused -> 1.025f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 650f),
        label = "pressScale",
    ).value
}

@Composable
fun TruncatedText(text: String, maxLines: Int = 2) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.body1,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}
