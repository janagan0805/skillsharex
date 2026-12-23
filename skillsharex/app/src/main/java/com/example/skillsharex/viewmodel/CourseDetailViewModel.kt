package com.example.skillsharex.viewmodel

import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.skillsharex.model.AddReviewRequest
import com.example.skillsharex.model.CourseDetailData
import com.example.skillsharex.model.EnrollCourseRequest
import com.example.skillsharex.model.ReviewItem
import com.example.skillsharex.network.AuthApiClient
import kotlinx.coroutines.launch

class CourseDetailViewModel : ViewModel() {

    var courseDetail by mutableStateOf<CourseDetailData?>(null)
        private set

    var isLoading by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    var isEnrolled by mutableStateOf(false)
        private set

    var isEnrolling by mutableStateOf(false)
        private set

    var mentorReviews by mutableStateOf<List<ReviewItem>>(emptyList())
        private set

    var isSubmittingReview by mutableStateOf(false)
        private set

    fun loadCourseDetail(courseId: Int, userId: Int = 0) {
        if (courseId <= 0) {
            errorMessage = "Invalid course ID."
            courseDetail = null
            return
        }

        viewModelScope.launch {
            isLoading = true
            errorMessage = null

            try {
                val response = AuthApiClient.api.getCourseDetail(courseId)

                if (response.success) {
                    val data = response.data
                    courseDetail = data

                    // Load enrollment state independently
                    if (userId > 0) {
                        try {
                            val enrollRes = AuthApiClient.api.checkEnrollment(userId, courseId)
                            isEnrolled = enrollRes.isSuccessful && enrollRes.body()?.enrolled == true
                        } catch (_: Exception) {
                            isEnrolled = false
                        }
                    }

                    // Load real mentor reviews independently
                    val mentorId = data.mentor.id
                    if (mentorId > 0) {
                        loadMentorExtras(mentorId)
                    }
                } else {
                    errorMessage = response.message.ifBlank { "Course not found." }
                    courseDetail = null
                }
            } catch (e: Exception) {
                Log.e("CourseDetailVM", "Failed to load course detail", e)
                errorMessage = "Unable to load course details. Please check your connection."
                courseDetail = null
            } finally {
                isLoading = false
            }
        }
    }

    private fun loadMentorExtras(mentorId: Int) {
        viewModelScope.launch {
            try {
                val revRes = AuthApiClient.api.getReviews(mentorId)
                if (revRes.isSuccessful && revRes.body()?.success == true) {
                    mentorReviews = revRes.body()?.data.orEmpty()
                }
            } catch (_: Exception) {
            }
        }
    }

    fun enrollInCourse(
        context: Context,
        userId: Int,
        courseId: Int,
        onSuccess: () -> Unit = {}
    ) {
        if (userId <= 0) {
            Toast.makeText(context, "Please log in to enroll.", Toast.LENGTH_SHORT).show()
            return
        }
        if (isEnrolling) return

        viewModelScope.launch {
            isEnrolling = true
            try {
                val res = AuthApiClient.api.enrollCourse(
                    EnrollCourseRequest(user_id = userId, course_id = courseId)
                )
                val body = res.body()
                if (res.isSuccessful && body?.success == true) {
                    isEnrolled = true
                    Toast.makeText(
                        context,
                        body.message.ifBlank { "Enrolled successfully!" },
                        Toast.LENGTH_LONG
                    ).show()
                    onSuccess()
                } else {
                    val msg = body?.message?.takeIf { it.isNotBlank() }
                        ?: "Could not complete enrollment."
                    if (msg.contains("already enrolled", ignoreCase = true)) {
                        isEnrolled = true
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Log.e("CourseDetailVM", "Enrollment failed", e)
                Toast.makeText(context, "Network error while enrolling.", Toast.LENGTH_SHORT).show()
            } finally {
                isEnrolling = false
            }
        }
    }

    fun submitReview(
        context: Context,
        reviewerId: Int,
        mentorId: Int,
        rating: Float,
        comment: String,
        onSuccess: () -> Unit = {}
    ) {
        if (reviewerId <= 0) {
            Toast.makeText(context, "Please log in to submit a review.", Toast.LENGTH_SHORT).show()
            return
        }
        if (comment.isBlank()) {
            Toast.makeText(context, "Please write a short review.", Toast.LENGTH_SHORT).show()
            return
        }

        viewModelScope.launch {
            isSubmittingReview = true
            try {
                val res = AuthApiClient.api.addReview(
                    AddReviewRequest(
                        mentor_id = mentorId,
                        reviewer_id = reviewerId,
                        course_id = courseDetail?.id,
                        rating = rating,
                        comment = comment.trim()
                    )
                )
                val body = res.body()
                if (res.isSuccessful && body?.success == true) {
                    Toast.makeText(context, body.message.ifBlank { "Review submitted!" }, Toast.LENGTH_SHORT).show()
                    loadMentorExtras(mentorId)
                    onSuccess()
                } else {
                    Toast.makeText(
                        context,
                        body?.message?.takeIf { it.isNotBlank() } ?: "Could not submit review.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } catch (_: Exception) {
                Toast.makeText(context, "Network error submitting review.", Toast.LENGTH_SHORT).show()
            } finally {
                isSubmittingReview = false
            }
        }
    }

    fun clearState() {
        courseDetail = null
        errorMessage = null
        isLoading = false
        isEnrolled = false
        mentorReviews = emptyList()
    }
}
