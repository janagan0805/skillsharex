package com.example.skillsharex.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import coil.memory.MemoryCache
import com.example.skillsharex.model.AddReviewRequest
import com.example.skillsharex.model.ApiResponse
import com.example.skillsharex.model.LearnerSkillProgressItem
import com.example.skillsharex.model.ReviewItem
import com.example.skillsharex.model.UpdateProfileRequest
import com.example.skillsharex.network.AuthApiClient
import com.example.skillsharex.utils.SessionManager
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

class ProfileViewModel : ViewModel() {

    private var sessionManager: SessionManager? = null
    private var loadedUserId: Int = 0
    private val gson = Gson()

    fun initSession(context: Context) {
        val manager = sessionManager ?: SessionManager(context.applicationContext).also {
            sessionManager = it
        }
        val currentUserId = manager.getUserId()
        if (currentUserId != loadedUserId) {
            loadedUserId = currentUserId
            name.value = ""
            email.value = ""
            phone.value = ""
            role.value = ""
            skills.clear()
            interests.clear()
            learnerSkills.clear()
            reviews.clear()
            reviewsGiven.clear()
            rating.doubleValue = 0.0
            ratingCount.intValue = 0
            errorMessage.value = null
            profileImagePath.value = manager.getProfileImageUrl(currentUserId)
            imageReloadKey.longValue = manager.getProfileImageVersion(currentUserId)
        } else if (currentUserId > 0) {
            val persistedPath = manager.getProfileImageUrl(currentUserId)
            val persistedVersion = manager.getProfileImageVersion(currentUserId)
            if (persistedVersion > imageReloadKey.longValue || profileImagePath.value.isNullOrBlank()) {
                profileImagePath.value = persistedPath
                imageReloadKey.longValue = persistedVersion
            }
        }
    }

    fun getCurrentUserId(): Int = sessionManager?.getUserId() ?: 0

    // ---------------- STATE ----------------

    val name = mutableStateOf("")
    val email = mutableStateOf("")
    val phone = mutableStateOf("")
    val role = mutableStateOf("")

    val skills = mutableStateListOf<String>()
    val interests = mutableStateListOf<String>()

    val rating = mutableDoubleStateOf(0.0)
    val ratingCount = mutableIntStateOf(0)

    val reviews = mutableStateListOf<ReviewItem>() // Strictly reviews RECEIVED by this user
    val reviewsGiven = mutableStateListOf<ReviewItem>() // Strictly reviews WRITTEN by this user
    val learnerSkills = mutableStateListOf<LearnerSkillProgressItem>()

    val isLoading = mutableStateOf(false)
    val isUploading = mutableStateOf(false)
    val isReviewsLoading = mutableStateOf(false)
    val isLearnerSkillsLoading = mutableStateOf(false)
    val errorMessage = mutableStateOf<String?>(null)

    val imageReloadKey = mutableLongStateOf(0L)
    val profileImagePath = mutableStateOf<String?>(null)

    // ---------------- FETCH VERIFIED LEARNER SKILLS ----------------

    fun fetchLearnerSkills() {
        val manager = sessionManager ?: return
        val userId = manager.getUserId()
        if (userId <= 0) return

        viewModelScope.launch {
            isLearnerSkillsLoading.value = true
            try {
                val response = AuthApiClient.api.getLearnerSkills(userId)
                val body = response.body()
                if (response.isSuccessful && body != null && body.success) {
                    learnerSkills.clear()
                    learnerSkills.addAll(body.data)
                }
            } catch (e: Exception) {
                Log.e("ProfileViewModel", "Failed to load learner skills", e)
            } finally {
                isLearnerSkillsLoading.value = false
            }
        }
    }

    // ---------------- FETCH PROFILE ----------------

