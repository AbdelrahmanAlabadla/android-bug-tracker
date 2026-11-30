package com.example.tracker.data.repository

import com.example.tracker.data.local.BugDao
import com.example.tracker.data.local.BugEntity
import com.example.tracker.data.remote.BugApiService
import com.example.tracker.data.remote.BugSyncItemDto
import com.example.tracker.data.remote.SyncRequestDto
import kotlinx.coroutines.flow.Flow
import java.util.UUID

sealed class SyncResult {
    object Success : SyncResult()
    data class Error(val message: String) : SyncResult()
}

class BugRepository(
    private val bugDao: BugDao,
    private val apiService: BugApiService
) {
    val allBugs: Flow<List<BugEntity>> = bugDao.getAllActiveBugs()

    suspend fun getBugById(id: String): BugEntity? {
        return bugDao.getBugById(id)
    }

    suspend fun addBug(title: String, description: String, priority: String, status: String): BugEntity {
        val now = System.currentTimeMillis()
        val newBug = BugEntity(
            id = UUID.randomUUID().toString(),
            title = title,
            description = description,
            priority = priority,
            status = status,
            createdAt = now,
            updatedAt = now,
            syncState = BugEntity.SYNC_STATE_PENDING_INSERT,
            isDeleted = false
        )
        bugDao.insertBug(newBug)
        return newBug
    }

    suspend fun updateBug(bug: BugEntity, title: String, description: String, priority: String, status: String) {
        val now = System.currentTimeMillis()
        val updatedSyncState = if (bug.syncState == BugEntity.SYNC_STATE_PENDING_INSERT) {
            BugEntity.SYNC_STATE_PENDING_INSERT
        } else {
            BugEntity.SYNC_STATE_PENDING_UPDATE
        }
        val updatedBug = bug.copy(
            title = title,
            description = description,
            priority = priority,
            status = status,
            updatedAt = now,
            syncState = updatedSyncState
        )
        bugDao.updateBug(updatedBug)
    }

    suspend fun deleteBug(id: String) {
        val existing = bugDao.getBugById(id) ?: return
        if (existing.syncState == BugEntity.SYNC_STATE_PENDING_INSERT) {
            bugDao.hardDeleteBug(id)
        } else {
            bugDao.softDeleteBug(id)
        }
    }

    suspend fun syncWithBackend(): SyncResult {
        return try {
            val unsyncedBugs = bugDao.getUnsyncedBugs()
            val syncItems = unsyncedBugs.map { entity ->
                BugSyncItemDto(
                    id = entity.id,
                    title = entity.title,
                    description = entity.description,
                    priority = entity.priority,
                    status = entity.status,
                    createdAt = entity.createdAt,
                    updatedAt = entity.updatedAt,
                    syncState = entity.syncState,
                    isDeleted = entity.isDeleted
                )
            }

            val request = SyncRequestDto(clientBugs = syncItems)
            val response = apiService.syncBugs(request)

            if (response.isSuccessful && response.body() != null) {
                val syncData = response.body()!!

                for (unsynced in unsyncedBugs) {
                    if (syncData.syncedIds.contains(unsynced.id)) {
                        if (unsynced.isDeleted || unsynced.syncState == BugEntity.SYNC_STATE_PENDING_DELETE) {
                            bugDao.hardDeleteBug(unsynced.id)
                        } else {
                            val syncedEntity = unsynced.copy(syncState = BugEntity.SYNC_STATE_SYNCED)
                            bugDao.updateBug(syncedEntity)
                        }
                    }
                }

                // Upsert server bugs safely without overwriting newer unsynced local edits
                for (dto in syncData.serverBugs) {
                    val localBug = bugDao.getBugById(dto.id)
                    if (localBug == null || localBug.syncState == BugEntity.SYNC_STATE_SYNCED || dto.updatedAt >= localBug.updatedAt) {
                        bugDao.insertBug(
                            BugEntity(
                                id = dto.id,
                                title = dto.title,
                                description = dto.description,
                                priority = dto.priority,
                                status = dto.status,
                                createdAt = dto.createdAt,
                                updatedAt = dto.updatedAt,
                                syncState = BugEntity.SYNC_STATE_SYNCED,
                                isDeleted = dto.isDeleted
                            )
                        )
                    }
                }
                SyncResult.Success
            } else {
                SyncResult.Error("Server error: ${response.code()} ${response.message()}")
            }
        } catch (e: Exception) {
            SyncResult.Error("Network failure: ${e.localizedMessage ?: "Connection error"}")
        }
    }
}
