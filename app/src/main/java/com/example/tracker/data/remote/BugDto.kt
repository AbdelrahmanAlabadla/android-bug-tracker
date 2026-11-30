package com.example.tracker.data.remote

import com.google.gson.annotations.SerializedName

data class BugDto(
    @SerializedName("id") val id: String,
    @SerializedName("title") val title: String,
    @SerializedName("description") val description: String,
    @SerializedName("priority") val priority: String,
    @SerializedName("status") val status: String,
    @SerializedName("created_at") val createdAt: Long,
    @SerializedName("updated_at") val updatedAt: Long,
    @SerializedName("is_deleted") val isDeleted: Boolean = false
)

data class BugSyncItemDto(
    @SerializedName("id") val id: String,
    @SerializedName("title") val title: String,
    @SerializedName("description") val description: String,
    @SerializedName("priority") val priority: String,
    @SerializedName("status") val status: String,
    @SerializedName("created_at") val createdAt: Long,
    @SerializedName("updated_at") val updatedAt: Long,
    @SerializedName("sync_state") val syncState: String,
    @SerializedName("is_deleted") val isDeleted: Boolean
)

data class SyncRequestDto(
    @SerializedName("client_bugs") val clientBugs: List<BugSyncItemDto>,
    @SerializedName("last_sync_timestamp") val lastSyncTimestamp: Long = 0
)

data class SyncResponseDto(
    @SerializedName("server_bugs") val serverBugs: List<BugDto>,
    @SerializedName("synced_ids") val syncedIds: List<String>,
    @SerializedName("server_time") val serverTime: Long
)
