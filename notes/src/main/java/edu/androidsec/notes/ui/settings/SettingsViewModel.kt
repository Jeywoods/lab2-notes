package edu.androidsec.notes.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import edu.androidsec.notes.R
import edu.androidsec.notes.data.settings.SecretTemplateStore
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val template: String = "",
    val isLoading: Boolean = true,
)

class SettingsViewModel(
    private val store: SecretTemplateStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val _events = Channel<Int>(Channel.BUFFERED)
    val events: Flow<Int> = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            val template = store.template.first()
            _uiState.update { it.copy(template = template, isLoading = false) }
        }
    }

    fun onTemplateChange(value: String) = _uiState.update { it.copy(template = value) }

    fun save() {
        viewModelScope.launch {
            store.save(_uiState.value.template)
            _events.send(R.string.settings_saved)
        }
    }
}
