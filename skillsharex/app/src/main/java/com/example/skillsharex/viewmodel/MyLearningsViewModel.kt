package com.example.skillsharex.viewmodel

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.skillsharex.model.EnrolledLearningCourse
import com.example.skillsharex.model.LearningActivityItem
import com.example.skillsharex.model.LearningDetailData
import com.example.skillsharex.model.MentorApprovalItem
import com.example.skillsharex.model.ReviewTopicRequest
import com.example.skillsharex.model.StartTopicRequest
import com.example.skillsharex.model.SubmitTopicCompletionRequest
import com.example.skillsharex.network.AuthApiClient
import kotlinx.coroutines.launch

class MyLearningsViewModel : ViewModel() {

    // --- Dashboard state ---
    var courses by mutableStateOf<List<EnrolledLearningCourse>>(emptyList())
        private set

    var recentActivities by mutableStateOf<List<LearningActivityItem>>(emptyList())
        private set

    var fullHistory by mutableStateOf<List<LearningActivityItem>>(emptyList())
        private set

    var pendingApprovalsCount by mutableIntStateOf(0)
        private set

    var isLoading by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    // --- Individual learning detail state ---
    var learningDetail by mutableStateOf<LearningDetailData?>(null)
        private set

    var isDetailLoading by mutableStateOf(false)
        private set

    var detailError by mutableStateOf<String?>(null)
        private set

    // --- Mentor approvals state ---
    var mentorApprovals by mutableStateOf<List<MentorApprovalItem>>(emptyList())
        private set

    var isApprovalsLoading by mutableStateOf(false)
        private set

    var approvalsError by mutableStateOf<String?>(null)
        private set

    // --- Action feedback ---
    var isSubmitting by mutableStateOf(false)
        private set

    var actionMessage by mutableStateOf<String?>(null)
        private set

    var actionIsError by mutableStateOf(false)
        private set

    private var lastLoadedUserId = -1
    private var lastLoadedAtMs = 0L

