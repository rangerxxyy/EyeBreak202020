package ru.eyebreak202020.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun CountdownDialog(
    durationSeconds: Int = 20,
    onCompleted: () -> Unit,
    onDismiss: () -> Unit
) {
    val safeDuration = durationSeconds.coerceIn(10, 300)
    var secondsLeft by rememberSaveable(safeDuration) { mutableIntStateOf(safeDuration) }
    var completionNotified by rememberSaveable(safeDuration) { mutableStateOf(false) }

    LaunchedEffect(secondsLeft) {
        if (secondsLeft > 0) {
            delay(1_000L)
            secondsLeft -= 1
        } else if (!completionNotified) {
            completionNotified = true
            onCompleted()
        }
    }

    val targetProgress = secondsLeft.toFloat() / safeDuration.toFloat()
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "countdownProgress"
    )

    val breathing = rememberInfiniteTransition(label = "breathing")
    val haloScale by breathing.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "haloScale"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (secondsLeft > 0) "Перерыв для глаз — $safeDuration с" else "Перерыв завершён!",
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (secondsLeft > 0) {
                        "Переведите взгляд на удалённый объект (не ближе 6 метров) и медленно моргните несколько раз."
                    } else {
                        "Аккомодация расслаблена — можно продолжать работу."
                    },
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(24.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(164.dp)
                ) {
                    if (secondsLeft > 0) {
                        Box(
                            modifier = Modifier
                                .size(144.dp)
                                .scale(haloScale)
                                .background(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    shape = CircleShape
                                )
                        )
                    }
                    CircularProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier.size(136.dp),
                        strokeWidth = 10.dp,
                        strokeCap = StrokeCap.Round,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    AnimatedContent(
                        targetState = secondsLeft,
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(initialScale = 0.85f)) togetherWith
                                (fadeOut(tween(150)) + scaleOut(targetScale = 1.1f))
                        },
                        label = "secondsText"
                    ) { value ->
                        Text(
                            text = if (value > 0) "$value с" else "✓",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (secondsLeft == 0) {
                Button(onClick = onDismiss) {
                    Text("Готово")
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Закрыть")
                }
            }
        }
    )
}
