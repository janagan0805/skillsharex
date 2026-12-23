package com.example.skillsharex.viewmodel

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.skillsharex.model.MentorData
import com.example.skillsharex.network.AuthApiClient
import kotlinx.coroutines.launch

class MentorListViewModel : ViewModel() {

    var mentors by mutableStateOf<List<MentorData>>(emptyList())
        private set

    var allSkills by mutableStateOf<List<String>>(emptyList())
        private set

    var selectedSkill by mutableStateOf<String?>(null)
        private set

    var sortOption by mutableStateOf("rating") // "rating" | "online" | "reviews"
        private set

    var isLoading by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    private var hasLoadedOnce = false
    private var lastLoadedAtMs = 0L
    private var lastLoadedUserId = -1

    /**
     * Fetch top mentors from backend (excluding logged-in user)
     */
    fun loadMentors(userId: Int = lastLoadedUserId) {
        if (isLoading) return
        val excludeId = userId.takeIf { it > 0 }

        viewModelScope.launch {
            isLoading = true
            errorMessage = null

            try {
                val response = AuthApiClient.api.getTopMentors(excludeId)
                if (response.success) {
                    mentors = response.data.orEmpty()
                        .distinctBy { it.id }
                        .filter { excludeId == null || it.id.toIntOrNull() != excludeId }
                    hasLoadedOnce = true
                    lastLoadedAtMs = System.currentTimeMillis()
                    if (userId > 0) lastLoadedUserId = userId
                } else if (mentors.isEmpty()) {
                    errorMessage = response.message.ifBlank { "Unable to load mentors" }
                }
            } catch (e: Exception) {
                Log.e("MentorListVM", "Failed to load top mentors", e)
                if (mentors.isEmpty()) {
                    errorMessage = "Unable to load mentors. Please check your connection."
                }
            } finally {
                isLoading = false
            }
        }
    }

    /**
     * Fetch all eligible mentors (excluding logged-in user) with optional skill filter & sorting.
     */
    fun loadMentorsList(
        force: Boolean = false,
        userId: Int = lastLoadedUserId,
        skill: String? = selectedSkill,
        sort: String = sortOption
    ) {
        val accountSwitched = userId > 0 && userId != lastLoadedUserId
        if (accountSwitched) {
            mentors = emptyList()
            allSkills = emptyList()
            lastLoadedAtMs = 0L
        }

        if (isLoading && !accountSwitched) return
        val cacheFresh = hasLoadedOnce &&
            !accountSwitched &&
            skill == selectedSkill &&
            sort == sortOption &&
            (System.currentTimeMillis() - lastLoadedAtMs) < CACHE_TTL_MS
        if (cacheFresh && !force) return

        val excludeId = userId.takeIf { it > 0 }

        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            selectedSkill = skill
            sortOption = sort

            try {
                val response = AuthApiClient.api.getMentorsList(
                    userId = excludeId,
                    skill = skill?.takeIf { it.isNotBlank() },
                    sort = sort
                )

                if (response.success) {
                    // Defense-in-depth self-exclusion on Android in addition to backend filtering
                    val cleanList = response.data.orEmpty()
                        .distinctBy { it.id }
                        .filter { excludeId == null || it.id.toIntOrNull() != excludeId }

                    mentors = cleanList
                    if (skill.isNullOrBlank()) {
                        allSkills = cleanList
                            .flatMap { it.skill }
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .distinctBy { it.lowercase() }
                            .sorted()
                    }
                    hasLoadedOnce = true
                    lastLoadedAtMs = System.currentTimeMillis()
                    if (userId > 0) lastLoadedUserId = userId
                } else {
                    errorMessage = if (mentors.isEmpty()) {
                        response.message.ifBlank { "Unable to load mentors" }
                    } else {
                        response.message.ifBlank { "Failed to refresh mentors" }
                    }
                }
            } catch (e: Exception) {
                Log.e("MentorListVM", "Failed to load mentors list", e)
                errorMessage = "Unable to load mentors. Please check your connection."
            } finally {
                isLoading = false
            }
        }
    }

    fun selectSkill(skill: String?, userId: Int = lastLoadedUserId) {
        val next = skill?.trim()?.takeIf { it.isNotEmpty() }
        val resolved = if (selectedSkill.equals(next, ignoreCase = true)) null else next
        loadMentorsList(force = true, userId = userId, skill = resolved, sort = sortOption)
    }

    fun selectSort(sort: String, userId: Int = lastLoadedUserId) {
        if (sort == sortOption) return
        loadMentorsList(force = true, userId = userId, skill = selectedSkill, sort = sort)
    }

    fun clearFilters(userId: Int = lastLoadedUserId) {
        loadMentorsList(force = true, userId = userId, skill = null, sort = "rating")
    }

    fun clearState() {
        mentors = emptyList()
        allSkills = emptyList()
        selectedSkill = null
        sortOption = "rating"
        errorMessage = null
        isLoading = false
        hasLoadedOnce = false
        lastLoadedAtMs = 0L
        lastLoadedUserId = -1
    }

    companion object {
        private const val CACHE_TTL_MS = 60_000L
    }
}
