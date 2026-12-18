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

private const val SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L

data class SearchUiState(
    val sort: SearchSort = SearchSort.UPDATED_DESC,
    val notes: List<Note>? = null,
)

class SearchViewModel(repository: NotesRepository) : ViewModel() {

    private val query = MutableStateFlow("")
    private val sort = MutableStateFlow(SearchSort.UPDATED_DESC)

    /**
     * Собирает состояние экрана поиска из запроса и сортировки по шагам:
     * 1. `combine(query, sort) { q, s -> q to s }` подписывается на оба `MutableStateFlow` и при любом
     *    их изменении вызывает лямбду с последними значениями, упаковывая их в `Pair(q, s)`.
     * 2. `flatMapLatest { (q, s) -> ... }` деструктурирует пару и на каждую новую пару запускает
     *    новый поток поиска, отменяя подписку на предыдущий — старый запрос не перезапишет свежий результат.
     * 3. `repository.search(q, s)` отдаёт `Flow<List<Note>>` из Room: при изменении таблицы запрос
     *    выполняется заново и эмитит актуальный список заметок.
     * 4. `.map { SearchUiState(sort = s, notes = it) }` превращает список заметок в состояние экрана
     *    вместе с выбранной сортировкой.
     * 5. `.stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS), SearchUiState())` превращает
     *    холодный поток в горячий `StateFlow`: запускается при появлении подписчика, продолжает работу
     *    5 секунд после отписки и прекращает сбор при очистке `viewModelScope`; до первых данных отдаёт
     *    начальное `SearchUiState()`.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<SearchUiState> = combine(query, sort) { q, s -> q to s }
        .flatMapLatest { (q, s) ->
            repository.search(q, s).map { SearchUiState(sort = s, notes = it) }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS),
            SearchUiState(),
        )

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun onSortChange(value: SearchSort) {
        sort.value = value
    }
}
