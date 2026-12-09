package edu.androidsec.notes.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import edu.androidsec.notes.data.NotesRepository
import edu.androidsec.notes.domain.Note
import edu.androidsec.notes.domain.SearchSort
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class SearchUiState(
    val query: String = "",
    val sort: SearchSort = SearchSort.UPDATED_DESC,
    /** `null` — результаты ещё загружаются. */
    val notes: List<Note>? = null,
)

class SearchViewModel(repository: NotesRepository) : ViewModel() {

    private val input = MutableStateFlow(SearchUiState())

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<SearchUiState> = input
        .flatMapLatest { current ->
            repository.search(current.query, current.sort).map { current.copy(notes = it) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), input.value)

    fun onQueryChange(value: String) = input.update { it.copy(query = value) }

    fun onSortChange(value: SearchSort) = input.update { it.copy(sort = value) }
}
