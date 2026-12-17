package com.halstar.practice.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AppSettings
import top.yukonga.miuix.kmp.icon.symbol.BookCourseSchedule
import top.yukonga.miuix.kmp.icon.symbol.Profile
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

sealed interface Screen {
    data object Tabs : Screen
    data class Subject(val id: Long) : Screen
    data class Project(val id: Long) : Screen
    data class Browse(val projectId: Long?, val subjectId: Long?) : Screen
    data class Practice(
        val projectId: Long?,
        val subjectId: Long?,
        val onlyUnmastered: Boolean,
        val shuffle: Boolean,
        val title: String,
    ) : Screen
    data class Exam(
        val projectId: Long?,
        val subjectId: Long?,
        val shuffle: Boolean,
        val sampleMode: String = "all",
        val sampleValue: Int = 0,
    ) : Screen
    data object Stats : Screen
    data object Manage : Screen
    data object Import : Screen
}

private const val SCREEN_SEPARATOR = "\u0001"

private fun encodeScreen(screen: Screen): String = when (screen) {
    Screen.Tabs -> "tabs"
    is Screen.Subject -> "subject${SCREEN_SEPARATOR}${screen.id}"
    is Screen.Project -> "project${SCREEN_SEPARATOR}${screen.id}"
    is Screen.Browse -> listOf(
        "browse",
        screen.projectId?.toString() ?: "",
        screen.subjectId?.toString() ?: "",
    ).joinToString(SCREEN_SEPARATOR)
    is Screen.Practice -> listOf(
        "practice",
        screen.projectId?.toString() ?: "",
        screen.subjectId?.toString() ?: "",
        screen.onlyUnmastered.toString(),
        screen.shuffle.toString(),
        screen.title,
    ).joinToString(SCREEN_SEPARATOR)

    is Screen.Exam -> listOf(
        "exam",
        screen.projectId?.toString() ?: "",
        screen.subjectId?.toString() ?: "",
        screen.shuffle.toString(),
        screen.sampleMode,
        screen.sampleValue.toString(),
    ).joinToString(SCREEN_SEPARATOR)

    Screen.Stats -> "stats"
    Screen.Manage -> "manage"
    Screen.Import -> "import"
}

private fun decodeScreen(raw: String): Screen {
    val parts = raw.split(SCREEN_SEPARATOR)
    return when (parts.firstOrNull()) {
        "tabs" -> Screen.Tabs
        "subject" -> Screen.Subject(parts.getOrNull(1)?.toLongOrNull() ?: 0L)
        "project" -> Screen.Project(parts.getOrNull(1)?.toLongOrNull() ?: 0L)
        "browse" -> Screen.Browse(
            projectId = parts.getOrNull(1)?.toLongOrNull(),
            subjectId = parts.getOrNull(2)?.toLongOrNull(),
        )
        "practice" -> Screen.Practice(
            projectId = parts.getOrNull(1)?.toLongOrNull(),
            subjectId = parts.getOrNull(2)?.toLongOrNull(),
            onlyUnmastered = parts.getOrNull(3)?.toBooleanStrictOrNull() ?: false,
            shuffle = parts.getOrNull(4)?.toBooleanStrictOrNull() ?: false,
            title = parts.getOrNull(5) ?: "",
        )

        "exam" -> Screen.Exam(
            projectId = parts.getOrNull(1)?.toLongOrNull(),
            subjectId = parts.getOrNull(2)?.toLongOrNull(),
            shuffle = parts.getOrNull(3)?.toBooleanStrictOrNull() ?: true,
            sampleMode = parts.getOrNull(4) ?: "all",
            sampleValue = parts.getOrNull(5)?.toIntOrNull() ?: 0,
        )

        "stats" -> Screen.Stats
        "manage" -> Screen.Manage
        "import" -> Screen.Import
        else -> Screen.Tabs
    }
}

private val screenListSaver = listSaver<List<Screen>, String>(
    save = { list -> list.map(::encodeScreen) },
    restore = { list -> list.map(::decodeScreen).ifEmpty { listOf(Screen.Tabs) } },
)

private fun screenDepth(screen: Screen): Int = when (screen) {
    Screen.Tabs -> 0
    is Screen.Subject, Screen.Stats, Screen.Manage, Screen.Import -> 1
    is Screen.Project -> 2
    is Screen.Browse, is Screen.Exam -> 3
    is Screen.Practice -> if (screen.projectId == null && screen.subjectId == null) 1 else 3
}

