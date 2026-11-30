package com.example.tracker

import com.example.tracker.data.local.BugDao
import com.example.tracker.data.local.BugEntity
import com.example.tracker.data.remote.BugApiService
import com.example.tracker.data.remote.BugDto
import com.example.tracker.data.remote.SyncRequestDto
import com.example.tracker.data.remote.SyncResponseDto
import com.example.tracker.data.repository.BugRepository
import com.example.tracker.data.repository.SyncResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response

class FakeBugDao : BugDao {
    private val db = mutableMapOf<String, BugEntity>()
    private val flowState = MutableStateFlow<List<BugEntity>>(emptyList())

    private fun updateFlow() {
        flowState.value = db.values.filter { !it.isDeleted }.sortedByDescending { it.updatedAt }
    }

    override fun getAllActiveBugs(): Flow<List<BugEntity>> = flowState

    override suspend fun getAllActiveBugsList(): List<BugEntity> {
        return db.values.filter { !it.isDeleted }.sortedByDescending { it.updatedAt }
    }

    override suspend fun getBugById(id: String): BugEntity? = db[id]?.takeIf { !it.isDeleted }

    override suspend fun getUnsyncedBugs(): List<BugEntity> {
        return db.values.filter { it.syncState != BugEntity.SYNC_STATE_SYNCED || it.isDeleted }
    }

    override suspend fun insertBug(bug: BugEntity) {
        db[bug.id] = bug
        updateFlow()
    }

    override suspend fun insertAll(bugs: List<BugEntity>) {
        bugs.forEach { db[it.id] = it }
        updateFlow()
    }

    override suspend fun updateBug(bug: BugEntity) {
        db[bug.id] = bug
        updateFlow()
    }

    override suspend fun softDeleteBug(id: String, timestamp: Long) {
        db[id]?.let { existing ->
            db[id] = existing.copy(isDeleted = true, syncState = BugEntity.SYNC_STATE_PENDING_DELETE, updatedAt = timestamp)
        }
        updateFlow()
    }

    override suspend fun hardDeleteBug(id: String) {
        db.remove(id)
        updateFlow()
    }

    override suspend fun hardDeleteBugs(ids: List<String>) {
        ids.forEach { db.remove(it) }
        updateFlow()
    }

    override suspend fun deleteAll() {
        db.clear()
        updateFlow()
    }
}

class FakeBugApiService(var shouldFail: Boolean = false) : BugApiService {
    val serverBugs = mutableMapOf<String, BugDto>()

    override suspend fun getAllBugs(updatedAfter: Long): Response<List<BugDto>> {
        if (shouldFail) throw RuntimeException("Network Offline")
        return Response.success(serverBugs.values.filter { !it.isDeleted }.toList())
    }

    override suspend fun getBugById(id: String): Response<BugDto> {
        if (shouldFail) throw RuntimeException("Network Offline")
        val bug = serverBugs[id] ?: return Response.error(404, okhttp3.ResponseBody.create(null, "Not Found"))
        return Response.success(bug)
    }

    override suspend fun createBug(bug: BugDto): Response<BugDto> {
        if (shouldFail) throw RuntimeException("Network Offline")
        serverBugs[bug.id] = bug
        return Response.success(bug)
    }

    override suspend fun updateBug(id: String, bug: BugDto): Response<BugDto> {
        if (shouldFail) throw RuntimeException("Network Offline")
        serverBugs[id] = bug
        return Response.success(bug)
    }

    override suspend fun deleteBug(id: String): Response<Unit> {
        if (shouldFail) throw RuntimeException("Network Offline")
        serverBugs.remove(id)
        return Response.success(Unit)
    }

    override suspend fun syncBugs(syncRequest: SyncRequestDto): Response<SyncResponseDto> {
        if (shouldFail) throw RuntimeException("Network Offline")

        val syncedIds = mutableListOf<String>()
        syncRequest.clientBugs.forEach { item ->
            if (item.isDeleted || item.syncState == BugEntity.SYNC_STATE_PENDING_DELETE) {
                serverBugs.remove(item.id)
            } else {
                serverBugs[item.id] = BugDto(
                    id = item.id,
                    title = item.title,
                    description = item.description,
                    priority = item.priority,
                    status = item.status,
                    createdAt = item.createdAt,
                    updatedAt = item.updatedAt,
                    isDeleted = false
                )
            }
            syncedIds.add(item.id)
        }

        return Response.success(
            SyncResponseDto(
                serverBugs = serverBugs.values.toList(),
                syncedIds = syncedIds,
                serverTime = System.currentTimeMillis()
            )
        )
    }
}

class BugRepositoryTest {
    private lateinit var dao: FakeBugDao
    private lateinit var apiService: FakeBugApiService
    private lateinit var repository: BugRepository

    @Before
    fun setup() {
        dao = FakeBugDao()
        apiService = FakeBugApiService()
        repository = BugRepository(dao, apiService)
    }

    @Test
    fun testOfflineInsertUpdateDelete() = runBlocking {
        val bug = repository.addBug("Crash on login", "NullPointer in AuthManager", "HIGH", "OPEN")
        assertNotNull(bug.id)
        assertEquals("Crash on login", bug.title)
        assertEquals(BugEntity.SYNC_STATE_PENDING_INSERT, bug.syncState)

        val listAfterInsert = dao.getAllActiveBugsList()
        assertEquals(1, listAfterInsert.size)

        repository.updateBug(bug, "Crash on login v2", "Updated desc", "HIGH", "IN_PROGRESS")
        val updatedBug = dao.getBugById(bug.id)
        assertNotNull(updatedBug)
        assertEquals("Crash on login v2", updatedBug!!.title)
        assertEquals("IN_PROGRESS", updatedBug.status)

        repository.deleteBug(bug.id)
        val listAfterDelete = dao.getAllActiveBugsList()
        assertEquals(0, listAfterDelete.size)
    }

    @Test
    fun testSyncWithBackendSuccess() = runBlocking {
        apiService.shouldFail = false

        val bug = repository.addBug("UI Lag", "Slow rendering", "MEDIUM", "OPEN")
        assertEquals(BugEntity.SYNC_STATE_PENDING_INSERT, dao.getBugById(bug.id)!!.syncState)

        val syncResult = repository.syncWithBackend()
        assertTrue(syncResult is SyncResult.Success)

        val syncedBug = dao.getBugById(bug.id)
        assertNotNull(syncedBug)
        assertEquals(BugEntity.SYNC_STATE_SYNCED, syncedBug!!.syncState)

        assertTrue(apiService.serverBugs.containsKey(bug.id))
    }

    @Test
    fun testSyncNetworkFailurePreservesLocalState() = runBlocking {
        apiService.shouldFail = true

        val bug = repository.addBug("Network error bug", "Desc", "LOW", "OPEN")

        val syncResult = repository.syncWithBackend()
        assertTrue(syncResult is SyncResult.Error)

        val localBug = dao.getBugById(bug.id)
        assertNotNull(localBug)
        assertEquals(BugEntity.SYNC_STATE_PENDING_INSERT, localBug!!.syncState)
    }
}
