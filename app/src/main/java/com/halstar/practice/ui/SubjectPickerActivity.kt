package com.halstar.practice.ui

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.halstar.practice.data.AppRepository
import com.halstar.practice.data.SettingsStore
import com.halstar.practice.data.SubjectWithProjects
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

class SubjectPickerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = AppRepository(applicationContext)
        val themeMode = SettingsStore(applicationContext).getThemeMode()
        setContent {
            val colors = if (isAppDarkTheme(themeMode)) darkColorScheme() else lightColorScheme()
            MiuixTheme(colors = colors) {
                CompositionLocalProvider(LocalContentColor provides MiuixTheme.colorScheme.onSurface) {
                    SubjectPickerContent(
                        subjects = remember {
                            val hideBuiltin = repository.settingsStore.isHideBuiltin()
                            repository.getSubjectsWithProjects(includeBuiltin = !hideBuiltin)
                        },
                        onBack = { finish() },
                        onPick = { subjectId ->
                            setResult(
                                Activity.RESULT_OK,
                                Intent().putExtra(EXTRA_SUBJECT_ID, subjectId),
                            )
                            finish()
                        },
                    )
                }
            }
        }
    }

    companion object {
        const val EXTRA_SUBJECT_ID = "subject_id"
    }
}

@Composable
private fun SubjectPickerContent(
    subjects: List<SubjectWithProjects>,
    onBack: () -> Unit,
    onPick: (Long) -> Unit,
) {
    val listState = rememberLazyListState()
    Column(
        Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface)
            .systemBarsPadding(),
    ) {
        DetailTopBar(title = "选择学科", subtitle = "导入到原有学科", onBack = onBack)
        if (subjects.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                Text(
                    text = "还没有学科，先新建一个吧",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth().scrollEdgeHaptic(listState),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(subjects, key = { it.subject.id }) { item ->
                    Card(
                        insideMargin = AppCardPadding,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onPick(item.subject.id) },
                        pressFeedbackType = PressFeedbackType.Sink,
                        colors = CardDefaults.defaultColors(
                            color = MiuixTheme.colorScheme.surfaceContainer,
                            contentColor = MiuixTheme.colorScheme.onSurfaceContainer,
                        ),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = item.subject.name,
                                style = MiuixTheme.textStyles.headline2,
                            )
                            Text(
                                text = buildString {
                                    if (item.subject.builtin) append("内置 · ")
                                    append("${item.projects.size} 个项目 · ${item.total} 题")
                                },
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
        }
    }
}
