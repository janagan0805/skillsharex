package com.example.skillsharex.model

import com.google.gson.annotations.SerializedName

data class RecentlyDeletedItem(
    @SerializedName("item_id") val itemId: Int,
    @SerializedName("item_type") val itemType: String, // "post" or "course"
    @SerializedName("course_type") val courseType: String? = null, // "enrolled" or "created"
    @SerializedName("title") val title: String = "",
    @SerializedName("content_preview") val contentPreview: String = "",
    @SerializedName("image_path") val imagePath: String? = null,
    @SerializedName("meta_label") val label: String = "",
    @SerializedName("deleted_at") val deletedAt: String = ""
)

data class RecentlyDeletedResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("message") val message: String? = null,
    @SerializedName("data") val data: List<RecentlyDeletedItem> = emptyList()
)

data class RecentlyDeletedActionRequest(
    @SerializedName("user_id") val userId: Int,
    @SerializedName("item_type") val itemType: String,
    @SerializedName("item_id") val itemId: Int,
    @SerializedName("course_type") val courseType: String? = null
)

data class DeleteMyCourseRequest(
    @SerializedName("user_id") val userId: Int,
    @SerializedName("course_id") val courseId: Int,
    @SerializedName("course_type") val courseType: String
)
