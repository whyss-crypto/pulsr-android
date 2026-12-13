package com.pulsr.android.data

interface HealthDataSource {
    suspend fun hasPermissions(): Boolean
    suspend fun loadDays(count: Int, detailedDays: Int): List<RawDay>
}
