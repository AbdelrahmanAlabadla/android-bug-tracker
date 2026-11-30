package com.example.tracker.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BugDao {
    @Query("SELECT * FROM bugs WHERE isDeleted = 0 ORDER BY updatedAt DESC")
    fun getAllActiveBugs(): Flow<List<BugEntity>>

    @Query("SELECT * FROM bugs WHERE isDeleted = 0 ORDER BY updatedAt DESC")
    suspend fun getAllActiveBugsList(): List<BugEntity>

    @Query("SELECT * FROM bugs WHERE id = :id AND isDeleted = 0 LIMIT 1")
    suspend fun getBugById(id: String): BugEntity?

    @Query("SELECT * FROM bugs WHERE syncState != 'SYNCED' OR isDeleted = 1")
    suspend fun getUnsyncedBugs(): List<BugEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBug(bug: BugEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(bugs: List<BugEntity>)

    @Update
    suspend fun updateBug(bug: BugEntity)

    @Query("UPDATE bugs SET isDeleted = 1, syncState = 'PENDING_DELETE', updatedAt = :timestamp WHERE id = :id")
    suspend fun softDeleteBug(id: String, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM bugs WHERE id = :id")
    suspend fun hardDeleteBug(id: String)

    @Query("DELETE FROM bugs WHERE id IN (:ids)")
    suspend fun hardDeleteBugs(ids: List<String>)

    @Query("DELETE FROM bugs")
    suspend fun deleteAll()
}
