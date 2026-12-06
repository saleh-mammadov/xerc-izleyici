package app.xercizleyici.ui.capture

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.RawNotification
import app.xercizleyici.data.RawNotificationDao
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class CaptureViewModel(dao: RawNotificationDao) : ViewModel() {

    val items: StateFlow<List<RawNotification>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val lastPostTime: StateFlow<Long?> = dao.observeLastPostTime()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    class Factory(context: Context) : ViewModelProvider.Factory {
        private val appContext = context.applicationContext

        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(CaptureViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return CaptureViewModel(AppDatabase.get(appContext).rawNotificationDao()) as T
        }
    }
}
