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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class SearchUiState(
    val sort: SearchSort = SearchSort.UPDATED_DESC,
    /** `null` — результаты ещё загружаются. */
    val notes: List<Note>? = null,
)

class SearchViewModel(repository: NotesRepository) : ViewModel() {

    private val query = MutableStateFlow("")
    private val sort = MutableStateFlow(SearchSort.UPDATED_DESC)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<SearchUiState> = combine(query, sort) { q, s -> q to s }
        .flatMapLatest { (q, s) ->
            repository.search(q, s).map { SearchUiState(sort = s, notes = it) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun onSortChange(value: SearchSort) {
        sort.value = value
    }
}
