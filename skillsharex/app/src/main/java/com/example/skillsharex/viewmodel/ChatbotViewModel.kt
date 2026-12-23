package com.example.skillsharex.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.example.skillsharex.model.chatbot.ChatMessage
import com.example.skillsharex.model.chatbot.NavigationActionPayload
import com.example.skillsharex.model.chatbot.VoiceAssistantState
import com.example.skillsharex.navigation.Routes
import com.example.skillsharex.repository.ChatbotRepository
import kotlinx.coroutines.launch

class ChatbotViewModel : ViewModel() {

    private val repository = ChatbotRepository()
    private var activeUserId: Int? = null

    var messages by mutableStateOf(listOf(defaultGreeting()))
        private set

    var inputText by mutableStateOf("")
        private set

    var isTyping by mutableStateOf(false)
        private set

    var voiceState by mutableStateOf(VoiceAssistantState.IDLE)
        private set

    var voiceError by mutableStateOf<String?>(null)
        private set

    var voiceLanguage by mutableStateOf("en-IN") // Supports "en-IN" (English) and "ta-IN" (Tamil)
        private set

    var liveTranscript by mutableStateOf("")
        private set

    /**
     * Strictly isolates AI conversation history per authenticated account.
     * Clears in-memory chat & voice state whenever the logged-in user changes.
     */
    fun bindUserSession(userId: Int?, userName: String?) {
        val normalized = userId?.takeIf { it > 0 }
        if (normalized != activeUserId) {
            activeUserId = normalized
            val displayName = userName?.trim()?.takeIf { it.isNotEmpty() }
            messages = listOf(defaultGreeting(displayName))
            inputText = ""
            liveTranscript = ""
            voiceError = null
            voiceState = VoiceAssistantState.IDLE
            isTyping = false
        }
    }

    fun onInputChange(text: String) {
        if (text.length <= MAX_MESSAGE_LENGTH) {
            inputText = text
        }
    }

    fun setLanguage(langTag: String) {
        voiceLanguage = if (langTag == "ta-IN") "ta-IN" else "en-IN"
    }

    fun updateVoiceState(state: VoiceAssistantState, error: String? = null) {
        voiceState = state
        voiceError = error
    }

    fun updateLiveTranscript(text: String) {
        liveTranscript = text
    }

    fun sendMessage(
        userId: Int? = null,
        explicitText: String? = null,
        fromVoice: Boolean = false,
        onAssistantReply: ((String) -> Unit)? = null,
        onNavigationAction: ((NavigationActionPayload) -> Unit)? = null
    ) {
        if (isTyping) return
        val question = (explicitText ?: inputText).trim()
        if (question.isEmpty()) return

        messages = messages + ChatMessage(text = question, isUser = true)
        if (explicitText == null) {
            inputText = ""
        }
        liveTranscript = ""

        val effectiveUserId = userId?.takeIf { it > 0 } ?: activeUserId
        val langHint = if (fromVoice) voiceLanguage else "auto"

        viewModelScope.launch {
            isTyping = true
            if (fromVoice) {
                voiceState = VoiceAssistantState.PROCESSING
                voiceError = null
            }
            try {
                val reply = repository.sendMessage(
                    userQuestion = question,
                    userId = effectiveUserId,
                    language = langHint
                )
                messages = messages + ChatMessage(
                    text = reply.text,
                    isUser = false,
                    isError = reply.isError,
                    navigationAction = reply.navigationAction
                )
                if (!reply.isError) {
                    onAssistantReply?.invoke(reply.text)
                    reply.navigationAction?.let { navAction ->
                        onNavigationAction?.invoke(navAction)
                    }
                } else if (fromVoice) {
                    voiceState = VoiceAssistantState.ERROR
                    voiceError = reply.text
                }
            } finally {
                isTyping = false
            }
        }
    }

    /**
     * Validates and executes ONLY allowlisted SkillShareX routes on the NavController.
     * Never accepts arbitrary deep links or raw route strings from the AI model.
     */
    fun executeValidatedNavigation(
        navController: NavController,
        action: NavigationActionPayload
    ): Boolean {
        val targetId = action.targetId
        val targetRoute = when (action.action.lowercase().trim()) {
            "open_home", "open_courses" -> Routes.HOME
            "open_profile", "open_reviews" -> Routes.PROFILE
            "open_edit_profile" -> Routes.EDIT_PROFILE
            "open_my_learnings" -> Routes.MY_LEARNINGS
            "open_mentors" -> Routes.MENTORS
            "open_community" -> Routes.COMMUNITY
            "open_notifications" -> Routes.NOTIFICATIONS
            "open_settings" -> Routes.SETTINGS
            "open_sessions" -> Routes.MY_LEARNINGS
            "open_mentor_approvals" -> Routes.MENTOR_APPROVALS
            "open_chat" -> return true // Already inside assistant screen
            "open_course_details" -> {
                if (targetId != null && targetId > 0) "${Routes.COURSE_DETAIL}/$targetId" else null
            }
            "open_mentor_details" -> {
                if (targetId != null && targetId > 0) "${Routes.MENTOR_DETAIL}/$targetId" else null
            }
            "open_learning_detail" -> {
                if (targetId != null && targetId > 0) "${Routes.LEARNING_DETAIL}/$targetId" else null
            }
            else -> null
        } ?: return false

        // Keep Chatbot on the back stack so pressing Back returns directly to Chatbot
        // (e.g. Chatbot -> Community -> Back => Chatbot -> Back => previous screen).
        navController.navigate(targetRoute) {
            launchSingleTop = true
        }
        return true
    }

    private fun defaultGreeting(userName: String? = null): ChatMessage {
        val hello = if (!userName.isNullOrBlank()) "Hi $userName!" else "Hi!"
        return ChatMessage(
            text = "$hello I'm SkillShareX AI. Ask me about your enrolled courses, progress, mentors, or say \"Open My Learnings\" — in English or Tamil!",
            isUser = false
        )
    }

    companion object {
        private const val MAX_MESSAGE_LENGTH = 1000
    }
}