    fun loadMyLearnings(userId: Int, force: Boolean = false) {
        if (userId <= 0) {
            courses = emptyList()
            recentActivities = emptyList()
            pendingApprovalsCount = 0
            errorMessage = "Please log in to view your learnings."
            return
        }

        if (isLoading) return
        val now = System.currentTimeMillis()
        val cacheFresh = lastLoadedUserId == userId &&
            (now - lastLoadedAtMs) < CACHE_TTL_MS &&
            courses.isNotEmpty()
        if (cacheFresh && !force) return

        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            if (lastLoadedUserId != userId) {
                courses = emptyList()
                recentActivities = emptyList()
                fullHistory = emptyList()
            }

            try {
                val response = AuthApiClient.api.getMyLearnings(userId)
                val body = response.body()
                if (response.isSuccessful && body != null && body.success) {
                    courses = body.courses
                    recentActivities = body.recent_activities
                    pendingApprovalsCount = body.pending_approvals_count
                    lastLoadedUserId = userId
                    lastLoadedAtMs = System.currentTimeMillis()
                } else {
                    if (courses.isEmpty()) {
                        errorMessage = body?.message?.ifBlank { null } ?: "Unable to load your learnings."
                    }
                }
            } catch (e: Exception) {
                Log.e("MyLearningsVM", "Failed to load learnings for user=$userId", e)
                if (courses.isEmpty()) {
                    errorMessage = "Unable to connect to the server. Please check your connection."
                }
            } finally {
                isLoading = false
            }
        }
    }

    fun loadLearningHistory(userId: Int) {
        if (userId <= 0) return
        viewModelScope.launch {
            try {
                val response = AuthApiClient.api.getLearningHistory(userId, 50)
                val body = response.body()
                if (response.isSuccessful && body != null && body.success) {
                    fullHistory = body.data
                }
            } catch (e: Exception) {
                Log.e("MyLearningsVM", "Failed to load history for user=$userId", e)
            }
        }
    }

    fun loadLearningDetail(userId: Int, enrollmentId: Int, force: Boolean = false) {
        if (userId <= 0 || enrollmentId <= 0) {
            detailError = "Invalid enrollment reference."
            return
        }
        if (isDetailLoading) return
        if (!force && learningDetail?.enrollment_id == enrollmentId) return

        viewModelScope.launch {
            isDetailLoading = true
            detailError = null
            if (learningDetail?.enrollment_id != enrollmentId) {
                learningDetail = null
            }

            try {
                val response = AuthApiClient.api.getLearningDetail(userId, enrollmentId)
                val body = response.body()
                if (response.isSuccessful && body != null && body.success && body.data != null) {
                    learningDetail = body.data
                } else {
                    detailError = body?.message?.ifBlank { null } ?: "Unable to load learning roadmap."
                }
            } catch (e: Exception) {
                Log.e("MyLearningsVM", "Failed to load detail enrollment=$enrollmentId", e)
                detailError = "Unable to connect to the server. Please try again."
            } finally {
                isDetailLoading = false
            }
        }
    }

    fun startTopic(userId: Int, enrollmentId: Int, topicId: Int) {
        if (isSubmitting) return
        viewModelScope.launch {
            isSubmitting = true
            actionMessage = null
            try {
                val response = AuthApiClient.api.startTopic(
                    StartTopicRequest(userId, enrollmentId, topicId)
                )
                val body = response.body()
                if (response.isSuccessful && body != null && body.success) {
                    actionIsError = false
                    actionMessage = body.message.ifBlank { "Topic started." }
                    invalidateCache()
                    loadLearningDetail(userId, enrollmentId, force = true)
                } else {
                    actionIsError = true
                    actionMessage = body?.message?.ifBlank { null } ?: "Could not start topic."
                }
            } catch (e: Exception) {
                Log.e("MyLearningsVM", "startTopic error", e)
                actionIsError = true
                actionMessage = "Network error while starting topic."
            } finally {
                isSubmitting = false
            }
        }
    }

    fun submitTopicCompletion(
        userId: Int,
        enrollmentId: Int,
        topicId: Int,
        note: String,
        onSuccess: () -> Unit = {}
    ) {
        if (isSubmitting) return
        viewModelScope.launch {
            isSubmitting = true
            actionMessage = null
            try {
                val response = AuthApiClient.api.submitTopicCompletion(
                    SubmitTopicCompletionRequest(
                        user_id = userId,
                        enrollment_id = enrollmentId,
                        topic_id = topicId,
                        note = note.trim()
                    )
                )
                val body = response.body()
                if (response.isSuccessful && body != null && body.success) {
                    actionIsError = false
                    actionMessage = body.message.ifBlank { "Sent for mentor approval." }
                    invalidateCache()
                    loadLearningDetail(userId, enrollmentId, force = true)
                    onSuccess()
                } else {
                    actionIsError = true
                    actionMessage = body?.message?.ifBlank { null } ?: "Could not submit completion request."
                }
            } catch (e: Exception) {
                Log.e("MyLearningsVM", "submitTopicCompletion error", e)
                actionIsError = true
                actionMessage = "Network error while submitting request."
            } finally {
                isSubmitting = false
            }
        }
    }

    fun loadMentorApprovals(mentorId: Int, status: String = "all") {
        if (mentorId <= 0) {
            approvalsError = "Invalid mentor session."
            return
        }
        viewModelScope.launch {
            isApprovalsLoading = true
            approvalsError = null
            try {
                val response = AuthApiClient.api.getMentorApprovals(mentorId, status)
                val body = response.body()
                if (response.isSuccessful && body != null && body.success) {
                    mentorApprovals = body.data
                    pendingApprovalsCount = body.data.count { it.status == "awaiting_approval" }
                } else {
                    approvalsError = body?.message?.ifBlank { null } ?: "Unable to load approval requests."
                }
            } catch (e: Exception) {
                Log.e("MyLearningsVM", "loadMentorApprovals error", e)
                approvalsError = "Unable to connect to the server."
            } finally {
                isApprovalsLoading = false
            }
        }
    }

    fun reviewTopicCompletion(
        mentorId: Int,
        progressId: Int,
        action: String,
        rejectionReason: String = "",
        onSuccess: () -> Unit = {}
    ) {
        if (isSubmitting) return
        viewModelScope.launch {
            isSubmitting = true
            actionMessage = null
            try {
                val response = AuthApiClient.api.reviewTopicCompletion(
                    ReviewTopicRequest(
                        mentor_id = mentorId,
                        progress_id = progressId,
                        action = action,
                        rejection_reason = rejectionReason.trim()
                    )
                )
                val body = response.body()
                if (response.isSuccessful && body != null && body.success) {
                    actionIsError = false
                    actionMessage = body.message.ifBlank { "Review saved." }
                    invalidateCache()
                    loadMentorApprovals(mentorId, status = "all")
                    onSuccess()
                } else {
                    actionIsError = true
                    actionMessage = body?.message?.ifBlank { null } ?: "Failed to review request."
                }
            } catch (e: Exception) {
                Log.e("MyLearningsVM", "reviewTopicCompletion error", e)
                actionIsError = true
                actionMessage = "Network error while reviewing request."
            } finally {
                isSubmitting = false
            }
        }
    }

    fun clearActionMessage() {
        actionMessage = null
        actionIsError = false
    }

    fun invalidateCache() {
        lastLoadedAtMs = 0L
    }

    companion object {
        private const val CACHE_TTL_MS = 45_000L
    }
}
