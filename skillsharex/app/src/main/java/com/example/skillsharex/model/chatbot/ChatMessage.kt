package com.example.skillsharex.model.chatbot

import com.google.gson.annotations.SerializedName

data class ChatMessage(
    val text: String,
    val isUser: Boolean,
    val isError: Boolean = false,
    val navigationAction: NavigationActionPayload? = null
)

data class NavigationActionPayload(
    @SerializedName("action")
    val action: String = "",

    @SerializedName("target_id")
    val targetId: Int? = null,

    @SerializedName("label")
    val label: String? = null
)

data class ChatbotRequest(
    @SerializedName("message")
    val message: String,

    @SerializedName("user_id")
    val userId: Int? = null,

    @SerializedName("language")
    val language: String = "auto"
)

data class ChatbotResponse(
    @SerializedName("success")
    val success: Boolean = false,

    @SerializedName("answer")
    val answer: String? = null,

    @SerializedName("navigation_action")
    val navigationAction: NavigationActionPayload? = null,

    @SerializedName("message")
    val message: String? = null
)

enum class VoiceAssistantState(val label: String) {
    IDLE("Tap mic to speak"),
    CONNECTING("Connecting mic…"),
    LISTENING("Listening…"),
    PROCESSING("Thinking…"),
    SPEAKING("Speaking…"),
    DISCONNECTED("Voice stopped"),
    ERROR("Voice unavailable")
}
