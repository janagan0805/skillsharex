package com.example.skillsharex.repository

import android.util.Log
import com.example.skillsharex.model.chatbot.ChatbotRequest
import com.example.skillsharex.model.chatbot.ChatbotResponse
import com.example.skillsharex.model.chatbot.NavigationActionPayload
import com.example.skillsharex.network.AuthApiClient
import com.google.gson.Gson
import java.io.IOException
import java.net.SocketTimeoutException

data class ChatbotReply(
    val text: String,
    val isError: Boolean = false,
    val navigationAction: NavigationActionPayload? = null
)

class ChatbotRepository {

    private val gson = Gson()

    suspend fun sendMessage(
        userQuestion: String,
        userId: Int? = null,
        language: String = "auto"
    ): ChatbotReply {
        val trimmedQuestion = userQuestion.trim()
        if (trimmedQuestion.isEmpty()) {
            return ChatbotReply(
                text = "Please type or speak a question first.",
                isError = true
            )
        }

        val validUserId = userId?.takeIf { it > 0 }

        return try {
            val response = AuthApiClient.api.sendChatbotMessage(
                ChatbotRequest(
                    message = trimmedQuestion,
                    userId = validUserId,
                    language = language
                )
            )

            if (response.isSuccessful) {
                val body = response.body()
                val answer = body?.answer?.trim().orEmpty()
                if (body?.success == true && answer.isNotEmpty()) {
                    ChatbotReply(
                        text = answer,
                        isError = false,
                        navigationAction = body.navigationAction?.takeIf {
                            it.action.isNotBlank() && it.action != "none"
                        }
                    )
                } else {
                    ChatbotReply(
                        text = body?.message?.takeIf { it.isNotBlank() }
                            ?: "The AI assistant did not return a response.",
                        isError = true
                    )
                }
            } else {
                val errorBody = response.errorBody()?.string()
                val parsedError = try {
                    errorBody?.let { gson.fromJson(it, ChatbotResponse::class.java) }
                } catch (_: Exception) {
                    null
                }
                val fallbackMsg = if (response.code() == 429) {
                    "AI quota limit reached on the free tier. Please try again in a moment."
                } else {
                    "Unable to get a response right now. Please try again."
                }
                ChatbotReply(
                    text = parsedError?.message?.takeIf { it.isNotBlank() } ?: fallbackMsg,
                    isError = true
                )
            }
        } catch (e: SocketTimeoutException) {
            Log.e("ChatbotRepository", "Chatbot request timed out", e)
            ChatbotReply(
                text = "The request timed out. Please try again.",
                isError = true
            )
        } catch (e: IOException) {
            Log.e("ChatbotRepository", "Network error calling chatbot API", e)
            ChatbotReply(
                text = "Unable to connect to the server. Please check your connection and try again.",
                isError = true
            )
        } catch (e: Exception) {
            Log.e("ChatbotRepository", "Unexpected chatbot error", e)
            ChatbotReply(
                text = "Something went wrong. Please try again.",
                isError = true
            )
        }
    }
}
