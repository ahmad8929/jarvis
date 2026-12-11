package com.jarvis.app.network.model

import com.google.gson.annotations.SerializedName

// ── Step 1 / legacy test endpoint ────────────────────────────────────────────

data class ChatRequest(
    @SerializedName("message") val message: String
)

data class ChatResponse(
    @SerializedName("reply") val reply: String,
    @SerializedName("timestamp") val timestamp: String
)

data class HealthResponse(
    @SerializedName("status") val status: String,
    @SerializedName("service") val service: String
)

// ── Step 3 / AI chat endpoint ─────────────────────────────────────────────────

data class AiChatRequest(
    @SerializedName("conversation_id") val conversationId: String,
    @SerializedName("message") val message: String,
    @SerializedName("user_timezone") val userTimezone: String = java.util.TimeZone.getDefault().id,
    @SerializedName("local_context") val localContext: String? = null
)

data class MessageInfo(
    @SerializedName("id") val id: String,
    @SerializedName("content") val content: String
)

data class AiChatResponse(
    @SerializedName("conversation_id") val conversationId: String,
    @SerializedName("user_message") val userMessage: MessageInfo,
    @SerializedName("assistant_message") val assistantMessage: MessageInfo,
    @SerializedName("action") val action: ActionResponse? = null
)

// ── Step 5 / action response from intent extraction ───────────────────────────

data class ActionResponse(
    @SerializedName("type") val type: String,
    @SerializedName("data") val data: Map<String, Any?> = emptyMap(),
    @SerializedName("clarification_needed") val clarificationNeeded: Boolean = false,
    @SerializedName("clarification_question") val clarificationQuestion: String? = null
)

// ── Conversation management ───────────────────────────────────────────────────

data class CreateConversationRequest(
    @SerializedName("title") val title: String = "JARVIS Chat"
)

data class ConversationResponse(
    @SerializedName("id") val id: String,
    @SerializedName("user_id") val userId: String,
    @SerializedName("title") val title: String
)
