package com.example.skillsharex.model

import com.google.gson.annotations.SerializedName

data class MentorDetail(
    @SerializedName("id")
    val id: Int = 0,

    @SerializedName("name")
    val name: String? = null,

    @SerializedName("skill")
    val skill: String? = null,

    @SerializedName("phone")
    val phone: String? = null,

    @SerializedName("rating")
    val rating: Double? = 0.0,

    @SerializedName("ratingCount")
    val ratingCount: Int? = 0,

    @SerializedName("bio")
    val bio: String? = null,

    @SerializedName("experienceYears")
    val experienceYears: Int? = 0,

    @SerializedName("expertiseList")
    val expertiseList: List<String>? = emptyList(),

    @SerializedName("image")
    val image: String? = null,

    @SerializedName("status")
    val status: String? = "offline"
)
