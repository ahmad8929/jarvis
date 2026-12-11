package com.jarvis.app.network.model

import com.google.gson.annotations.SerializedName

data class IntegrationStatus(
    @SerializedName("provider")   val provider: String,
    @SerializedName("status")     val status: String,
    @SerializedName("scopes")     val scopes: List<String>? = null,
    @SerializedName("config")     val config: Map<String, Any>? = null,
    @SerializedName("last_error") val lastError: String? = null
) {
    val isConnected get() = status == "connected"
}

data class IntegrationStatusResponse(
    @SerializedName("integrations") val integrations: List<IntegrationStatus>
)

// user_id is no longer sent — the backend takes it from the JWT token.
data class ConnectIntegrationRequest(
    @SerializedName("provider") val provider: String
)

data class AuthUrlResponse(
    @SerializedName("url") val url: String
)

// No body needed — user_id from JWT, provider from path param.
class DisconnectRequest

data class SetWeatherCityRequest(
    @SerializedName("city") val city: String
)

data class GenericMessageResponse(
    @SerializedName("message") val message: String
)
