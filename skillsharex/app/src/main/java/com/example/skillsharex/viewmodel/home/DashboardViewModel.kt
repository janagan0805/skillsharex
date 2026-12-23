package com.example.skillsharex.viewmodel.home

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.skillsharex.model.CourseData
import com.example.skillsharex.model.EnrolledLearningCourse
import com.example.skillsharex.model.LearningActivityItem
import com.example.skillsharex.model.MentorData
import com.example.skillsharex.network.AuthApiClient
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

class DashboardViewModel : ViewModel() {

    var mentors by mutableStateOf<List<MentorData>>(emptyList())
        private set

    var recommendedMentors by mutableStateOf<List<MentorData>>(emptyList())
        private set

    var courses by mutableStateOf<List<CourseData>>(emptyList())
        private set

    // Single source of truth: populated strictly from api/learnings/get_my_learnings.php
    var continueLearningCourses by mutableStateOf<List<EnrolledLearningCourse>>(emptyList())
        private set

    var recentActivities by mutableStateOf<List<LearningActivityItem>>(emptyList())
        private set

    var isLearningsLoading by mutableStateOf(false)
        private set

    var learningsError by mutableStateOf<String?>(null)
        private set

    var displayUserName by mutableStateOf<String?>(null)
        private set

    var selectedCategory by mutableStateOf<String?>(null)
        private set

    var isFilteringCourses by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    val activeCourses: List<CourseData>
        get() = courses.filter {
            it.status.equals("active", ignoreCase = true)
        }

    var isLoading by mutableStateOf(false)
        private set

    private var hasLoadedOnce = false
    private var lastLoadedAtMs = 0L
    private var lastLoadedCategory: String? = null
    private var lastLoadedUserId = -1

    fun syncUserName(fallbackName: String?) {
        val clean = fallbackName?.trim()?.takeIf { it.isNotEmpty() && !it.equals("User", ignoreCase = true) }
        if (clean != null) {
            displayUserName = clean
        }
    }

    fun loadDashboardData(force: Boolean = false, userId: Int = -1) {
        val accountSwitched = userId != lastLoadedUserId && userId > 0
        if (accountSwitched) {
            // Strictly clear previous user's private dashboard state on account switch
            continueLearningCourses = emptyList()
            recentActivities = emptyList()
            recommendedMentors = emptyList()
            courses = emptyList()
            learningsError = null
            displayUserName = null
            lastLoadedAtMs = 0L
        }

        if (isLoading && !accountSwitched) return
        val now = System.currentTimeMillis()
        val cacheFresh = hasLoadedOnce &&
            !accountSwitched &&
            (now - lastLoadedAtMs) < CACHE_TTL_MS &&
            lastLoadedCategory == selectedCategory
        if (cacheFresh && !force) return

        viewModelScope.launch {
            isLoading = true
            isLearningsLoading = userId > 0
            errorMessage = null
            learningsError = null
            try {
                val categorySnapshot = selectedCategory
                val excludeOwnerId = userId.takeIf { it > 0 }
                val (mentorsResult, coursesResult, learningsResult, recResult, profileResult) = coroutineScope {
                    val mentorsDeferred = async {
                        runCatching { AuthApiClient.api.getTopMentors(excludeOwnerId) }
                    }
                    val coursesDeferred = async {
                        runCatching { AuthApiClient.api.getAvailableCourses(categorySnapshot, excludeOwnerId) }
                    }
                    val learningsDeferred = if (userId > 0) {
                        async { runCatching { AuthApiClient.api.getMyLearnings(userId) } }
                    } else null
                    val recDeferred = if (userId > 0) {
                        async { runCatching { AuthApiClient.api.getRecommendedMentors(userId) } }
                    } else null
                    val profileDeferred = if (userId > 0 && displayUserName.isNullOrBlank()) {
                        async { runCatching { AuthApiClient.api.getProfile(userId) } }
                    } else null

                    DashboardResults(
                        mentorsResult = mentorsDeferred.await(),
                        coursesResult = coursesDeferred.await(),
                        learningsResult = learningsDeferred?.await(),
                        recommendedResult = recDeferred?.await(),
                        profileResult = profileDeferred?.await()
                    )
                }

                var anySuccess = false

                mentorsResult.onSuccess { response ->
                    if (response.success) {
                        mentors = response.data.orEmpty()
                            .filter { userId <= 0 || it.id.toIntOrNull() != userId }
                        anySuccess = true
                    } else if (mentors.isEmpty()) {
                        errorMessage = response.message.ifBlank { "Unable to load mentors." }
                    }
                }.onFailure { e ->
                    Log.e("DashboardVM", "Top mentors load failed", e)
                }

                coursesResult.onSuccess { response ->
                    if (response.success) {
                        courses = response.data.orEmpty()
                        anySuccess = true
                    } else if (courses.isEmpty()) {
                        errorMessage = response.message.ifBlank { "Unable to load courses." }
                    }
                }.onFailure { e ->
                    Log.e("DashboardVM", "Available courses load failed", e)
                }

                if (userId > 0 && learningsResult != null) {
                    learningsResult.onSuccess { response ->
                        val body = response.body()
                        if (response.isSuccessful && body != null && body.success) {
                            continueLearningCourses = sortAndDedupeLearnings(body.courses)
                            recentActivities = body.recent_activities.take(5)
                            lastLoadedUserId = userId
                            anySuccess = true
                        } else if (continueLearningCourses.isEmpty()) {
                            learningsError = body?.message?.ifBlank { null }
                                ?: "Unable to load your learning progress."
                        }
                    }.onFailure { e ->
                        Log.e("DashboardVM", "Continue Learning load failed for user=$userId", e)
                        if (continueLearningCourses.isEmpty()) {
                            learningsError = "Unable to load your learning progress. Please retry."
                        }
                    }
                }

                recResult?.onSuccess { response ->
                    if (response.success) {
                        // Never recommend the logged-in user as their own mentor
                        recommendedMentors = response.data.orEmpty()
                            .filter { it.id.toIntOrNull() != userId }
                    }
                }

                profileResult?.onSuccess { response ->
                    val name = response.body()?.data?.name?.trim()
                    if (response.isSuccessful && !name.isNullOrEmpty()) {
                        displayUserName = name
                    }
                }

                if (anySuccess) {
                    hasLoadedOnce = true
                    lastLoadedAtMs = System.currentTimeMillis()
                    lastLoadedCategory = categorySnapshot
                } else if (mentors.isEmpty() && courses.isEmpty()) {
                    errorMessage = "Unable to connect to the server. Please check your connection and try again."
                }
            } catch (e: Exception) {
                Log.e("DashboardVM", "Dashboard load failed", e)
                if (mentors.isEmpty() && courses.isEmpty()) {
                    errorMessage = "Unable to load dashboard. Please try again."
                }
            } finally {
                isLoading = false
                isLearningsLoading = false
            }
        }
    }

