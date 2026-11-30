package com.example.tracker.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface BugApiService {
    @GET("api/bugs")
    suspend fun getAllBugs(@Query("updated_after") updatedAfter: Long = 0): Response<List<BugDto>>

    @GET("api/bugs/{id}")
    suspend fun getBugById(@Path("id") id: String): Response<BugDto>

    @POST("api/bugs")
    suspend fun createBug(@Body bug: BugDto): Response<BugDto>

    @PUT("api/bugs/{id}")
    suspend fun updateBug(@Path("id") id: String, @Body bug: BugDto): Response<BugDto>

    @DELETE("api/bugs/{id}")
    suspend fun deleteBug(@Path("id") id: String): Response<Unit>

    @POST("api/bugs/sync")
    suspend fun syncBugs(@Body syncRequest: SyncRequestDto): Response<SyncResponseDto>
}
