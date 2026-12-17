package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.Localization
import com.example.ui.screens.FocusRunnerOverlay
import com.example.ui.screens.RoutineEditorOverlay
import com.example.ui.screens.RoutinesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.TemplatesScreen
import com.example.ui.theme.RoutineFlowTheme
import com.example.ui.theme.RoutineFlowThemeTokens
import com.example.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RoutineFlowApp(viewModel: RoutineViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val runnerState by viewModel.runnerState.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()

    val isDark = uiState.settings.isDarkMode
    val language = uiState.settings.language
    val layoutDirection = if (language == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr
    val strings = remember(language) { Localization.forLanguage(language) }

    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // Keep system status/nav bar icon contrast aligned with Dark/Light mode
    SideEffect {
        val window = context.findActivity()?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Zero-permission SAF JSON Export & Import launchers
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val success = withContext(Dispatchers.IO) {
                try {
                    val json = viewModel.generateExportJson()
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    } != null
                } catch (_: Exception) {
                    false
                }
            }
            viewModel.notifyExportResult(success)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val content = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                } catch (_: Exception) {
                    null
                }
            }
            if (content != null) {
                viewModel.importBackupJson(content)
            } else {
                viewModel.importBackupJson("")
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        RoutineFlowTheme(darkTheme = isDark) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isWideScreen = maxWidth >= 600.dp

                    val navItems = remember(strings) {
                        listOf(
                            NavDestination(AppTab.ROUTINES, strings.navRoutines, Icons.Rounded.Checklist, Icons.Outlined.Checklist, "nav_routines"),
                            NavDestination(AppTab.TEMPLATES, strings.navTemplates, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_templates"),
                            NavDestination(AppTab.STATS, strings.navStats, Icons.Rounded.BarChart, Icons.Outlined.BarChart, "nav_stats"),
                            NavDestination(AppTab.SETTINGS, strings.navSettings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
                        )
                    }

                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                        topBar = {
                            RoutineFlowTopBar(
                                todayLabel = DateUtils.formattedTodayLabel(language),
                                streakCount = uiState.streakCount,
                                strings = strings,
                                onCreateRoutine = viewModel::openNewRoutineEditor
                            )
                        },
                        bottomBar = {
                            if (!isWideScreen) {
                                RoutineFlowBottomBar(
                                    items = navItems,
                                    selectedTab = uiState.selectedTab,
                                    onSelectTab = viewModel::selectTab
                                )
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (isWideScreen) {
                                RoutineFlowNavRail(
                                    items = navItems,
                                    selectedTab = uiState.selectedTab,
                                    onSelectTab = viewModel::selectTab
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Crossfade(
                                    targetState = uiState.selectedTab,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .widthIn(max = 600.dp),
                                    label = "tab_crossfade"
                                ) { tab ->
                                    when (tab) {
                                        AppTab.ROUTINES -> RoutinesScreen(
                                            uiState = uiState,
                                            strings = strings,
                                            onSelectDay = viewModel::selectDay,
                                            onToggleShowAll = viewModel::toggleShowAll,
                                            onStartRoutine = viewModel::startRunner,
                                            onEditRoutine = viewModel::openEditRoutineEditor,
                                            onCreateRoutine = viewModel::openNewRoutineEditor
                                        )

                                        AppTab.TEMPLATES -> TemplatesScreen(
                                            language = language,
                                            strings = strings,
                                            onAddTemplate = viewModel::addTemplate
                                        )

                                        AppTab.STATS -> StatsScreen(
                                            uiState = uiState,
                                            strings = strings
                                        )

                                        AppTab.SETTINGS -> SettingsScreen(
                                            settings = uiState.settings,
                                            strings = strings,
                                            isResetDialogVisible = uiState.isResetDialogVisible,
                                            onSetDarkMode = viewModel::setDarkMode,
                                            onSetSoundEnabled = viewModel::setSoundEnabled,
                                            onSetAutoAdvance = viewModel::setAutoAdvance,
                                            onToggleLanguage = viewModel::toggleLanguage,
                                            onExportJson = {
                                                exportLauncher.launch("routineflow-backup-${DateUtils.dateKey(0)}.json")
                                            },
                                            onImportJson = {
                                                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                            },
                                            onRequestReset = viewModel::showResetConfirmation,
                                            onDismissReset = viewModel::dismissResetConfirmation,
                                            onConfirmReset = viewModel::confirmResetDefaults
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Full-screen Guided Focus Runner Overlay
                FocusRunnerOverlay(
                    runnerState = runnerState,
                    soundEnabled = uiState.settings.soundEnabled,
                    language = language,
                    strings = strings,
                    onClose = viewModel::closeRunner,
                    onToggleMute = viewModel::toggleSound,
                    onTogglePause = viewModel::togglePauseRunner,
                    onCompleteStep = viewModel::completeOrSkipStep,
                    onSkipStep = viewModel::completeOrSkipStep,
                    onAddMinutes = viewModel::addMinutesToCurrentStep
                )

                // Routine Builder / Editor Overlay
                RoutineEditorOverlay(
                    editorState = editorState,
                    strings = strings,
                    onClose = viewModel::closeEditor,
                    onNameChange = viewModel::updateEditorName,
                    onTimeChange = viewModel::updateEditorTime,
                    onEmojiChange = viewModel::updateEditorEmoji,
                    onColorChange = viewModel::updateEditorColor,
                    onToggleDay = viewModel::toggleEditorDay,
                    onAddStep = viewModel::addEditorStep,
                    onSmartSplit = viewModel::smartSplitLastStep,
                    onCycleStepEmoji = viewModel::cycleStepEmoji,
                    onStepTitleChange = viewModel::updateStepTitle,
                    onStepMinutesChange = viewModel::updateStepMinutes,
                    onMoveStepUp = viewModel::moveStepUp,
                    onMoveStepDown = viewModel::moveStepDown,
                    onDeleteStep = viewModel::deleteEditorStep,
                    onSave = viewModel::saveEditorRoutine,
                    onDeleteRoutine = viewModel::deleteEditingRoutine
                )
            }
        }
    }
}

private data class NavDestination(
    val tab: AppTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
private fun RoutineFlowTopBar(
    todayLabel: String,
    streakCount: Int,
    strings: AppStrings,
    onCreateRoutine: () -> Unit
) {
    val extra = RoutineFlowThemeTokens.extraColors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Brand Badge + Title
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(MaterialTheme.colorScheme.primary, extra.violet)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "RoutineFlow",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1
                )
                Text(
                    text = todayLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Streak Badge + New Routine Button
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = extra.streakContainer,
                border = BorderStroke(1.dp, extra.streakBorder),
                modifier = Modifier
                    .semantics { contentDescription = "${strings.cdStreak}: $streakCount" }
                    .testTag("streak_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(text = "🔥", fontSize = 14.sp)
                    Text(
                        text = streakCount.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = extra.streakText
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extra.border)
            ) {
                IconButton(
                    onClick = onCreateRoutine,
                    modifier = Modifier.testTag("new_routine_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = strings.cdNewRoutine,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun RoutineFlowBottomBar(
    items: List<NavDestination>,
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit
) {
    val extra = RoutineFlowThemeTokens.extraColors
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        items.forEach { item ->
            val selected = item.tab == selectedTab
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(item.tab) },
                modifier = Modifier.testTag(item.testTag),
                icon = {
                    Icon(
                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                        contentDescription = item.label
                    )
                },
                label = {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = extra.accentSoft,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

@Composable
private fun RoutineFlowNavRail(
    items: List<NavDestination>,
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit
) {
    val extra = RoutineFlowThemeTokens.extraColors
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Spacer(modifier = Modifier.width(4.dp))
        items.forEach { item ->
            val selected = item.tab == selectedTab
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(item.tab) },
                modifier = Modifier.testTag(item.testTag),
                icon = {
                    Icon(
                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                        contentDescription = item.label
                    )
                },
                label = {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = extra.accentSoft,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
