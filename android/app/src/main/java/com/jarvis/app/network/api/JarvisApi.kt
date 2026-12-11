package com.jarvis.app.network.api

import com.jarvis.app.network.model.AiChatRequest
import com.jarvis.app.network.model.LoginRequest
import com.jarvis.app.network.model.LoginResponse
import com.jarvis.app.network.model.LogoutRequest
import com.jarvis.app.network.model.RefreshResponse
import com.jarvis.app.network.model.RefreshTokenRequest
import com.jarvis.app.network.model.RegisterRequest
import com.jarvis.app.network.model.RegisterResponse
import com.jarvis.app.network.model.AiChatResponse
import com.jarvis.app.network.model.AuthUrlResponse
import com.jarvis.app.network.model.ChatRequest
import com.jarvis.app.network.model.ChatResponse
import com.jarvis.app.network.model.ConnectIntegrationRequest
import com.jarvis.app.network.model.ConversationResponse
import com.jarvis.app.network.model.CreateConversationRequest
import com.jarvis.app.network.model.CreateMemoryRequest
import com.jarvis.app.network.model.DisconnectRequest
import com.jarvis.app.network.model.GenericMessageResponse
import com.jarvis.app.network.model.HealthResponse
import com.jarvis.app.network.model.IntegrationStatusResponse
import com.jarvis.app.network.model.Memory
import com.jarvis.app.network.model.MemoryListResponse
import com.jarvis.app.network.model.SetWeatherCityRequest
import com.jarvis.app.network.model.UpdateMemoryRequest
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface JarvisApi {

    // ── Auth ──────────────────────────────────────────────────────────────────

    @POST("api/v1/auth/register")
    suspend fun register(@Body request: RegisterRequest): RegisterResponse

    @POST("api/v1/auth/login")
    suspend fun login(@Body request: LoginRequest): LoginResponse

    @POST("api/v1/auth/refresh")
    suspend fun refresh(@Body request: RefreshTokenRequest): RefreshResponse

    @POST("api/v1/auth/logout")
    suspend fun logout(@Body request: LogoutRequest): GenericMessageResponse

    // ── Health ────────────────────────────────────────────────────────────────

    @GET("health")
    suspend fun health(): HealthResponse

    // Legacy test endpoint — preserved from Step 1
    @POST("api/v1/chat/test")
    suspend fun chatTest(@Body request: ChatRequest): ChatResponse

    // Step 3: real AI chat
    @POST("api/v1/chat")
    suspend fun chat(@Body request: AiChatRequest): AiChatResponse

    // Conversation management
    @POST("api/v1/conversations")
    suspend fun createConversation(@Body request: CreateConversationRequest): ConversationResponse

    // Memory management — user_id comes from the JWT token, not from query params.
    @GET("api/v1/memories")
    suspend fun listMemories(): MemoryListResponse

    @GET("api/v1/memories/search")
    suspend fun searchMemories(@Query("q") query: String): MemoryListResponse

    @POST("api/v1/memories")
    suspend fun createMemory(@Body request: CreateMemoryRequest): Memory

    @PATCH("api/v1/memories/{id}")
    suspend fun updateMemory(
        @Path("id") id: String,
        @Body request: UpdateMemoryRequest
    ): Memory

    @DELETE("api/v1/memories/{id}")
    suspend fun deleteMemory(@Path("id") id: String): Map<String, Boolean>

    // ── Step 9: Integrations ──────────────────────────────────────────────────

    // user_id is taken from the JWT token on the backend — no query param needed.
    @GET("api/v1/integrations/status")
    suspend fun getIntegrationStatus(): IntegrationStatusResponse

    @POST("api/v1/integrations/google/connect")
    suspend fun beginGoogleConnect(@Body request: ConnectIntegrationRequest): AuthUrlResponse

    @POST("api/v1/integrations/{provider}/disconnect")
    suspend fun disconnectIntegration(
        @Path("provider") provider: String,
        @Body request: DisconnectRequest
    ): GenericMessageResponse

    @POST("api/v1/integrations/weather/city")
    suspend fun setWeatherCity(@Body request: SetWeatherCityRequest): GenericMessageResponse
}
