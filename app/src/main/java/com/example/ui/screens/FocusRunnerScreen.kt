package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppLanguage
import com.example.data.model.RoutineCatalog
import com.example.ui.RunnerUiState
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.RoutineFlowThemeTokens
import com.example.util.DateUtils

@Composable
fun FocusRunnerOverlay(
    runnerState: RunnerUiState,
    soundEnabled: Boolean,
    language: AppLanguage,
    strings: AppStrings,
    onClose: () -> Unit,
    onToggleMute: () -> Unit,
    onTogglePause: () -> Unit,
    onCompleteStep: () -> Unit,
    onSkipStep: () -> Unit,
    onAddMinutes: (Int) -> Unit
) {
    if (runnerState is RunnerUiState.Closed) return

    BackHandler(onBack = onClose)

    // Keep screen awake while the Guided Focus Runner is active
    val context = LocalContext.current
    val keepAwake = runnerState is RunnerUiState.Running && !runnerState.isPaused
    DisposableEffect(keepAwake) {
        val window = context.findActivity()?.window
        if (keepAwake) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .testTag("focus_runner_overlay"),
        contentAlignment = Alignment.TopCenter
    ) {
        when (runnerState) {
            is RunnerUiState.Running -> {
                RunningContent(
                    state = runnerState,
                    soundEnabled = soundEnabled,
                    language = language,
                    strings = strings,
                    onClose = onClose,
                    onToggleMute = onToggleMute,
                    onTogglePause = onTogglePause,
                    onCompleteStep = onCompleteStep,
                    onSkipStep = onSkipStep,
                    onAddMinutes = onAddMinutes
                )
            }
            is RunnerUiState.Completed -> {
                CompletedSummaryContent(
                    state = runnerState,
                    strings = strings,
                    onFinish = onClose
                )
            }
            RunnerUiState.Closed -> Unit
        }
    }
}

@Composable
private fun RunningContent(
    state: RunnerUiState.Running,
    soundEnabled: Boolean,
    language: AppLanguage,
    strings: AppStrings,
    onClose: () -> Unit,
    onToggleMute: () -> Unit,
    onTogglePause: () -> Unit,
    onCompleteStep: () -> Unit,
    onSkipStep: () -> Unit,
    onAddMinutes: (Int) -> Unit
) {
    val extra = RoutineFlowThemeTokens.extraColors
    val routineAccent = RoutineCatalog.parseColor(state.routine.colorHex, MaterialTheme.colorScheme.primary)
    val ringColor = if (state.isOvertime) extra.warning else routineAccent
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    val animatedRingProgress by animateFloatAsState(
        targetValue = state.ringProgress,
        animationSpec = tween(durationMillis = 400),
        label = "ring_progress"
    )
    val animatedOverallProgress by animateFloatAsState(
        targetValue = state.overallProgress,
        animationSpec = tween(durationMillis = 350),
        label = "overall_progress"
    )

    val etaFormatted = DateUtils.formatEta(state.remainingTotalSeconds, language)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 520.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Runner Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extra.border)
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("runner_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = strings.cdClose,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "${state.routine.emoji} ${state.routine.name}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = strings.etaFormatter(etaFormatted),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("runner_eta_text")
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extra.border)
            ) {
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("runner_mute_button")
                ) {
                    Icon(
                        imageVector = if (soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                        contentDescription = strings.cdToggleSound,
                        tint = if (soundEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Overall Routine Progress Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedOverallProgress.coerceIn(0f, 1f))
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(MaterialTheme.colorScheme.primary, extra.success)
                        )
                    )
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Step Counter & Total Left Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = strings.stepOfFormatter(state.stepIndex + 1, state.totalSteps),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = strings.leftMinFormatter(state.remainingMinutesRounded),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.weight(0.6f, fill = true))
        Spacer(modifier = Modifier.height(16.dp))

        // Circular Countdown Progress Ring
        Box(
            modifier = Modifier.size(256.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 14.dp.toPx()
                val diameter = size.minDimension - strokeWidth
                val topLeft = Offset(
                    x = (size.width - diameter) / 2f,
                    y = (size.height - diameter) / 2f
                )
                val arcSize = Size(diameter, diameter)

                // Track ring
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // Active progress arc
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedRingProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = state.currentStep.emoji,
                    fontSize = 46.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                // Force LTR for MM:SS timer digits so negative overtime signs stay on the left
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = DateUtils.formatCountdown(state.secondsLeft),
                        style = MaterialTheme.typography.displayLarge,
                        color = if (state.isOvertime) extra.warning else MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.testTag("runner_timer_digits")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (state.isOvertime) {
            Text(
                text = strings.overtime,
                style = MaterialTheme.typography.labelMedium,
                color = extra.warning,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        } else {
            Spacer(modifier = Modifier.height(18.dp))
        }

        // Current Step Title
        Text(
            text = state.currentStep.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .testTag("runner_step_title")
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Quick Action Row: +1m, +5m, Skip
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(
                onClick = { onAddMinutes(1) },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("runner_add_1m_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                contentPadding = PaddingValues(horizontal = 14.dp)
            ) {
                Text(text = strings.add1Min, style = MaterialTheme.typography.labelLarge)
            }

            FilledTonalButton(
                onClick = { onAddMinutes(5) },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("runner_add_5m_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                contentPadding = PaddingValues(horizontal = 14.dp)
            ) {
                Text(text = strings.add5Min, style = MaterialTheme.typography.labelLarge)
            }

            FilledTonalButton(
                onClick = onSkipStep,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("runner_skip_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                contentPadding = PaddingValues(horizontal = 14.dp)
            ) {
                Text(text = strings.skipStep, style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f, fill = true))
        Spacer(modifier = Modifier.height(16.dp))

        // Up Next Preview Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(15.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extra.border)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.upNext,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(8.dp))
                val next = state.nextStep
                Text(
                    text = if (next != null) {
                        "${next.emoji} ${next.title} (${next.minutes} ${strings.min})"
                    } else {
                        strings.lastStep
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Primary Controls: Pause/Resume & Done/Next
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilledTonalButton(
                onClick = onTogglePause,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .testTag("runner_pause_resume_button"),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Icon(
                    imageVector = if (state.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (state.isPaused) strings.resume else strings.pause,
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Button(
                onClick = onCompleteStep,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .testTag("runner_complete_step_button"),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = extra.success,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = if (state.nextStep != null) Icons.Rounded.Check else Icons.Rounded.Flag,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (state.nextStep != null) strings.doneNext else strings.doneFinish,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun CompletedSummaryContent(
    state: RunnerUiState.Completed,
    strings: AppStrings,
    onFinish: () -> Unit
) {
    val extra = RoutineFlowThemeTokens.extraColors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 500.dp)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("runner_completed_card"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extra.border),
            tonalElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(text = "🎉", fontSize = 58.sp)

                Text(
                    text = strings.completeTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "${state.routineEmoji} ${state.routineName}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SummaryStatTile(
                        value = "${state.plannedMinutes} ${strings.min}",
                        label = strings.lblPlanned,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryStatTile(
                        value = "${state.actualMinutes} ${strings.min}",
                        label = strings.lblActual,
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = onFinish,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("runner_finish_home_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(text = strings.backHome, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun SummaryStatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
