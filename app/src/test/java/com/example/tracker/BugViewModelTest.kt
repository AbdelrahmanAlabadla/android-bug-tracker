package com.example.tracker

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import androidx.lifecycle.SavedStateHandle
import com.example.tracker.ui.BugViewModel
import org.junit.Assert.assertEquals
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BugViewModelTest {
    private lateinit var savedStateHandle: SavedStateHandle

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        savedStateHandle = SavedStateHandle()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testFormStatePreservationInSavedStateHandle() {
        val dao = FakeBugDao()
        val apiService = FakeBugApiService()
        val repository = com.example.tracker.data.repository.BugRepository(dao, apiService)

        val viewModel = BugViewModel(
            repository = repository,
            savedStateHandle = savedStateHandle,
            scheduleSync = {}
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
            repository = repository,
            savedStateHandle = savedStateHandle,
            scheduleSync = {}
        )

        assertEquals("Unsaved Title Draft", restoredViewModel.formTitle.value)
        assertEquals("Unsaved Description Draft", restoredViewModel.formDescription.value)
        assertEquals("HIGH", restoredViewModel.formPriority.value)
        assertEquals("IN_PROGRESS", restoredViewModel.formStatus.value)
    }
}
