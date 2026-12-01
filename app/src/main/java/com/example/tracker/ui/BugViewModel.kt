package com.example.tracker.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.tracker.data.local.BugEntity
import com.example.tracker.data.repository.BugRepository
import com.example.tracker.data.repository.SyncResult
import com.example.tracker.data.sync.SyncWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class SyncUiStatus {
    object Idle : SyncUiStatus()
    object Syncing : SyncUiStatus()
    data class Success(val message: String) : SyncUiStatus()
    data class Error(val message: String) : SyncUiStatus()
}

class BugViewModel(
    application: Application,
    private val repository: BugRepository,
    private val savedStateHandle: SavedStateHandle
) : AndroidViewModel(application) {

    val bugs: StateFlow<List<BugEntity>> = repository.allBugs
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _syncStatus = MutableStateFlow<SyncUiStatus>(SyncUiStatus.Idle)
    val syncStatus: StateFlow<SyncUiStatus> = _syncStatus.asStateFlow()

    // SavedStateHandle form fields for rotation & lifecycle preservation
    val formTitle = savedStateHandle.getStateFlow("form_title", "")
    val formDescription = savedStateHandle.getStateFlow("form_description", "")
    val formPriority = savedStateHandle.getStateFlow("form_priority", "MEDIUM")
    val formStatus = savedStateHandle.getStateFlow("form_status", "OPEN")

    fun onTitleChange(newTitle: String) {
        savedStateHandle["form_title"] = newTitle
    }

    fun onDescriptionChange(newDescription: String) {
        savedStateHandle["form_description"] = newDescription
    }

    fun onPriorityChange(newPriority: String) {
        savedStateHandle["form_priority"] = newPriority
    }

    fun onStatusChange(newStatus: String) {
        savedStateHandle["form_status"] = newStatus
    }

    fun populateFormForEdit(bug: BugEntity) {
        savedStateHandle["form_title"] = bug.title
        savedStateHandle["form_description"] = bug.description
        savedStateHandle["form_priority"] = bug.priority
        savedStateHandle["form_status"] = bug.status
    }

    fun clearForm() {
        savedStateHandle["form_title"] = ""
        savedStateHandle["form_description"] = ""
        savedStateHandle["form_priority"] = "MEDIUM"
        savedStateHandle["form_status"] = "OPEN"
    }

    fun saveBug(editingBugId: String? = null, onSaved: () -> Unit) {
        val title = formTitle.value.trim()
        val description = formDescription.value.trim()
        val priority = formPriority.value
        val status = formStatus.value

        if (title.isEmpty() || description.isEmpty()) return

        viewModelScope.launch {
            if (editingBugId != null) {
                val existing = repository.getBugById(editingBugId)
                if (existing != null) {
                    repository.updateBug(existing, title, description, priority, status)
                }
            } else {
                repository.addBug(title, description, priority, status)
            }
            clearForm()
            triggerSync()
            onSaved()
        }
    }

    fun deleteBug(id: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteBug(id)
            triggerSync()
            onDeleted()
        }
    }

    fun triggerSync() {
        viewModelScope.launch {
            _syncStatus.value = SyncUiStatus.Syncing
            when (val result = repository.syncWithBackend()) {
                is SyncResult.Success -> {
                    _syncStatus.value = SyncUiStatus.Success("Synced with backend")
                }
                is SyncResult.Error -> {
                    _syncStatus.value = SyncUiStatus.Error(result.message)
                    SyncWorker.scheduleSync(getApplication())
                }
            }
        }
    }

    init {
        triggerSync()
    }
}

class BugViewModelFactory(
    private val application: Application,
    private val repository: BugRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
        if (modelClass.isAssignableFrom(BugViewModel::class.java)) {
            val savedStateHandle = extras.createSavedStateHandle()
            @Suppress("UNCHECKED_CAST")
            return BugViewModel(
                application,
                repository,
                savedStateHandle
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return create(modelClass, CreationExtras.Empty)
    }
}
