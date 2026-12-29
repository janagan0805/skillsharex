package com.example.skillsharex.utils

import android.content.Context
import android.content.SharedPreferences

class SessionManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("skillsharex_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_LOGGED_IN = "is_logged_in"
        private const val KEY_FIRST_LAUNCH = "is_first_launch"
        private const val KEY_USER_NAME = "user_name"

        private fun profileImageKey(userId: Int): String = "profile_image_user_$userId"
        private fun profileImageVersionKey(userId: Int): String = "profile_image_version_user_$userId"
        private fun lastNotifIdKey(userId: Int): String = "last_seen_notif_id_user_$userId"
    }

    /* ---------- AUTH ---------- */

    fun isLoggedIn(): Boolean {
        return prefs.getBoolean(KEY_LOGGED_IN, false)
    }

    fun setLoggedIn(value: Boolean) {
        prefs.edit().putBoolean(KEY_LOGGED_IN, value).apply()
    }

    fun logout() {
        SecureTokenStore.clearToken()
        val currentUserId = getUserId()
        val editor = prefs.edit()
        editor.remove(KEY_LOGGED_IN)
        editor.remove(KEY_USER_NAME)
        editor.remove("user_role")
        editor.remove("user_skills")
        editor.remove("user_id")
        editor.remove("profile_image_url")
        if (currentUserId > 0) {
            editor.remove(profileImageKey(currentUserId))
            editor.remove(profileImageVersionKey(currentUserId))
            editor.remove(lastNotifIdKey(currentUserId))
        }
        editor.apply()
    }

    /* ---------- USER ---------- */

    fun saveUserName(name: String) {
        prefs.edit().putString(KEY_USER_NAME, name).apply()
    }

    fun getUserName(): String {
        return prefs.getString(KEY_USER_NAME, "User") ?: "User"
    }

    /* ----------------role --------------------*/
    fun saveRole(role: String) {
        prefs.edit().putString("user_role", role).apply()
    }

    fun getRole(): String? {
        return prefs.getString("user_role", null)
    }

    /* ----------------skills -------------------*/
    fun saveSkills(skills: String) {
        prefs.edit().putString("user_skills", skills).apply()
    }

    fun getSkills(): String? {
        return prefs.getString("user_skills", null)
    }

    /* ---------- ONBOARDING ---------- */

    fun isFirstLaunch(): Boolean {
        return prefs.getBoolean(KEY_FIRST_LAUNCH, true)
    }

    fun setFirstLaunchDone() {
        prefs.edit().putBoolean(KEY_FIRST_LAUNCH, false).apply()
    }

    /* ---------- USER-SPECIFIC PROFILE IMAGE CACHE ---------- */

    fun saveProfileImageUrl(url: String?, userId: Int = getUserId()) {
        val editor = prefs.edit()
        val cleanUrl = url?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
        if (userId > 0) {
            if (cleanUrl != null) {
                editor.putString(profileImageKey(userId), cleanUrl)
            } else {
                editor.remove(profileImageKey(userId))
            }
        }
        // Keep legacy key clear so stale cross-user images are never reused
        editor.remove("profile_image_url")
        editor.apply()
    }

    fun getProfileImageUrl(userId: Int = getUserId()): String? {
        if (userId <= 0) return null
        return prefs.getString(profileImageKey(userId), null)
    }

    fun saveProfileImageVersion(version: Long, userId: Int = getUserId()) {
        if (userId <= 0) return
        prefs.edit().putLong(profileImageVersionKey(userId), version).apply()
    }

    fun getProfileImageVersion(userId: Int = getUserId()): Long {
        if (userId <= 0) return 0L
        return prefs.getLong(profileImageVersionKey(userId), 0L)
    }

    fun saveUserId(userId: Int) {
        prefs.edit().putInt("user_id", userId).apply()
    }

    fun getUserId(): Int {
        return prefs.getInt("user_id", 0)
    }

    /* ---------- APP PREFERENCES ---------- */

    fun saveDarkMode(enabled: Boolean) {
        prefs.edit().putBoolean("dark_mode_enabled", enabled).apply()
    }

    fun isDarkMode(): Boolean {
        return prefs.getBoolean("dark_mode_enabled", false)
    }

    fun saveNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("notifications_enabled", enabled).apply()
    }

    fun isNotificationsEnabled(): Boolean {
        return prefs.getBoolean("notifications_enabled", true)
    }

    fun getLastSeenNotificationId(userId: Int = getUserId()): Int {
        if (userId <= 0) return 0
        return prefs.getInt(lastNotifIdKey(userId), 0)
    }

    fun saveLastSeenNotificationId(notificationId: Int, userId: Int = getUserId()) {
        if (userId <= 0 || notificationId <= 0) return
        prefs.edit().putInt(lastNotifIdKey(userId), notificationId).apply()
    }
}
