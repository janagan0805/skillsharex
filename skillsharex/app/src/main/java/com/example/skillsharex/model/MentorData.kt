package com.example.skillsharex.model

import com.google.gson.annotations.SerializedName

// Response wrapper for the top mentors API call
data class TopMentorsResponse(
    @SerializedName("status") val status: Boolean,
    @SerializedName("data") val data: List<MentorData>
)

// Represents a single mentor from the backend
data class MentorData(
    val id: String,
    val name: String? = null,
    val status: String? = "offline",
    val phone: String? = null,
    val imageUrl: String? = null,
    val rating: Double? = 0.0,
    val rating_count: Int? = 0,
    val skill: List<String> = emptyList()
)
