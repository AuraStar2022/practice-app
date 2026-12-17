package com.halstar.practice.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.halstar.practice.data.AppRepository
import com.halstar.practice.data.ExamRecord
import com.halstar.practice.data.SettingsStore
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ExamRecordsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settingsStore = SettingsStore(applicationContext)
        val themeMode = settingsStore.getThemeMode()
        val hideBuiltin = settingsStore.isHideBuiltin()
        val records = runCatching {
            AppRepository(applicationContext).getStats(excludeBuiltin = hideBuiltin).exams
        }.getOrDefault(emptyList())
        setContent {
            val colors = if (isAppDarkTheme(themeMode)) darkColorScheme() else lightColorScheme()
            MiuixTheme(colors = colors) {
                CompositionLocalProvider(LocalContentColor provides MiuixTheme.colorScheme.onSurface) {
                    ExamRecordsContent(records = records, onBack = { finish() })
                }
            }
        }
    }
}

@Composable
private fun ExamRecordsContent(records: List<ExamRecord>, onBack: () -> Unit) {
    val listState = rememberLazyListState()
    Column(
        Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface)
            .systemBarsPadding(),
    ) {
        DetailTopBar(title = "考试记录", onBack = onBack)
        if (records.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = "还没有考试记录",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth().scrollEdgeHaptic(listState),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(records, key = { it.id }) { record ->
                    ExamRecordCard(record)
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
        }
    }
}

@Composable
private fun ExamRecordCard(record: ExamRecord) {
    val formatter = remember {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    }
    val displayTitle = record.title.ifBlank { record.projectName }
        .ifBlank { if (record.scopeType == "subject") "学科考试" else "考试" }
    val totalCorrect = record.objectiveCorrect + record.subjectiveCorrect
    Card(insideMargin = AppCardPadding, modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = displayTitle, style = MiuixTheme.textStyles.headline2)
            Text(
                text = "${record.subjectName} · ${formatter.format(Date(record.finishedAt))}",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                text = "成绩：$totalCorrect / ${record.totalQuestions}（${formatPercent(totalCorrect, record.totalQuestions)}）",
                style = MiuixTheme.textStyles.body1,
            )
            Text(
                text = "客观题 ${record.objectiveCorrect}/${record.objectiveTotal}（自动） · 主观题自评 ${record.subjectiveMarked}/${record.subjectiveTotal}，答对 ${record.subjectiveCorrect}",
                style = MiuixTheme.textStyles.body2,
            )
            Text(
                text = "用时：${formatDuration(record.userDurationSec)}",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
