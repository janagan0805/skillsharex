package com.example.skillsharex.model

data class MyLearningsResponse(
    val success: Boolean = false,
    val message: String = "",
    val courses: List<EnrolledLearningCourse> = emptyList(),
    val recent_activities: List<LearningActivityItem> = emptyList(),
    val pending_approvals_count: Int = 0
)

data class EnrolledLearningCourse(
    val enrollment_id: Int = 0,
    val course_id: Int = 0,
    val course_name: String = "",
    val category: String = "",
    val overview: String = "",
    val cover_image: String? = null,
    val course_status: String = "active",
    val enrollment_status: String = "enrolled",
    val enrolled_at: String = "",
    val mentor_id: Int = 0,
    val mentor_name: String = "",
    val mentor_image: String? = null,
    val mentor_online_status: String = "offline",
    val mentor_phone: String = "",
    val progress_percentage: Double = 0.0,
    val completed_topics: Int = 0,
    val total_topics: Int = 0,
    val remaining_topics: Int = 0,
    val awaiting_topics: Int = 0,
    val has_topics: Boolean = false,
    val learning_status: String = "Enrolled",
    val next_topic: String? = null,
    val next_session: LearningSessionItem? = null,
    val topics: List<LearningTopicItem> = emptyList()
)

data class LearningTopicItem(
    val topic_id: Int = 0,
    val progress_id: Int = 0,
    val topic_order: Int = 0,
    val topic_title: String = "",
    val topic_description: String = "",
    val is_required: Boolean = true,
    val status: String = "not_started",
    val is_locked: Boolean = false,
    val submission_note: String? = null,
    val submitted_at: String? = null,
    val approved_at: String? = null,
    val rejection_reason: String? = null,
    val related_session: LearningSessionItem? = null
)

data class LearningSessionItem(
    val id: Int = 0,
    val title: String = "",
    val description: String = "",
    val skill: String = "",
    val topic_id: Int? = null,
    val topic_title: String? = null,
    val mentor_id: Int = 0,
    val mentor_name: String = "",
    val mentor_image: String? = null,
    val mentor_phone: String = "",
    val date: String = "",
    val start_time: String = "",
    val end_time: String = "",
    val status: String = "UPCOMING"
)

data class LearningActivityItem(
    val id: Int = 0,
    val enrollment_id: Int? = null,
    val course_id: Int? = null,
    val course_name: String = "",
    val topic_id: Int? = null,
    val activity_type: String = "",
    val activity_title: String = "",
    val activity_description: String = "",
    val created_at: String = ""
)

data class LearningDetailResponse(
    val success: Boolean = false,
    val message: String = "",
    val data: LearningDetailData? = null
)

data class LearningDetailData(
    val enrollment_id: Int = 0,
    val course_id: Int = 0,
    val course_name: String = "",
    val category: String = "",
    val description: String = "",
    val overview: String = "",
    val cover_image: String? = null,
    val course_status: String = "active",
    val enrollment_status: String = "enrolled",
    val enrolled_at: String = "",
    val mentor_id: Int = 0,
    val mentor_name: String = "",
    val mentor_image: String? = null,
    val mentor_online_status: String = "offline",
    val mentor_phone: String = "",
    val progress_percentage: Double = 0.0,
    val completed_topics: Int = 0,
    val total_topics: Int = 0,
    val remaining_topics: Int = 0,
    val awaiting_topics: Int = 0,
    val has_topics: Boolean = false,
    val learning_status: String = "Enrolled",
    val topics: List<LearningTopicItem> = emptyList(),
    val today_sessions: List<LearningSessionItem> = emptyList(),
    val upcoming_sessions: List<LearningSessionItem> = emptyList(),
    val past_sessions: List<LearningSessionItem> = emptyList(),
    val activities: List<LearningActivityItem> = emptyList()
)

data class StartTopicRequest(
    val user_id: Int,
    val enrollment_id: Int,
    val topic_id: Int
)

data class SubmitTopicCompletionRequest(
    val user_id: Int,
    val enrollment_id: Int,
    val topic_id: Int,
    val note: String = ""
)

data class MentorApprovalsResponse(
    val success: Boolean = false,
    val message: String = "",
    val data: List<MentorApprovalItem> = emptyList()
)

data class MentorApprovalItem(
    val progress_id: Int = 0,
    val enrollment_id: Int = 0,
    val course_id: Int = 0,
    val course_name: String = "",
    val topic_id: Int = 0,
    val topic_order: Int = 0,
    val topic_title: String = "",
    val learner_id: Int = 0,
    val learner_name: String = "",
    val learner_image: String? = null,
    val status: String = "awaiting_approval",
    val submission_note: String? = null,
    val submitted_at: String? = null,
    val approved_at: String? = null,
    val rejection_reason: String? = null
)

data class ReviewTopicRequest(
    val mentor_id: Int,
    val progress_id: Int,
    val action: String, // "approve" or "reject"
    val rejection_reason: String = ""
)

data class LearnerSkillsResponse(
    val success: Boolean = false,
    val message: String = "",
    val data: List<LearnerSkillProgressItem> = emptyList()
)

data class LearnerSkillProgressItem(
    val skill_id: Int? = null,
    val skill_name: String = "",
    val related_courses: String = "",
    val course_count: Int = 0,
    val completed_topics: Int = 0,
    val total_topics: Int = 0,
    val progress_percentage: Double = 0.0,
    val learning_status: String = "Not Started",
    val updated_at: String = ""
)

data class LearningHistoryResponse(
    val success: Boolean = false,
    val message: String = "",
    val data: List<LearningActivityItem> = emptyList()
)
