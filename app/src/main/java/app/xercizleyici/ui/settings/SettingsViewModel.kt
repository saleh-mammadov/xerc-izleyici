package app.xercizleyici.ui.settings

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.xercizleyici.R
import app.xercizleyici.graph
import app.xercizleyici.settings.AppSettings
import app.xercizleyici.work.BackupWorker
import app.xercizleyici.work.Scheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val budgetMinor: Long? = null,
    val lastRawPostTime: Long? = null,
    val loaded: Boolean = false,
)

class SettingsViewModel(private val context: Context) : ViewModel() {
    private val graph = context.graph
    private val settingsStore = graph.settings

    private val budgetMinor = MutableStateFlow<Long?>(null)
    private val _messages = Channel<Int>(Channel.BUFFERED)

    /** One-shot string resource ids to show as a toast. */
    val messages: Flow<Int> = _messages.receiveAsFlow()

    val state: StateFlow<SettingsUiState> = combine(
        settingsStore.settings,
        budgetMinor,
        graph.db.rawNotificationDao().observeLastPostTime(),
    ) { s, b, last -> SettingsUiState(s, b, last, loaded = true) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    init {
        refreshBudget()
    }

    private fun refreshBudget() {
        viewModelScope.launch(Dispatchers.IO) {
            budgetMinor.value = graph.budget.currentPeriod()?.budgetMinor
        }
    }

    fun setBudget(minor: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            graph.budget.setCurrentBudget(minor)
            budgetMinor.value = graph.budget.currentPeriod()?.budgetMinor
        }
    }

    fun setStartDay(day: Int) {
        viewModelScope.launch(Dispatchers.IO) { graph.budget.setStartDay(day) }
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch(Dispatchers.IO) {
            val before = settingsStore.current()
            settingsStore.update(transform)
            val after = settingsStore.current()
            if (before.eveningReminderEnabled != after.eveningReminderEnabled ||
                before.eveningReminderMinutes != after.eveningReminderMinutes
            ) {
                Scheduler.rescheduleEvening(context, after.eveningReminderEnabled, after.eveningReminderMinutes)
            }
        }
    }

    fun onBackupFolderChosen(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsStore.update { it.copy(backupFolderUri = uri.toString(), lastBackupFailed = false) }
            BackupWorker.schedule(context)
            _messages.trySend(R.string.set_folder_saved)
        }
    }

    fun export(uri: Uri) = fileAction(R.string.set_export_failed) {
        val out = context.contentResolver.openOutputStream(uri, "wt") ?: error("No output stream")
        out.use { graph.backup.export(it) }
        R.string.set_export_done
    }

    fun import(uri: Uri) = fileAction(R.string.set_import_failed) {
        val input = context.contentResolver.openInputStream(uri) ?: error("No input stream")
        try {
            input.use { graph.backup.import(it) }
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Unknown backup file", e)
            return@fileAction R.string.set_import_bad
        }
        refreshBudget()
        R.string.set_import_done
    }

    /** Runs [block] off the main thread and toasts the string id it returns, or [failed] on an exception. */
    private fun fileAction(@StringRes failed: Int, block: suspend () -> Int) {
        viewModelScope.launch {
            val message = withContext(Dispatchers.IO) {
                try {
                    block()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Backup file action failed", e)
                    failed
                }
            }
            _messages.trySend(message)
        }
    }

    companion object {
        private const val TAG = "SettingsViewModel"
        val Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: androidx.lifecycle.viewmodel.CreationExtras): T {
                val app = extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
                return SettingsViewModel(app.applicationContext) as T
            }
        }
    }
}
