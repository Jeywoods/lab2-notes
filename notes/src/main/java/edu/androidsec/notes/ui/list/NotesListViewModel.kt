package edu.androidsec.notes.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import edu.androidsec.notes.data.NotesRepository
import edu.androidsec.notes.domain.DELETE_UNDO_TIMEOUT_MILLIS
import edu.androidsec.notes.domain.Note
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NotesListViewModel(
    private val repository: NotesRepository,
) : ViewModel() {

    /** Список заметок из Room; `null` — список ещё загружается. */
    val notes: StateFlow<List<Note>?> = repository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue = null)

    private val _pendingDelete = MutableStateFlow<Long?>(null)

    /** id заметки, которая ждёт удаления; `null` — снекбар можно закрывать. */
    val pendingDelete: StateFlow<Long?> = _pendingDelete.asStateFlow()

    private var deleteJob: Job? = null

    fun delete(id: Long) {
        // Предыдущую отложенную заметку удаляем сразу: её снекбар уже заменён новым,
        // и «Отменить» теперь относится к другой заметке.
        deleteJob?.cancel()
        val previous = _pendingDelete.value
        if (previous != null && previous != id) {
            viewModelScope.launch { repository.delete(previous) }
        }

        _pendingDelete.value = id
        deleteJob = viewModelScope.launch {
            delay(DELETE_UNDO_TIMEOUT_MILLIS)
            repository.delete(id)
            if (_pendingDelete.value == id) _pendingDelete.value = null
        }
    }

    fun undoDelete() {
        deleteJob?.cancel()
        deleteJob = null
        _pendingDelete.value = null
    }
}
