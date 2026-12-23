package com.example.skillsharex.model

import com.google.gson.annotations.SerializedName

data class SubscriptionPlan(
    val id: String,
    val name: String,
    val price: String,
    val duration: String, // e.g., "Monthly", "Yearly"
    val features: List<String>
)

data class SubscriptionResponse(
    val success: Boolean,
    val message: String,
    @SerializedName("is_subscribed")
    val isSubscribed: Boolean,
    @SerializedName("plan_details")
    val planDetails: SubscriptionPlan?
)
