package com.example.skillsharex.model

import com.google.gson.annotations.SerializedName

// Response wrapper for the course detail API call
data class CourseDetailResponse(
    val success: Boolean,
    val message: String,
    val data: CourseDetailData
)

data class CourseAiDetails(
    val overview: String? = null,
    val detailed_description: String? = null,
    val what_you_learn: List<String>? = emptyList(),
    val skills_covered: List<String>? = emptyList(),
    val level: String? = null,
    val duration: String? = null,
    val language: String? = null,
    val prerequisites: List<String>? = emptyList(),
    val learning_topics: List<String>? = emptyList(),
    val expected_outcomes: List<String>? = emptyList(),
    val ai_status: String? = "pending",
    val ai_generated_at: String? = null,
    val ai_error: String? = null
)

data class CourseDetailData(
    val id: Int,
    val course_name: String,
    val description: String? = "",
    val cover_image: String?,
    val rating: Double,
    val rating_count: Int,
    val status: String,
    val mentor: MentorDetail,
    val category: String? = null,
    val ai_details: CourseAiDetails? = null
)

// Represents the detailed information for a single course
data class CourseDetail(
    @SerializedName("id") val id: Int,
    @SerializedName("title") val title: String,
    @SerializedName("mentor_name") val mentorName: String,
    @SerializedName("description") val description: String,
    @SerializedName("image_path") val coverImage: String?,
    @SerializedName("rating") val rating: Double,
    @SerializedName("total_hours") val totalHours: String,
    @SerializedName("lessons") val lessons: List<String>?
)
