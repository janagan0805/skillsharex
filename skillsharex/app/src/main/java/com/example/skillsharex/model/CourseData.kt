package com.example.skillsharex.model

data class CourseData(
    val id: Int,
    val course_name: String,
    val cover_image: String?,
    val rating: Double,
    val rating_count: Int,
    val mentor_name: String,
    val mentor_online_status: String,
    val status: String,
    val category: String? = null
)
