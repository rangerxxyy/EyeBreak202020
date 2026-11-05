@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package ru.eyebreak202020.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ru.eyebreak202020.app.model.AppSettings
import ru.eyebreak202020.app.model.DaySchedule
import ru.eyebreak202020.app.model.russianFullName
import java.time.DayOfWeek

private data class TimePickerTarget(
    val dayOfWeek: DayOfWeek,
    val isStartTime: Boolean,
    val initialMinutes: Int
)

@Composable
fun ScheduleScreen(
    settings: AppSettings,
    modifier: Modifier = Modifier,
    onUpdateDay: (DayOfWeek, Boolean, Int, Int) -> Unit
) {
    var pickerTarget by remember { mutableStateOf<TimePickerTarget?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Column(modifier = modifier.fillMaxSize()) {
        SnackbarHost(hostState = snackbarHostState)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    text = "Настройте независимый интервал работы напоминаний для каждого дня недели. Первое напоминание поступает через 20 минут после времени начала.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            items(DayOfWeek.entries, key = { it.value }) { dow ->
                val daySchedule = settings.schedules.getValue(dow)
                DayScheduleCard(
                    schedule = daySchedule,
                    onToggleEnabled = { enabled ->
                        onUpdateDay(dow, enabled, daySchedule.startMinutes, daySchedule.endMinutes)
                    },
                    onPickStart = {
                        pickerTarget = TimePickerTarget(dow, isStartTime = true, daySchedule.startMinutes)
                    },
                    onPickEnd = {
                        pickerTarget = TimePickerTarget(dow, isStartTime = false, daySchedule.endMinutes)
                    }
                )
            }
        }
    }

    pickerTarget?.let { target ->
        val currentSchedule = settings.schedules.getValue(target.dayOfWeek)
        val timePickerState = rememberTimePickerState(
            initialHour = target.initialMinutes / 60,
            initialMinute = target.initialMinutes % 60,
            is24Hour = true
        )

        AlertDialog(
            onDismissRequest = { pickerTarget = null },
            title = {
                Text(
                    text = if (target.isStartTime) {
                        "${target.dayOfWeek.russianFullName()}: начало"
                    } else {
                        "${target.dayOfWeek.russianFullName()}: окончание"
                    }
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedMinutes = timePickerState.hour * 60 + timePickerState.minute
                        val newStart = if (target.isStartTime) selectedMinutes else currentSchedule.startMinutes
                        val newEnd = if (target.isStartTime) currentSchedule.endMinutes else selectedMinutes

                        if (newEnd < newStart + 20) {
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    "Время окончания должно быть минимум на 20 минут позже времени начала"
                                )
                            }
                        } else {
                            onUpdateDay(
                                target.dayOfWeek,
                                currentSchedule.enabled,
                                newStart,
                                newEnd
                            )
                            pickerTarget = null
                        }
                    }
                ) {
                    Text("Сохранить")
                }
            },
            dismissButton = {
                TextButton(onClick = { pickerTarget = null }) {
                    Text("Отмена")
                }
            }
        )
    }
}

@Composable
private fun DayScheduleCard(
    schedule: DaySchedule,
    onToggleEnabled: (Boolean) -> Unit,
    onPickStart: () -> Unit,
    onPickEnd: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = schedule.dayOfWeek.russianFullName(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Switch(
                    checked = schedule.enabled,
                    onCheckedChange = onToggleEnabled
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onPickStart,
                    enabled = schedule.enabled,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Начало: ${schedule.formattedStart}")
                }
                OutlinedButton(
                    onClick = onPickEnd,
                    enabled = schedule.enabled,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Конец: ${schedule.formattedEnd}")
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (schedule.enabled) {
                    "Первый сигнал в ${schedule.firstReminderFormatted}, далее каждые 20 мин до ${schedule.formattedEnd}"
                } else {
                    "Напоминания в этот день отключены"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
