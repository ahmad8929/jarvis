package com.jarvis.app.network.model

import com.google.gson.annotations.SerializedName

data class Memory(
    @SerializedName("id")           val id: String,
    @SerializedName("user_id")      val userId: String,
    @SerializedName("category")     val category: String,
    @SerializedName("memory_key")   val memoryKey: String,
    @SerializedName("memory_value") val memoryValue: String,
    @SerializedName("source")       val source: String,
    @SerializedName("confidence")   val confidence: Double?,
    @SerializedName("is_active")    val isActive: Boolean,
    @SerializedName("created_at")   val createdAt: String,
    @SerializedName("updated_at")   val updatedAt: String,
    @SerializedName("last_used_at") val lastUsedAt: String?
)

data class MemoryListResponse(
    @SerializedName("memories") val memories: List<Memory>
)

data class CreateMemoryRequest(
    // user_id is derived from the JWT on the backend — not sent from Android.
    @SerializedName("category")     val category: String,
    @SerializedName("memory_key")   val memoryKey: String,
    @SerializedName("memory_value") val memoryValue: String,
    @SerializedName("source")       val source: String = "explicit"
)

data class UpdateMemoryRequest(
    @SerializedName("memory_value") val memoryValue: String?,
    @SerializedName("category")     val category: String?,
    @SerializedName("is_active")    val isActive: Boolean?
)
