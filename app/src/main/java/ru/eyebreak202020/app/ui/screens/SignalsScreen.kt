package ru.eyebreak202020.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.eyebreak202020.app.model.SignalMode
import ru.eyebreak202020.app.model.SoundOption
import ru.eyebreak202020.app.model.VibrationOption
import ru.eyebreak202020.app.ui.MainUiState

@Composable
fun SignalsScreen(
    state: MainUiState,
    modifier: Modifier = Modifier,
    onSelectMode: (SignalMode) -> Unit,
    onSelectSound: (SoundOption) -> Unit,
    onPreviewSound: (SoundOption) -> Unit,
    onSelectVibration: (VibrationOption) -> Unit,
    onTestCurrentSettings: () -> Unit
) {
    val settings = state.settings
    val soundActive = settings.signalMode == SignalMode.SOUND_AND_VIBRATION

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Выбор режима оповещения
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Режим оповещения",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                SignalMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectMode(mode) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = settings.signalMode == mode,
                            onClick = { onSelectMode(mode) }
                        )
                        Column(modifier = Modifier.padding(start = 8.dp)) {
                            Text(
                                text = mode.title,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = mode.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 2. Выбор звукового сигнала и кнопка прослушивания каждого варианта
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (soundActive) 1f else 0.65f)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Звуковой сигнал",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (!soundActive) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Сейчас активен режим «Только вибрация» — при напоминании звук воспроизводиться не будет.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))

                SoundOption.entries.forEach { sound ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectSound(sound) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = settings.soundOption == sound,
                            onClick = { onSelectSound(sound) }
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 8.dp)
                        ) {
                            Text(
                                text = sound.title,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = sound.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onPreviewSound(sound) }) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Прослушать ${sound.title}"
                            )
                        }
                    }
                }
            }
        }

        // 3. Выбор продолжительности и характера вибрации
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Продолжительность и характер вибрации",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = when {
                        !state.hasVibrator -> "На данном устройстве вибромотор отсутствует"
                        state.hasAmplitudeControl -> "Устройство поддерживает плавное управление амплитудой вибрации"
                        else -> "Устройство поддерживает стандартные интервалы вибрации"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))

                VibrationOption.entries.forEach { vib ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = state.hasVibrator) { onSelectVibration(vib) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = settings.vibrationOption == vib,
                            enabled = state.hasVibrator,
                            onClick = { onSelectVibration(vib) }
                        )
                        Column(modifier = Modifier.padding(start = 8.dp)) {
                            Text(
                                text = vib.title,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = vib.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 4. Кнопка тестирования текущих настроек звука и вибрации
        Button(
            onClick = onTestCurrentSettings,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Протестировать текущие настройки сигнала")
        }
    }
}
