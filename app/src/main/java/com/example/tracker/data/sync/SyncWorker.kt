package com.example.tracker.data.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.tracker.data.local.BugDatabase
import com.example.tracker.data.remote.RetrofitClient
import com.example.tracker.data.repository.BugRepository
import com.example.tracker.data.repository.SyncResult
import java.util.concurrent.TimeUnit

class SyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val database = BugDatabase.getDatabase(applicationContext)
        val repository = BugRepository(database.bugDao(), RetrofitClient.apiService)

        return when (repository.syncWithBackend()) {
            is SyncResult.Success -> Result.success()
            is SyncResult.Error -> Result.retry()
        }
    }

    companion object {
        private const val SYNC_WORK_NAME = "bug_sync_work"

        fun scheduleSync(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val syncRequest = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(
                    androidx.work.BackoffPolicy.EXPONENTIAL,
                    10,
                    TimeUnit.SECONDS
                )
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                SYNC_WORK_NAME,
                androidx.work.ExistingWorkPolicy.REPLACE,
                syncRequest
            )
        }
    }
}