@Composable
fun ShuatiApp(vm: AppViewModel) {
    val context = LocalContext.current
    val colors = if (isAppDarkTheme(vm.themeMode)) darkColorScheme() else lightColorScheme()
    val dropdownController = remember { DropdownController() }
    LaunchedEffect(vm.ready, vm.updateInterval) {
        if (vm.ready) vm.checkForUpdatesIfDue()
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(6 * 60 * 60 * 1000L)
            vm.checkForUpdatesIfDue()
        }
    }
    MiuixTheme(colors = colors) {
        CompositionLocalProvider(
            LocalContentColor provides MiuixTheme.colorScheme.onSurface,
            LocalDropdownController provides dropdownController,
        ) {
            Box(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.surface)) {
                Box(Modifier.fillMaxSize()) {
                    if (!vm.ready) {
                        LoadingBox(Modifier.fillMaxSize())
                    } else {
                        var tab by rememberSaveable { mutableIntStateOf(1) }
                        var backStack by rememberSaveable(stateSaver = screenListSaver) {
                            mutableStateOf(listOf<Screen>(Screen.Tabs))
                        }
                        val screen = backStack.last()

                        fun navigate(next: Screen) {
                            backStack = backStack + next
                        }

                        fun goBack() {
                            if (backStack.size > 1) backStack = backStack.dropLast(1)
                        }

                        BackHandler(enabled = screen !is Screen.Tabs) {
                            goBack()
                        }
                        BackHandler(enabled = screen is Screen.Tabs && tab != 1) {
                            tab = 1
                        }

                        LaunchedEffect(screen, tab) {
                            if (screen is Screen.Tabs) vm.refreshAll()
                        }

                        AnimatedContent(
                            targetState = screen,
                            transitionSpec = {
                                val direction = if (screenDepth(targetState) >= screenDepth(initialState)) 1 else -1
                                (
                                    fadeIn(tween(220)) +
                                        slideInHorizontally(tween(280)) { width -> direction * width / 7 }
                                    ) togetherWith (
                                    fadeOut(tween(160)) +
                                        slideOutHorizontally(tween(220)) { width -> -direction * width / 10 }
                                    )
                            },
                            label = "screenTransition",
                        ) { currentScreen ->
                            if (currentScreen is Screen.Tabs) {
                                Column(Modifier.fillMaxSize()) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .statusBarsPadding(),
                                    ) {
                                        AnimatedContent(
                                            targetState = tab,
                                            transitionSpec = {
                                                val direction = if (targetState > initialState) 1 else -1
                                                (
                                                    fadeIn(tween(180)) +
                                                        slideInHorizontally(tween(220)) { width -> direction * width / 10 }
                                                    ) togetherWith (
                                                    fadeOut(tween(120)) +
                                                        slideOutHorizontally(tween(180)) { width -> -direction * width / 14 }
                                                    )
                                            },
                                            label = "tabTransition",
                                        ) { currentTab ->
                                            when (currentTab) {
                                                0 -> SettingsScreen(vm)
                                                1 -> PracticeHomeScreen(
                                                    vm = vm,
                                                    onOpenSubject = { navigate(Screen.Subject(it)) },
                                                )
                                                else -> MineScreen(
                                                    vm = vm,
                                                    onOpenImport = { navigate(Screen.Import) },
                                                    onOpenStats = { navigate(Screen.Stats) },
                                                    onOpenManage = { navigate(Screen.Manage) },
                                                )
                                            }
                                        }
                                    }
                                    NavigationBar {
                                        NavigationBarItem(
                                            selected = tab == 0,
                                            onClick = {
                                                tab = 0
                                                backStack = listOf(Screen.Tabs)
                                            },
                                            icon = MiuixIcons.Symbol.AppSettings.toImageVector(),
                                            label = "设置",
                                        )
                                        NavigationBarItem(
                                            selected = tab == 1,
                                            onClick = {
                                                tab = 1
                                                backStack = listOf(Screen.Tabs)
                                            },
                                            icon = MiuixIcons.Symbol.BookCourseSchedule.toImageVector(),
                                            label = "刷题",
                                        )
                                        NavigationBarItem(
                                            selected = tab == 2,
                                            onClick = {
                                                tab = 2
                                                backStack = listOf(Screen.Tabs)
                                            },
                                            icon = MiuixIcons.Symbol.Profile.toImageVector(),
                                            label = "我的",
                                        )
                                    }
                                }
                            } else {
                                Column(Modifier.fillMaxSize().systemBarsPadding()) {
                                    when (val current = currentScreen) {
                                        is Screen.Subject -> SubjectScreen(
                                            vm = vm,
                                            subjectId = current.id,
                                            onBack = { goBack() },
                                            onOpenProject = { navigate(Screen.Project(it)) },
                                            onOpenUnmastered = {
                                                navigate(
                                                    Screen.Practice(
                                                        projectId = null,
                                                        subjectId = current.id,
                                                        onlyUnmastered = true,
                                                        shuffle = false,
                                                        title = "未掌握专项",
                                                    ),
                                                )
                                            },
                                            onOpenExam = { shuffle, sampleMode, sampleValue ->
                                                navigate(
                                                    Screen.Exam(
                                                        projectId = null,
                                                        subjectId = current.id,
                                                        shuffle = shuffle,
                                                        sampleMode = sampleMode,
                                                        sampleValue = sampleValue,
                                                    ),
                                                )
                                            },
                                        )

                                        is Screen.Project -> ProjectScreen(
                                            vm = vm,
                                            projectId = current.id,
                                            onBack = { goBack() },
                                            onOpenPractice = { shuffle, title ->
                                                navigate(
                                                    Screen.Practice(
                                                        projectId = current.id,
                                                        subjectId = null,
                                                        onlyUnmastered = false,
                                                        shuffle = shuffle,
                                                        title = title,
                                                    ),
                                                )
                                            },
                                        )

                                        is Screen.Browse -> BrowseScreen(
                                            vm = vm,
                                            projectId = current.projectId,
                                            subjectId = current.subjectId,
                                            onBack = { goBack() },
                                        )

                                        is Screen.Practice -> PracticeScreen(
                                            vm = vm,
                                            projectId = current.projectId,
                                            subjectId = current.subjectId,
                                            onlyUnmastered = current.onlyUnmastered,
                                            shuffle = current.shuffle,
                                            title = current.title,
                                            onBack = { goBack() },
                                        )

                                        is Screen.Exam -> ExamScreen(
                                            vm = vm,
                                            projectId = current.projectId,
                                            subjectId = current.subjectId,
                                            initialShuffle = current.shuffle,
                                            sampleMode = current.sampleMode,
                                            sampleValue = current.sampleValue,
                                            onBack = { goBack() },
                                        )

                                        Screen.Stats -> StatsScreen(vm = vm, onBack = { goBack() })
                                        Screen.Manage -> ManageScreen(
                                            vm = vm,
                                            onBack = { goBack() },
                                            onOpenBrowseSubject = { navigate(Screen.Browse(null, it)) },
                                            onOpenBrowseProject = { navigate(Screen.Browse(it, null)) },
                                        )
                                        Screen.Import -> ImportScreen(
                                            vm = vm,
                                            onBack = { goBack() },
                                            onImported = { _, subjectId ->
                                                vm.refreshAll()
                                                tab = 1
                                                backStack = if (subjectId > 0) {
                                                    listOf(Screen.Tabs, Screen.Subject(subjectId))
                                                } else {
                                                    listOf(Screen.Tabs)
                                                }
                                            },
                                        )

                                        Screen.Tabs -> Unit
                                    }
                                }
                            }
                        }
                    }
                }
                DropdownMenuHost(dropdownController)
            }
            vm.pendingUpdate?.let { update ->
                ConfirmDialog(
                    title = "发现新版本 ${update.tagName}",
                    message = buildString {
                        append("最新版本：${update.name.ifBlank { update.tagName }}")
                        val notes = update.notes.trim()
                        if (notes.isNotEmpty()) {
                            append("\n\n")
                            append(notes.take(500))
                        }
                    },
                    confirmLabel = "去下载",
                    onDismiss = { vm.dismissUpdate() },
                    onConfirm = {
                        vm.dismissUpdate()
                        val url = update.htmlUrl.ifBlank {
                            "https://github.com/AuraStar2022/practice-app/releases"
                        }
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    },
                )
            }
        }
    }
}
