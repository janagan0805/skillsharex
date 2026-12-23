package com.example.skillsharex.model

import com.google.gson.annotations.SerializedName

/* ---------- USER SESSIONS ---------- */
data class UserSessionsResponse(
    val status: Boolean = false,
    val message: String? = null,
    val data: List<UserSessionItem>? = emptyList()
)

data class UserSessionItem(
    val id: Int = 0,
    val title: String = "",
    val description: String? = null,
    val skill: String? = null,
    val date: String? = null,
    val start_time: String? = null,
    val end_time: String? = null,
    val status: String? = "UPCOMING",
    val mentor_id: Int = 0,
    val mentor_name: String? = null,
    val mentor_image: String? = null,
    val learner_id: Int? = null,
    val learner_name: String? = null
)

/* ---------- REVIEWS ---------- */
data class ReviewsResponse(
    val success: Boolean = false,
    val message: String? = null,
    val data: List<ReviewItem>? = emptyList(),
    val received: List<ReviewItem>? = emptyList(),
    val given: List<ReviewItem>? = emptyList()
)

data class ReviewItem(
    val id: Int = 0,
    val mentor_id: Int = 0,
    val reviewer_id: Int = 0,
    val session_id: Int? = null,
    val course_id: Int? = null,
    val rating: Double = 0.0,
    val comment: String = "",
    val reviewer_name: String? = null,
    val reviewer_image: String? = null,
    val mentor_name: String? = null,
    val session_title: String? = null,
    val course_title: String? = null,
    val review_type: String? = "received",
    val created_at: String? = null
)

data class AddReviewRequest(
    val mentor_id: Int,
    val reviewer_id: Int,
    val session_id: Int? = null,
    val course_id: Int? = null,
    val rating: Float,
    val comment: String
)

/* ---------- NOTIFICATIONS ---------- */
data class NotificationsResponse(
    val success: Boolean = false,
    val message: String? = null,
    val data: List<NotificationItem>? = emptyList()
)

data class NotificationItem(
    val id: Int = 0,
    val title: String = "",
    val message: String = "",
    val type: String = "general",
    val target_type: String? = null,
    val target_id: Int? = null,
    val is_read: Boolean = false,
    val created_at: String = ""
)

data class MarkNotificationReadRequest(
    val user_id: Int,
    val notification_id: Int = 0,
    val mark_all: Boolean = false
)

data class NotificationPreferenceRequest(
    val user_id: Int,
    val enabled: Boolean
)

data class FcmTokenRequest(
    val user_id: Int,
    val fcm_token: String
)

/* ---------- FEEDBACK ---------- */
data class FeedbackRequest(
    val user_id: Int?,
    val subject: String,
    val message: String
)

/* ---------- SIMPLE GENERIC API RESULT ---------- */
data class SimpleApiResult(
    val success: Boolean = false,
    val message: String = "",
    val data: Any? = null
)

/* ---------- AI COURSE GENERATE REQUEST ---------- */
data class GenerateCourseAiRequest(
    @SerializedName("course_id") val courseId: Int,
    val force: Boolean = false
)

/* ---------- ENROLLMENTS ---------- */
data class EnrollCourseRequest(
    val user_id: Int,
    val course_id: Int
)

data class CheckEnrollmentResponse(
    val success: Boolean = false,
    val enrolled: Boolean = false,
    val status: String? = null
)

data class EnrolledCoursesResponse(
    val success: Boolean = false,
    val message: String? = null,
    val data: List<EnrolledCourseItem>? = emptyList()
)

data class EnrolledCourseItem(
    val enrollment_id: Int = 0,
    val enrollment_status: String = "enrolled",
    val enrolled_at: String? = null,
    val id: Int = 0,
    val course_name: String = "",
    val category: String? = null,
    val description: String? = null,
    val cover_image: String? = null,
    val rating: Double = 0.0,
    val rating_count: Int = 0,
    val status: String = "active",
    val mentor_id: Int = 0,
    val mentor_name: String? = null,
    val mentor_online_status: String? = "offline"
)
