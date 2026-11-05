package ru.eyebreak202020.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.eyebreak202020.app.model.PausePreset
import ru.eyebreak202020.app.model.russianFullName
import ru.eyebreak202020.app.ui.MainUiState
import java.time.DayOfWeek
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    state: MainUiState,
    modifier: Modifier = Modifier,
    onToggleMaster: (Boolean) -> Unit,
    onApplyPause: (PausePreset) -> Unit,
    onResumeNow: () -> Unit,
    onTestNotification: () -> Unit,
    onOpenCountdown: () -> Unit,
    onNavigateToSchedule: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit
) {
    val isPaused = state.pauseUntilFormatted != null && state.settings.masterEnabled
    val todayDow = LocalDate.now().dayOfWeek

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Каждые 20 минут переводите взгляд на объект не ближе 6 метров на 20 секунд",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Предупреждения о системных разрешениях (отображаются только при необходимости)
        if (!state.hasNotificationPermission) {
            PermissionBanner(
                title = "Требуется разрешение на уведомления",
                body = "Разрешите показ уведомлений, чтобы напоминания 20-20-20 отображались на экране.",
                buttonText = "Разрешить",
                onClick = onRequestNotificationPermission
            )
        }

        if (!state.canScheduleExactAlarms) {
            PermissionBanner(
                title = "Точные будильники отключены",
                body = "Для срабатывания строго каждые 20 минут в спящем режиме разрешите точные будильники.",
                buttonText = "Открыть настройки",
                onClick = onOpenExactAlarmSettings
            )
        }

        // Главный переключатель и статус
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (state.settings.masterEnabled && !isPaused) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            !state.settings.masterEnabled -> "Напоминания выключены"
                            isPaused -> "Напоминания включены (пауза ${state.pauseUntilFormatted})"
                            else -> "Напоминания включены"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Режим: ${state.settings.signalMode.title}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(
                    checked = state.settings.masterEnabled,
                    onCheckedChange = onToggleMaster
                )
            }
        }

        // Карточка следующего сигнала и обратного отсчёта
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "Следующее напоминание",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (state.settings.masterEnabled) state.nextTriggerFormatted else "Выключено",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (state.settings.masterEnabled && state.nextTrigger != null) {
                        "Осталось до сигнала: ${state.remainingFormatted}"
                    } else {
                        "Активных напоминаний нет"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))

                // Временная приостановка или немедленное возобновление
                if (isPaused || !state.settings.masterEnabled) {
                    Button(
                        onClick = onResumeNow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Text(
                            text = "Возобновить напоминания сейчас",
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                } else {
                    Text(
                        text = "Временно приостановить:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PausePreset.entries.forEach { preset ->
                            AssistChip(
                                onClick = { onApplyPause(preset) },
                                label = { Text(preset.label) }
                            )
                        }
                    }
                }
            }
        }

        // Быстрые действия: тест и 20-секундный таймер для глаз
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onTestNotification,
                modifier = Modifier.weight(1f)
            ) {
                Text("Проверить сигнал")
            }
            Button(
                onClick = onOpenCountdown,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Text("Отдых 20 сек", modifier = Modifier.padding(start = 4.dp))
            }
        }

        // Краткое отображение текущего расписания на неделю
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Текущее расписание",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(onClick = onNavigateToSchedule) {
                        Text("Изменить")
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                DayOfWeek.entries.forEach { dow ->
                    val sched = state.settings.schedules.getValue(dow)
                    val isToday = dow == todayDow
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isToday) "${dow.russianFullName()} (сегодня)" else dow.russianFullName(),
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                            color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (sched.enabled) sched.formattedRange else "Выкл",
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                            color = if (sched.enabled) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionBanner(
    title: String,
    body: String,
    buttonText: String,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = onClick) {
                Text(buttonText)
            }
        }
    }
}