    fun fetchProfile() {
        val manager = sessionManager ?: return
        val userId = manager.getUserId()
        if (userId <= 0) {
            errorMessage.value = "User session not found. Please log in again."
            return
        }

        viewModelScope.launch {
            isLoading.value = true
            errorMessage.value = null

            try {
                val response = AuthApiClient.api.getProfile(userId)

                if (!response.isSuccessful) {
                    errorMessage.value = parseErrorMessage(response.errorBody()?.string())
                        ?: "Failed to load profile"
                    return@launch
                }

                val body = response.body()
                if (body == null || !body.success || body.data == null) {
                    errorMessage.value = body?.message?.takeIf { it.isNotBlank() }
                        ?: "Invalid profile data"
                    return@launch
                }

                val data = body.data
                name.value = data.name
                email.value = data.email.orEmpty()
                phone.value = data.phone.orEmpty()
                role.value = data.role
                rating.doubleValue = data.rating ?: 0.0
                ratingCount.intValue = data.rating_count ?: 0

                data.notifications_enabled?.let {
                    manager.saveNotificationsEnabled(it)
                }

                skills.clear()
                data.skills?.let { skills.addAll(it) }

                interests.clear()
                data.interests?.let { interests.addAll(it) }

                val cleanPath = data.profile_image
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }

                val previousPath = manager.getProfileImageUrl(userId)
                profileImagePath.value = cleanPath
                manager.saveProfileImageUrl(cleanPath, userId)

                if (cleanPath != previousPath) {
                    val nextVersion = System.currentTimeMillis()
                    imageReloadKey.longValue = nextVersion
                    manager.saveProfileImageVersion(nextVersion, userId)
                } else {
                    imageReloadKey.longValue = manager.getProfileImageVersion(userId)
                }

            } catch (e: Exception) {
                Log.e("ProfileViewModel", "Failed to fetch profile for user=$userId", e)
                errorMessage.value = "Network error while loading profile"
            } finally {
                isLoading.value = false
            }
        }
    }

    // ---------------- FETCH & SUBMIT REVIEWS ----------------

    fun fetchReviews() {
        val userId = sessionManager?.getUserId() ?: return
        if (userId <= 0) return

        viewModelScope.launch {
            isReviewsLoading.value = true
            try {
                val response = AuthApiClient.api.getReviews(userId)
                val body = response.body()
                if (response.isSuccessful && body?.success == true) {
                    reviews.clear()
                    reviews.addAll(body.received ?: body.data.orEmpty())
                    reviewsGiven.clear()
                    reviewsGiven.addAll(body.given.orEmpty())
                }
            } catch (e: Exception) {
                Log.e("ProfileViewModel", "Failed to load reviews", e)
            } finally {
                isReviewsLoading.value = false
            }
        }
    }

    fun submitReview(
        context: Context,
        mentorId: Int,
        sessionId: Int?,
        ratingValue: Float,
        comment: String,
        onSuccess: () -> Unit = {}
    ) {
        val reviewerId = sessionManager?.getUserId() ?: return
        if (reviewerId <= 0) return

        viewModelScope.launch {
            try {
                val response = AuthApiClient.api.addReview(
                    AddReviewRequest(
                        mentor_id = mentorId,
                        reviewer_id = reviewerId,
                        session_id = sessionId,
                        rating = ratingValue,
                        comment = comment.trim()
                    )
                )
                val body = response.body()
                if (response.isSuccessful && body?.success == true) {
                    Toast.makeText(context, body.message.ifBlank { "Review submitted" }, Toast.LENGTH_SHORT).show()
                    fetchReviews()
                    fetchProfile()
                    onSuccess()
                } else {
                    val msg = body?.message?.takeIf { it.isNotBlank() } ?: "Failed to submit review"
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Network error while submitting review", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // ---------------- UPLOAD IMAGE ----------------

    @OptIn(ExperimentalCoilApi::class)
    fun uploadProfileImage(
        context: Context,
        imageUri: Uri,
        onSuccess: () -> Unit = {}
    ) {
        val manager = sessionManager ?: SessionManager(context.applicationContext).also {
            sessionManager = it
        }
        val userId = manager.getUserId()
        if (userId <= 0) {
            val msg = "User not logged in. Please log in again."
            errorMessage.value = msg
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            return
        }

        if (isUploading.value) return

        viewModelScope.launch {
            isUploading.value = true
            errorMessage.value = null

            val oldPath = profileImagePath.value
            val oldVersion = imageReloadKey.longValue

            try {
                val (bytes, mimeType) = withContext(Dispatchers.IO) {
                    val detectedMime = context.contentResolver.getType(imageUri)
                        ?.takeIf { it.startsWith("image/") }
                        ?: "image/jpeg"

                    val fileBytes = context.contentResolver.openInputStream(imageUri)?.use { stream ->
                        stream.readBytes()
                    } ?: throw IllegalStateException("Unable to read the selected image.")

                    Pair(fileBytes, detectedMime)
                }

                if (bytes.isEmpty()) {
                    val msg = "Selected image file is empty."
                    errorMessage.value = msg
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    return@launch
                }

                if (bytes.size > MAX_IMAGE_BYTES) {
                    val msg = "Image is too large. Please select an image under 10 MB."
                    errorMessage.value = msg
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    return@launch
                }

                val extension = when (mimeType) {
                    "image/png" -> "png"
                    "image/webp" -> "webp"
                    "image/gif" -> "gif"
                    else -> "jpg"
                }

                val requestBody = bytes.toRequestBody(mimeType.toMediaType())
                val imagePart = MultipartBody.Part.createFormData(
                    "image",
                    "profile_${userId}_${System.currentTimeMillis()}.$extension",
                    requestBody
                )
                val userIdBody = userId.toString()
                    .toRequestBody("text/plain".toMediaType())

                val response = AuthApiClient.api.uploadProfileImage(
                    image = imagePart,
                    userId = userIdBody
                )

                if (!response.isSuccessful) {
                    val serverMsg = parseErrorMessage(response.errorBody()?.string())
                        ?: "Upload failed (HTTP ${response.code()})"
                    errorMessage.value = serverMsg
                    Toast.makeText(context, serverMsg, Toast.LENGTH_LONG).show()
                    return@launch
                }

                val body = response.body()
                val newImagePath = body?.data?.image_url?.trim()
                if (body == null || !body.success || newImagePath.isNullOrEmpty()) {
                    val serverMsg = body?.message?.takeIf { it.isNotBlank() }
                        ?: "Upload failed. Please try again."
                    errorMessage.value = serverMsg
                    Toast.makeText(context, serverMsg, Toast.LENGTH_LONG).show()
                    return@launch
                }

                val loader = context.applicationContext.imageLoader
                if (!oldPath.isNullOrBlank()) {
                    val oldCacheKey = profileImageCacheKey(userId, oldPath, oldVersion)
                    loader.memoryCache?.remove(MemoryCache.Key(oldCacheKey))
                    loader.diskCache?.remove(oldCacheKey)
                }

                val newVersion = System.currentTimeMillis()
                manager.saveProfileImageUrl(newImagePath, userId)
                manager.saveProfileImageVersion(newVersion, userId)

                profileImagePath.value = newImagePath
                imageReloadKey.longValue = newVersion

                Toast.makeText(context, "Profile photo updated", Toast.LENGTH_SHORT).show()
                onSuccess()

            } catch (e: Exception) {
                Log.e("ProfileViewModel", "Profile image upload error for user=$userId", e)
                val msg = e.message?.takeIf { it.isNotBlank() }?.let {
                    if (it.contains("Unable to read", ignoreCase = true)) it
                    else "Upload error. Please check your connection and try again."
                } ?: "Upload error. Please check your connection and try again."
                errorMessage.value = msg
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            } finally {
                isUploading.value = false
            }
        }
    }

    fun saveProfileChanges(context: Context, onSuccess: () -> Unit) {
        val manager = sessionManager ?: return
        val userId = manager.getUserId()
        if (userId <= 0) {
            errorMessage.value = "User session not found. Please log in again."
            return
        }

        val cleanName = name.value.trim()
        val cleanPhone = phone.value.trim()
        if (cleanName.isEmpty()) {
            errorMessage.value = "Full name is required"
            return
        }
        if (cleanPhone.isNotEmpty() && cleanPhone.length < 10) {
            errorMessage.value = "Enter a valid phone number"
            return
        }

        viewModelScope.launch {
            isLoading.value = true
            errorMessage.value = null

            try {
                val response = AuthApiClient.api.updateProfile(
                    UpdateProfileRequest(
                        user_id = userId,
                        full_name = cleanName,
                        role = role.value,
                        skills = skills.toList(),
                        phone = cleanPhone,
                        interests = interests.toList()
                    )
                )

                if (response.status != "success") {
                    val msg = response.message.takeIf { it.isNotBlank() }
                        ?: "Failed to update profile"
                    errorMessage.value = msg
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    return@launch
                }

                Toast.makeText(context, response.message, Toast.LENGTH_SHORT).show()
                manager.saveUserName(cleanName)
                manager.saveSkills(skills.joinToString(","))

                fetchProfile()
                onSuccess()

            } catch (e: Exception) {
                Log.e("ProfileViewModel", "Failed to save profile changes", e)
                errorMessage.value = "Network error while saving profile"
            } finally {
                isLoading.value = false
            }
        }
    }

    private fun parseErrorMessage(errorBody: String?): String? {
        if (errorBody.isNullOrBlank()) return null
        return try {
            val parsed = gson.fromJson(errorBody, ApiResponse::class.java)
            parsed?.message?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val MAX_IMAGE_BYTES = 10 * 1024 * 1024

        fun profileImageCacheKey(userId: Int, path: String, version: Long): String {
            return "profile_image_user_${userId}_${path.trim().trimStart('/')}_v$version"
        }
    }
}
