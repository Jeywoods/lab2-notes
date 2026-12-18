package edu.androidsec.notes.deletion

import android.content.Context
import android.os.SystemClock
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import edu.androidsec.notes.domain.DELETE_UNDO_TIMEOUT_MILLIS
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

data class PendingDelete(
    val noteId: Long,
    val deadlineElapsedRealtime: Long,
)

class DeleteNoteScheduler(
    context: Context,
    private val scope: CoroutineScope,
) {

    private val workManager = WorkManager.getInstance(context.applicationContext)
    private val _pendingDelete = MutableStateFlow<PendingDelete?>(null)
    val pendingDelete: StateFlow<PendingDelete?> = _pendingDelete.asStateFlow()
    private var pendingJob: Job? = null

    fun schedule(noteId: Long, delayMillis: Long = DELETE_UNDO_TIMEOUT_MILLIS) {
        val request = OneTimeWorkRequestBuilder<DeleteNoteWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(DeleteNoteWorker.KEY_NOTE_ID to noteId))
            .build()
        workManager.enqueueUniqueWork(workName(noteId), ExistingWorkPolicy.REPLACE, request)

        pendingJob?.cancel()
        pendingJob = null
        if (delayMillis <= 0) {
            if (_pendingDelete.value?.noteId == noteId) _pendingDelete.value = null
            return
        }

        _pendingDelete.value = PendingDelete(
            noteId = noteId,
            deadlineElapsedRealtime = SystemClock.elapsedRealtime() + delayMillis,
        )
        pendingJob = scope.launch {
            delay(delayMillis.milliseconds)
            if (_pendingDelete.value?.noteId == noteId) _pendingDelete.value = null
        }
    }

    fun cancel(noteId: Long) {
        workManager.cancelUniqueWork(workName(noteId))
        if (_pendingDelete.value?.noteId == noteId) {
            pendingJob?.cancel()
            pendingJob = null
            _pendingDelete.value = null
        }
    }

    private fun workName(noteId: Long) = "delete-note-$noteId"
}
