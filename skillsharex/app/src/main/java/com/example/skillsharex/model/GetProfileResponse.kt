package com.example.skillsharex.model

import com.google.gson.annotations.SerializedName

data class GetProfileResponse(
    val success: Boolean,
    val data: ProfileData?
)

data class ProfileData(
    val name: String,
    val role: String,
    val profile_image: String? = null,
    val skills: List<String>? = emptyList(),
    val email: String? = null,
    val phone: String? = null,
    val interests: List<String>? = emptyList(),
    val rating: Double? = 0.0,
    val rating_count: Int? = 0,
    val sessions_count: Int? = 0,
    val notifications_enabled: Boolean? = true
)

data class UpdateProfileRequest(
    val user_id: Int,
    val full_name: String,
    val role: String,
    val skills: List<String>,
    val phone: String? = null,
    val interests: List<String>? = null
)

data class CourseListResponse(
    @SerializedName("success")
    val success: Boolean,

    @SerializedName("data")
    val data: List<CourseData>? = emptyList(),

    @SerializedName("message")
    val message: String? = null
)