    fun loadContinueLearning(userId: Int, force: Boolean = true) {
        if (userId <= 0) {
            continueLearningCourses = emptyList()
            recentActivities = emptyList()
            learningsError = null
            return
        }
        if (isLearningsLoading && !force) return

        viewModelScope.launch {
            isLearningsLoading = true
            learningsError = null
            try {
                val response = AuthApiClient.api.getMyLearnings(userId)
                val body = response.body()
                if (response.isSuccessful && body != null && body.success) {
                    continueLearningCourses = sortAndDedupeLearnings(body.courses)
                    recentActivities = body.recent_activities.take(5)
                    lastLoadedUserId = userId
                } else {
                    learningsError = body?.message?.ifBlank { null }
                        ?: "Unable to load your learning progress."
                }
            } catch (e: Exception) {
                Log.e("DashboardVM", "Retry Continue Learning failed for user=$userId", e)
                learningsError = "Unable to connect to the server. Please retry."
            } finally {
                isLearningsLoading = false
            }
        }
    }

    private fun sortAndDedupeLearnings(raw: List<EnrolledLearningCourse>): List<EnrolledLearningCourse> {
        return raw
            .distinctBy { it.enrollment_id }
            .sortedWith(
                compareBy<EnrolledLearningCourse>(
                    { if (it.learning_status.equals("Completed", ignoreCase = true)) 1 else 0 },
                    { if (it.awaiting_topics > 0) 0 else 1 },
                    { -it.progress_percentage }
                )
            )
            .take(5)
    }

    fun selectCategory(category: String?, userId: Int = lastLoadedUserId) {
        val next = category?.trim()?.takeIf { it.isNotEmpty() }
        if (next == selectedCategory) return

        selectedCategory = next
        val excludeOwnerId = userId.takeIf { it > 0 }
        viewModelScope.launch {
            isFilteringCourses = true
            errorMessage = null
            try {
                val response = AuthApiClient.api.getAvailableCourses(next, excludeOwnerId)
                if (response.success) {
                    courses = response.data.orEmpty()
                    lastLoadedCategory = next
                    lastLoadedAtMs = System.currentTimeMillis()
                    hasLoadedOnce = true
                } else {
                    courses = emptyList()
                    errorMessage = response.message.ifBlank { "Unable to filter courses." }
                }
            } catch (e: Exception) {
                Log.e("DashboardVM", "Category filter failed for $next", e)
                errorMessage = "Unable to load courses for ${next ?: "All"}. Please try again."
            } finally {
                isFilteringCourses = false
            }
        }
    }

    fun clearCategoryFilter(userId: Int = lastLoadedUserId) {
        selectCategory(null, userId)
    }

    private data class DashboardResults(
        val mentorsResult: Result<com.example.skillsharex.model.ApiResponse<List<MentorData>>>,
        val coursesResult: Result<com.example.skillsharex.model.ApiResponse<List<CourseData>>>,
        val learningsResult: Result<retrofit2.Response<com.example.skillsharex.model.MyLearningsResponse>>?,
        val recommendedResult: Result<com.example.skillsharex.model.ApiResponse<List<MentorData>>>?,
        val profileResult: Result<retrofit2.Response<com.example.skillsharex.model.ApiResponse<com.example.skillsharex.model.ProfileData>>>?
    )

    companion object {
        private const val CACHE_TTL_MS = 60_000L
    }
}
