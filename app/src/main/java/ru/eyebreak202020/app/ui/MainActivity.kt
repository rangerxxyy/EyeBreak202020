@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package ru.eyebreak202020.app.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.eyebreak202020.app.alarm.SignalPlayer
import ru.eyebreak202020.app.ui.screens.CountdownDialog
import ru.eyebreak202020.app.ui.screens.HomeScreen
import ru.eyebreak202020.app.ui.screens.ScheduleScreen
import ru.eyebreak202020.app.ui.screens.SignalsScreen
import ru.eyebreak202020.app.ui.theme.EyeBreakTheme

private enum class AppTab(val title: String, val icon: ImageVector) {
    HOME("Главная", Icons.Default.Home),
    SCHEDULE("Расписание", Icons.Default.DateRange),
    SIGNALS("Сигналы", Icons.Default.Notifications)
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleIncomingIntent(intent)
        addOnNewIntentListener { newIntent ->
            handleIncomingIntent(newIntent)
        }

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
            val haptics = LocalHapticFeedback.current

            EyeBreakTheme(
                themeMode = state.settings.themeMode,
                dynamicColor = state.settings.dynamicColor
            ) {
                val notifPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) {
                    viewModel.refreshPermissionsAndSchedule()
                }

                // Автозапрос разрешения на уведомления при первом запуске на Android 13+
                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !SignalPlayer.hasNotificationPermission(this@MainActivity)
                    ) {
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                // Обновляем статус разрешений при возвращении из системных настроек
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    viewModel.refreshPermissionsAndSchedule()
                }

                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = {
                                AnimatedContent(
                                    targetState = AppTab.entries[selectedTabIndex],
                                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                                    label = "topBarTitle"
                                ) { tab ->
                                    Text(
                                        when (tab) {
                                            AppTab.HOME -> "${state.settings.intervalMinutes}-${state.settings.breakDurationSeconds}"
                                            AppTab.SCHEDULE -> "Расписание по дням"
                                            AppTab.SIGNALS -> "Сигналы и поведение"
                                        }
                                    )
                                }
                            }
                        )
                    },
                    bottomBar = {
                        NavigationBar {
                            AppTab.entries.forEachIndexed { index, tab ->
                                NavigationBarItem(
                                    selected = selectedTabIndex == index,
                                    onClick = {
                                        if (selectedTabIndex != index) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedTabIndex = index
                                        }
                                    },
                                    icon = { Icon(tab.icon, contentDescription = tab.title) },
                                    label = { Text(tab.title) }
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    AnimatedContent(
                        targetState = selectedTabIndex,
                        transitionSpec = {
                            val dir = if (targetState > initialState) 1 else -1
                            (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { dir * it / 8 }) togetherWith
                                (fadeOut(tween(160)) + slideOutHorizontally(tween(160)) { -dir * it / 8 })
                        },
                        label = "tabTransition"
                    ) { tabIndex ->
                        when (AppTab.entries[tabIndex]) {
                            AppTab.HOME -> HomeScreen(
                                state = state,
                                modifier = Modifier.padding(innerPadding),
                                onToggleMaster = viewModel::setMasterEnabled,
                                onApplyPause = viewModel::applyPause,
                                onResumeNow = viewModel::resumeImmediately,
                                onTestNotification = viewModel::testFullReminderNotificationAndSignal,
                                onOpenCountdown = viewModel::openCountdown,
                                onNavigateToSchedule = { selectedTabIndex = AppTab.SCHEDULE.ordinal },
                                onSelectInterval = viewModel::setIntervalMinutes,
                                onSelectBreakDuration = viewModel::setBreakDurationSeconds,
                                onSelectThemeMode = viewModel::setThemeMode,
                                onToggleDynamicColor = viewModel::setDynamicColor,
                                onRequestNotificationPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        openAppNotificationSettings()
                                    }
                                },
                                onOpenExactAlarmSettings = ::openExactAlarmSettings
                            )

                            AppTab.SCHEDULE -> ScheduleScreen(
                                settings = state.settings,
                                modifier = Modifier.padding(innerPadding),
                                onUpdateDay = viewModel::updateDaySchedule
                            )

                            AppTab.SIGNALS -> SignalsScreen(
                                state = state,
                                modifier = Modifier.padding(innerPadding),
                                onSelectMode = viewModel::setSignalMode,
                                onSelectSound = viewModel::setSoundOption,
                                onPreviewSound = viewModel::previewSound,
                                onChangeVolume = viewModel::setSoundVolume,
                                onToggleSkipWhenScreenOff = viewModel::setSkipWhenScreenOff,
                                onSelectVibration = viewModel::setVibrationOption,
                                onTestCurrentSettings = viewModel::testCurrentSignalOnly
                            )
                        }
                    }

                    if (state.showCountdownSheet) {
                        CountdownDialog(
                            durationSeconds = state.settings.breakDurationSeconds,
                            onCompleted = viewModel::onCountdownCompleted,
                            onDismiss = viewModel::closeCountdown
                        )
                    }
                }
            }
        }
    }

    private fun handleIncomingIntent(incoming: Intent?) {
        if (incoming?.getBooleanExtra(SignalPlayer.EXTRA_OPEN_COUNTDOWN, false) == true) {
            incoming.removeExtra(SignalPlayer.EXTRA_OPEN_COUNTDOWN)
            viewModel.openCountdown()
        }
    }

    private fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:$packageName")
            }
            runCatching { startActivity(intent) }
        }
    }

    private fun openAppNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        }
        runCatching { startActivity(intent) }
    }
}
