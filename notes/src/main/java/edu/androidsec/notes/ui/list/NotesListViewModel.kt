package edu.androidsec.notes.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import edu.androidsec.notes.data.NotesRepository
import edu.androidsec.notes.deletion.DeleteNoteScheduler
import edu.androidsec.notes.deletion.PendingDelete
import edu.androidsec.notes.domain.Note
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

private const val SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L

class NotesListViewModel(
    private val repository: NotesRepository,
    private val deleteNoteScheduler: DeleteNoteScheduler,
) : ViewModel() {

    val notes: StateFlow<List<Note>?> = repository.observeAll()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS),
            initialValue = null,
        )

    val pendingDelete: StateFlow<PendingDelete?> = deleteNoteScheduler.pendingDelete

    fun delete(id: Long) {
        val pending = deleteNoteScheduler.pendingDelete.value
        if (pending?.noteId == id) return
        if (pending != null) {
            deleteNoteScheduler.schedule(pending.noteId, delayMillis = 0)
        }
        deleteNoteScheduler.schedule(id)
    }

    fun undoDelete() {
        val pending = deleteNoteScheduler.pendingDelete.value ?: return
        deleteNoteScheduler.cancel(pending.noteId)
    }
}
