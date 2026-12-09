package edu.androidsec.notes.ui.components

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import edu.androidsec.notes.R
import edu.androidsec.notes.domain.DELETE_UNDO_TIMEOUT_MILLIS
import kotlin.math.ceil

/**
 * Снекбар отложенного удаления: кольцо показывает, сколько осталось до удаления,
 * цифра внутри — те же секунды. Видимость привязана к id ожидающей заметки,
 * поэтому удаление второй заметки перезапускает кольцо.
 */
@Composable
fun DeleteSnackbar(pendingId: Long?, onUndo: () -> Unit) {
    var progress by remember(pendingId) { mutableStateOf(1f) }

    // Считаем по реальным часам, а не через Animatable: при отключённых системных
    // анимациях Animatable завершается мгновенно и кольцо сразу показывает 0.
    LaunchedEffect(pendingId) {
        if (pendingId == null) return@LaunchedEffect
        val start = SystemClock.elapsedRealtime()
        while (true) {
            val left = 1f - (SystemClock.elapsedRealtime() - start) / DELETE_UNDO_TIMEOUT_MILLIS.toFloat()
            progress = left.coerceAtLeast(0f)
            if (progress == 0f) break
            withFrameNanos { }
        }
    }

    AnimatedVisibility(
        visible = pendingId != null,
        enter = fadeIn() + slideInVertically { it },
        exit = fadeOut() + slideOutVertically { it },
    ) {
        Surface(
            modifier = Modifier.padding(12.dp),
            shape = SnackbarDefaults.shape,
            color = SnackbarDefaults.color,
            contentColor = SnackbarDefaults.contentColor,
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CountdownRing(progress = progress)
                Text(
                    text = stringResource(R.string.note_deleted),
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton(onClick = onUndo) {
                    Text(stringResource(R.string.undo))
                }
            }
        }
    }
}

@Composable
private fun CountdownRing(progress: Float) {
    val secondsLeft = ceil(progress * DELETE_UNDO_TIMEOUT_MILLIS / 1000f).toInt()

    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(40.dp)) {
        CircularProgressIndicator(
            progress = { progress },
            strokeWidth = 3.dp,
            modifier = Modifier.fillMaxSize(),
        )
        Text(text = secondsLeft.toString(), style = MaterialTheme.typography.labelMedium)
    }
}
