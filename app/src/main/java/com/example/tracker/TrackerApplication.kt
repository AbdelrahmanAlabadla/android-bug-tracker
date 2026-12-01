package com.example.tracker

import android.app.Application
import com.example.tracker.data.local.BugDatabase
import com.example.tracker.data.remote.RetrofitClient
import com.example.tracker.data.repository.BugRepository

class TrackerApplication : Application() {
    val database by lazy { BugDatabase.getDatabase(this) }
    val repository by lazy { BugRepository(database.bugDao(), RetrofitClient.apiService) }
}
