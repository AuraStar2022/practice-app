package com.halstar.practice.ui

import android.content.Intent
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.basic.CardDefaults

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.halstar.practice.data.DayStat
import com.halstar.practice.data.ExamRecord
import com.halstar.practice.data.StatBucket
import com.halstar.practice.data.StatsSummary
import com.halstar.practice.data.TypeStat
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StatsScreen(vm: AppViewModel, onBack: () -> Unit) {
    LaunchedEffect(Unit) { vm.refreshAll() }
    val stats = vm.stats
    Column(Modifier.fillMaxSize()) {
        DetailTopBar(title = "数据统计", onBack = onBack)
        if (stats == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                LoadingBox(Modifier.fillMaxWidth())
            }
        } else {
            StatsContent(stats)
        }
    }
}

@Composable
private fun StatsContent(stats: StatsSummary) {
    val listState = rememberLazyListState()
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().scrollEdgeHaptic(listState),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("覆盖题目", "${stats.covered}/${stats.totalQuestions}", Modifier.weight(1f))
                StatTile("总答题次数", "${stats.totalAttempts}", Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("已掌握", "${stats.mastered}", Modifier.weight(1f))
                StatTile("未掌握", "${stats.unmastered}", Modifier.weight(1f))
                StatTile("未作答", "${stats.unanswered}", Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("首次正确率", formatPercent(stats.firstCorrect, stats.firstAttempted), Modifier.weight(1f))
                StatTile("累计正确率", formatPercent(stats.totalCorrect, stats.totalAttempts), Modifier.weight(1f))
            }
        }
        item { SectionLabel("近 7 天答题") }
        item { DailyChart(stats.daily) }
        item { SectionLabel("按学科") }
        item { SubjectStatsCard(stats.subjectStats) }
        item { SectionLabel("考试记录") }
        item {
            val context = LocalContext.current
            val hapticFeedback = LocalHapticFeedback.current
            Card(
                insideMargin = AppCardPadding,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                    context.startActivity(Intent(context, ExamRecordsActivity::class.java))
                },
                pressFeedbackType = PressFeedbackType.Sink,
                colors = CardDefaults.defaultColors(
                    color = MiuixTheme.colorScheme.surfaceContainer,
                    contentColor = MiuixTheme.colorScheme.onSurfaceContainer,
                ),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "查看考试记录", style = MiuixTheme.textStyles.headline2)
                        Text(
                            text = "共 ${stats.examCount} 次考试",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    Text(
                        text = "›",
                        style = MiuixTheme.textStyles.title3,
                        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                    )
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun DailyChart(daily: List<DayStat>) {
    val maxAttempts = daily.maxOfOrNull { it.attempts } ?: 0
    Card(insideMargin = AppCardPadding, modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().height(120.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                daily.forEach { day ->
                    val barHeight = if (maxAttempts == 0) 4 else (4 + 88 * day.attempts / maxAttempts)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Text(
                            text = if (day.attempts > 0) day.attempts.toString() else "",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height(barHeight.dp)
                                .background(MiuixTheme.colorScheme.primary, RoundedCornerShape(5.dp)),
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                daily.forEach { day ->
                    Text(
                        text = day.label,
                        modifier = Modifier.weight(1f),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}

@Composable
private fun SubjectStatsCard(list: List<StatBucket>) {
    Card(insideMargin = AppCardPadding, modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (list.isEmpty()) {
                StatsEmpty()
            } else {
                list.forEach { item ->
                    StatsBucketRow(
                        title = item.name,
                        detail = "已掌握 ${item.mastered}/${item.total} · 未掌握 ${item.unmastered} · 未作答 ${item.unanswered}\n答题 ${item.attempts} · 正确率 ${formatPercent(item.correct, item.attempts)}",
                    )
                }
            }
        }
    }
}

@Composable
private fun StatsEmpty() {
    Text(
        text = "暂无数据",
        style = MiuixTheme.textStyles.body2,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
}

@Composable
private fun StatsBucketRow(title: String, detail: String, subtitle: String = "") {
    Column {
        Text(text = title, style = MiuixTheme.textStyles.body1)
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Text(
            text = detail,
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}
