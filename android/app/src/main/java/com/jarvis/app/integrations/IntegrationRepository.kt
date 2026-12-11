package com.jarvis.app.integrations

import com.jarvis.app.network.api.JarvisApi
import com.jarvis.app.network.model.ConnectIntegrationRequest
import com.jarvis.app.network.model.DisconnectRequest
import com.jarvis.app.network.model.IntegrationStatus
import com.jarvis.app.network.model.SetWeatherCityRequest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class IntegrationRepository @Inject constructor(
    private val api: JarvisApi
) {
    // user_id is derived on the backend from the JWT token — not sent from Android.

    suspend fun getStatuses(): List<IntegrationStatus> =
        api.getIntegrationStatus().integrations

    suspend fun beginGoogleConnect(provider: String): String =
        api.beginGoogleConnect(ConnectIntegrationRequest(provider)).url

    suspend fun disconnect(provider: String) {
        api.disconnectIntegration(provider, DisconnectRequest())
    }

    suspend fun setWeatherCity(city: String) {
        api.setWeatherCity(SetWeatherCityRequest(city))
    }
}
