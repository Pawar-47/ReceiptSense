package com.receiptsense.ui.screens.backup

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.receiptsense.data.backup.BackupManager
import com.receiptsense.data.backup.BackupResult
import com.receiptsense.data.export.ExportManager
import com.receiptsense.data.export.ExportResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class BackupViewModel @Inject constructor(
    private val backupManager: BackupManager,
    private val exportManager: ExportManager,
) : ViewModel() {

    data class UiState(
        val working: Boolean = false,
        val message: String? = null,
        val isError: Boolean = false,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    fun export(uri: Uri) {
        _state.value = UiState(working = true)
        viewModelScope.launch {
            when (val result = backupManager.export(uri)) {
                is BackupResult.Success -> _state.value = UiState(
                    message = "Backup written: ${countLabel(result.purchases, "purchase")} and ${countLabel(result.files, "file")}.",
                )
                is BackupResult.Failure -> _state.value = UiState(
                    message = result.message,
                    isError = true,
                )
            }
        }
    }

    fun restore(uri: Uri) {
        _state.value = UiState(working = true)
        viewModelScope.launch {
            when (val result = backupManager.restore(uri)) {
                is BackupResult.Success -> _state.value = UiState(
                    message = "Restored ${countLabel(result.purchases, "purchase")} and ${countLabel(result.files, "file")}. " +
                        "Reminders have been rebuilt.",
                )
                is BackupResult.Failure -> _state.value = UiState(
                    message = result.message,
                    isError = true,
                )
            }
        }
    }

    private fun countLabel(count: Int, singular: String): String =
        if (count == 1) "1 $singular" else "$count ${singular}s"

    fun dismissMessage() {
        _state.value = _state.value.copy(message = null)
    }

    fun exportCsv(uri: Uri) {
        _state.value = UiState(working = true)
        viewModelScope.launch {
            when (val result = exportManager.exportCsv(uri)) {
                is ExportResult.Success -> _state.value = UiState(message = result.message)
                is ExportResult.Failure -> _state.value = UiState(message = result.message, isError = true)
            }
        }
    }
}
