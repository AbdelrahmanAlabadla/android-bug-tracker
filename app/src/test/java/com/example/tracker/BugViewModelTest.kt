package com.example.tracker

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import com.example.tracker.ui.BugViewModel
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class BugViewModelTest {
    private lateinit var savedStateHandle: SavedStateHandle

    @Before
    fun setup() {
        savedStateHandle = SavedStateHandle()
    }

    @Test
    fun testFormStatePreservationInSavedStateHandle() {
        val dao = FakeBugDao()
        val apiService = FakeBugApiService()
        val repository = com.example.tracker.data.repository.BugRepository(dao, apiService)
        val mockApp = Application()

        val viewModel = BugViewModel(
            application = mockApp,
            repository = repository,
            savedStateHandle = savedStateHandle
        )

        viewModel.onTitleChange("Unsaved Title Draft")
        viewModel.onDescriptionChange("Unsaved Description Draft")
        viewModel.onPriorityChange("HIGH")
        viewModel.onStatusChange("IN_PROGRESS")

        assertEquals("Unsaved Title Draft", viewModel.formTitle.value)
        assertEquals("Unsaved Description Draft", viewModel.formDescription.value)
        assertEquals("HIGH", viewModel.formPriority.value)
        assertEquals("IN_PROGRESS", viewModel.formStatus.value)

        val restoredViewModel = BugViewModel(
            application = mockApp,
            repository = repository,
            savedStateHandle = savedStateHandle
        )

        assertEquals("Unsaved Title Draft", restoredViewModel.formTitle.value)
        assertEquals("Unsaved Description Draft", restoredViewModel.formDescription.value)
        assertEquals("HIGH", restoredViewModel.formPriority.value)
        assertEquals("IN_PROGRESS", restoredViewModel.formStatus.value)
    }
}
