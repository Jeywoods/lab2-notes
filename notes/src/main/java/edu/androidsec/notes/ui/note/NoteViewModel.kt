package edu.androidsec.notes.ui.note

import android.net.Uri
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import edu.androidsec.notes.R
import edu.androidsec.notes.data.NotesRepository
import edu.androidsec.notes.data.settings.SecretTemplateStore
import edu.androidsec.notes.deletion.DeleteNoteScheduler
import edu.androidsec.notes.domain.DELETE_UNDO_TIMEOUT_MILLIS
import edu.androidsec.notes.domain.InvalidNoteException
import edu.androidsec.notes.domain.Note
import edu.androidsec.notes.domain.NoteRules
import edu.androidsec.notes.photo.PhotoStore
import edu.androidsec.notes.reminder.ReminderScheduler
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/** Всё, что экран заметки рисует. `noteId == 0` — новая, ещё не сохранённая заметка. */
data class NoteUiState(
    val noteId: Long,
    val isLoading: Boolean = true,
    val title: String = "",
    val body: String = "",
    val tags: String = "",
    val photoPath: String? = null,
    val isSecret: Boolean = false,
    val notFound: Boolean = false,
) {
    val isNew: Boolean get() = noteId == 0L

    fun toNote(title: String, body: String, tags: String): Note = Note(
        id = noteId,
        title = title,
        body = body,
        photoPath = photoPath,
        tags = NoteRules.parseTags(tags),
        isSecret = isSecret,
    )
}

/** Одноразовые события для экрана: показать сообщение или закрыть экран. */
sealed interface NoteEvent {
    data class Message(@param:StringRes val resId: Int) : NoteEvent
    data object Close : NoteEvent
}

class NoteViewModel(
    noteId: Long,
    private val repository: NotesRepository,
    private val photoStore: PhotoStore,
    private val reminderScheduler: ReminderScheduler,
    private val deleteNoteScheduler: DeleteNoteScheduler,
    templateStore: SecretTemplateStore,
) : ViewModel() {

    /** Шаблон новой секретной заметки; пустая строка — шаблона нет. */
    val secretTemplate: StateFlow<String> = templateStore.template
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    private val _uiState = MutableStateFlow(NoteUiState(noteId = noteId))
    val uiState: StateFlow<NoteUiState> = _uiState.asStateFlow()

    private val _events = Channel<NoteEvent>(Channel.BUFFERED)
    val events: Flow<NoteEvent> = _events.receiveAsFlow()

    private var deleteJob: Job? = null

    init {
        load(noteId)
    }

    private fun load(noteId: Long) {
        if (noteId == 0L) {
            _uiState.update { it.copy(isLoading = false) }
            return
        }
        viewModelScope.launch {
            val note = repository.get(noteId)
            if (note == null) {
                _uiState.update { it.copy(isLoading = false, notFound = true) }
                return@launch
            }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    title = note.title,
                    body = note.body,
                    tags = note.tags.joinToString(" "),
                    photoPath = note.photoPath,
                    isSecret = note.isSecret,
                )
            }
        }
    }

    fun save(title: String, body: String, tags: String) {
        viewModelScope.launch {
            val id = try {
                repository.save(_uiState.value.toNote(title, body, tags))
            } catch (e: InvalidNoteException) {
                Log.w(TAG, "Rejected note: ${e.violations}")
                _events.send(NoteEvent.Message(R.string.note_invalid))
                return@launch
            }
            _uiState.update { it.copy(noteId = id) }
            _events.send(NoteEvent.Message(R.string.note_saved))
        }
    }

    fun delete() {
        val state = _uiState.value
        if (state.isNew) {
            _events.trySend(NoteEvent.Close)
            return
        }

        if (deleteNoteScheduler.pendingDelete.value != null) return

        deleteNoteScheduler.schedule(state.noteId)
        deleteJob = viewModelScope.launch {
            delay(DELETE_UNDO_TIMEOUT_MILLIS.milliseconds)
            _events.send(NoteEvent.Message(R.string.note_deleted))
            _events.send(NoteEvent.Close)
        }
    }

    fun undoDelete() {
        val pending = deleteNoteScheduler.pendingDelete.value ?: return
        if (pending.noteId != _uiState.value.noteId) return
        deleteNoteScheduler.cancel(pending.noteId)
        deleteJob?.cancel()
        deleteJob = null
    }

    fun onPhotoPicked(uri: Uri) {
        viewModelScope.launch {
            runCatching { photoStore.copyToPrivateStorage(uri) }
                .onSuccess { path -> _uiState.update { it.copy(photoPath = path) } }
                .onFailure {
                    Log.w(TAG, "Cannot store photo", it)
                    _events.send(NoteEvent.Message(R.string.note_photo_failed))
                }
        }
    }

    fun removePhoto() = _uiState.update { it.copy(photoPath = null) }

    fun onSecretChange(value: Boolean) = _uiState.update { it.copy(isSecret = value) }

    fun scheduleReminder(title: String) {
        val state = _uiState.value
        if (state.isNew) return
        reminderScheduler.schedule(state.noteId, if (state.isSecret) "" else title)
        _events.trySend(NoteEvent.Message(R.string.reminder_scheduled))
    }

    private companion object {
        const val TAG = "NoteViewModel"
    }
}
