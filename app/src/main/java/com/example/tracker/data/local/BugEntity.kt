package com.example.tracker.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "bugs")
data class BugEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String,
    val priority: String, // "LOW", "MEDIUM", "HIGH"
    val status: String,   // "OPEN", "IN_PROGRESS", "RESOLVED", "CLOSED"
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: String = SYNC_STATE_PENDING_INSERT,
    val isDeleted: Boolean = false
) {
    companion object {
        const val SYNC_STATE_SYNCED = "SYNCED"
        const val SYNC_STATE_PENDING_INSERT = "PENDING_INSERT"
        const val SYNC_STATE_PENDING_UPDATE = "PENDING_UPDATE"
        const val SYNC_STATE_PENDING_DELETE = "PENDING_DELETE"
    }
}
