package com.example.skillsharex.model

data class LoginResponse(
    val status: String,
    val message: String,
    val user: UserData? = null,
    val token: String? = null,
    val token_type: String? = null,
    val expires_in: Long? = null
)

data class UserData(
    val id: Int,
    val full_name: String,
    val role: String,
    val email: String,
    val profil_image: String
)
