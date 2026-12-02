package com.example.tracker.data.remote

import com.example.tracker.BuildConfig
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object RetrofitClient {
    private var baseUrl: String = BuildConfig.API_BASE_URL

    fun setBaseUrl(url: String) {
        baseUrl = if (url.endsWith("/")) url else "$url/"
        apiService = buildApiService()
    }

    var apiService: BugApiService = buildApiService()
        private set

    private fun buildApiService(): BugApiService {
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(BugApiService::class.java)
    }
}
