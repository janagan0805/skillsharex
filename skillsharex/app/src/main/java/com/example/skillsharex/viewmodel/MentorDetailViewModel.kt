package com.example.skillsharex.viewmodel

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.skillsharex.model.CourseData
import com.example.skillsharex.model.MentorDetail
import com.example.skillsharex.network.AuthApiClient
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

class MentorDetailViewModel : ViewModel() {

    private data class CachedMentor(
        val mentor: MentorDetail,
        val courses: List<CourseData>,
        val cachedAtMs: Long
    )

    var mentor by mutableStateOf<MentorDetail?>(null)
        private set

    var mentorCourses by mutableStateOf<List<CourseData>>(emptyList())
        private set

    var isLoading by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    /**
     * Load all mentor related data in parallel with a per-mentor TTL cache.
     */
    fun loadMentorData(mentorId: Int, force: Boolean = false) {
        if (mentorId <= 0) {
            mentor = null
            mentorCourses = emptyList()
            errorMessage = "Invalid mentor ID."
            isLoading = false
            return
        }

        val cached = cache[mentorId]
        val now = System.currentTimeMillis()
        if (!force && cached != null && (now - cached.cachedAtMs) < CACHE_TTL_MS) {
            mentor = cached.mentor
            mentorCourses = cached.courses
            errorMessage = null
            isLoading = false
            return
        }

        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            if (mentor?.id != mentorId) {
                mentor = null
                mentorCourses = emptyList()
            }

            try {
                val (detailResult, coursesResult) = coroutineScope {
                    val detailDeferred = async {
                        runCatching { AuthApiClient.api.getMentorDetail(mentorId) }
                    }
                    val coursesDeferred = async {
                        runCatching { AuthApiClient.api.getMyCourses(mentorId) }
                    }
                    detailDeferred.await() to coursesDeferred.await()
                }

                var fetchedMentor: MentorDetail? = null
                detailResult.onSuccess { detailResponse ->
                    if (detailResponse.success) {
                        val data = detailResponse.data
                        if (data != null) {
                            fetchedMentor = data
                            mentor = data
                        } else {
                            errorMessage = "Mentor data is empty."
                        }
                    } else {
                        errorMessage = detailResponse.message.ifBlank { "Failed to get mentor details." }
                    }
                }.onFailure { e ->
                    Log.e("MentorDetailVM", "Failed to load mentor detail for id=$mentorId", e)
                    errorMessage = "Unable to load mentor details. Please check your connection."
                }

                val fetchedCourses = coursesResult.getOrNull()?.let { response ->
                    if (response.success) response.data.orEmpty() else emptyList()
                } ?: emptyList()

                val validMentor = fetchedMentor
                if (validMentor != null) {
                    mentorCourses = fetchedCourses
                    cache[mentorId] = CachedMentor(
                        mentor = validMentor,
                        courses = fetchedCourses,
                        cachedAtMs = System.currentTimeMillis()
                    )
                }
            } finally {
                isLoading = false
            }
        }
    }

    /**
     * Optional: clear state when leaving screen
     */
    fun clearState() {
        mentor = null
        mentorCourses = emptyList()
        errorMessage = null
        isLoading = false
    }

    companion object {
        private const val CACHE_TTL_MS = 60_000L
        private val cache = mutableMapOf<Int, CachedMentor>()
    }
}
