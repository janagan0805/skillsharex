package com.example.skillsharex.network

import com.example.skillsharex.data.model.SessionDetailResponse
import com.example.skillsharex.data.model.SessionListResponse
import com.example.skillsharex.data.model.UploadImageData
import com.example.skillsharex.model.LoginResponse
import com.example.skillsharex.model.*
import com.example.skillsharex.model.chatbot.ChatbotRequest
import com.example.skillsharex.model.chatbot.ChatbotResponse
import com.example.skillsharex.model.community.CommentRequest
import com.example.skillsharex.model.community.CommentResponse
import com.example.skillsharex.model.community.CommunityFeedResponse
import com.example.skillsharex.model.community.CommunityScreenResponse
import com.example.skillsharex.model.community.GenericResponse
import com.example.skillsharex.model.community.HiddenPostsResponse
import com.example.skillsharex.model.community.LikeRequest
import com.example.skillsharex.model.community.LikeResponse
import com.example.skillsharex.model.community.PostActionRequest
import com.example.skillsharex.model.community.PostDetailResponse
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.POST
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Multipart
import retrofit2.http.Part
import retrofit2.http.Query
import retrofit2.http.GET

interface AuthApi {


    // This is authentication part -------------------------------------------

    @FormUrlEncoded
    @POST("api/auth/login.php")
    suspend fun login(
        @Field("email") email: String,
        @Field("password") password: String
    ): LoginResponse

    @FormUrlEncoded
    @POST("api/auth/register.php")
    suspend fun register(
        @Field("full_name") name: String,
        @Field("email") email: String,
        @Field("password") password: String,
        @Field("phone") phone: String
    ): Response<SignUpResponse>

    @FormUrlEncoded
    @POST("api/auth/verify_registration_otp.php")
    suspend fun verifyRegistrationOtp(
        @Field("email") email: String,
        @Field("otp") otp: String
    ): Response<SignUpResponse>

    @FormUrlEncoded
    @POST("api/auth/resend_registration_otp.php")
    suspend fun resendRegistrationOtp(
        @Field("email") email: String
    ): Response<SignUpResponse>

    @POST("api/auth/forgot_password.php")
    suspend fun forgotPassword(@Body request: ForgotPasswordRequest): Response<ForgotPasswordResponse>


    @FormUrlEncoded
    @POST("api/auth/request_password_otp.php")
    suspend fun requestPasswordOtp(
        @Field("email") email: String,
        @Field("purpose") purpose: String
    ): Response<SimpleApiResult>

    @FormUrlEncoded
    @POST("api/auth/verify_password_otp.php")
    suspend fun verifyPasswordOtp(
        @Field("email") email: String,
        @Field("otp") otp: String,
        @Field("purpose") purpose: String
    ): Response<SimpleApiResult>

    @FormUrlEncoded
    @POST("api/auth/update_password_with_otp.php")
    suspend fun updatePasswordWithOtp(
        @Field("email") email: String,
        @Field("otp") otp: String,
        @Field("new_password") newPassword: String,
        @Field("confirm_password") confirmPassword: String,
        @Field("purpose") purpose: String
    ): Response<SimpleApiResult>

    @FormUrlEncoded
    @POST("api/auth/logout.php")
    suspend fun logout(
        @Field("user_id") userId: Int
    ): Response<BasicResponse>

    // ------------------------------------------------------------------------------------------------

    // This is a Dashboard part --------------------------------

    @GET("api/dashboard/online_mentors.php")
    suspend fun getOnlineMentors(): Response<OnlineMentorsResponse>

    @GET("api/dashboard/available_courses.php")
    suspend fun getAvailableCourses(
        @Query("category") category: String? = null,
        @Query("user_id") userId: Int? = null
    ): ApiResponse<List<CourseData>>

    @GET("api/dashboard/recommended_mentors.php")
    suspend fun getRecommendedMentors(
        @Query("user_id") userId: Int
    ): ApiResponse<List<MentorData>>

    // ------------------------------------------------------------------------------------------------

    // This is the profile part ---------------------------------
    @GET("api/profile/get_user_courses.php")
    suspend fun getUserCourses(
        @Query("user_id") userId: Int
    ): Response<UserCoursesResponse>

    @Multipart
    @POST("api/profile/upload_profile_image.php")
    suspend fun uploadProfileImage(
        @Part image: MultipartBody.Part,
        @Part("user_id") userId: RequestBody
    ): Response<ApiResponse<UploadImageData>>

    @GET("api/profile/get_my_courses.php")
    suspend fun getMyCourses(
        @Query("user_id") userId: Any
    ): CourseListResponse

    @GET("api/profile/get_profile.php")
    suspend fun getProfile(
        @Query("user_id") userId: Int
    ): Response<ApiResponse<ProfileData>>


    @POST("api/profile/update_profile.php")
    suspend fun updateProfile(
        @Body request: UpdateProfileRequest
    ): BasicApiResponse

    // --------------------------------------------------------------------------------------------

    // This is the mentors part ----------------------------------------------

    @GET("api/mentors/top_mentors.php")
    suspend fun getTopMentors(
        @Query("user_id") userId: Int? = null
    ): ApiResponse<List<MentorData>>

    @GET("api/mentors/get_mentors_list.php")
    suspend fun getMentorsList(
        @Query("user_id") userId: Int? = null,
        @Query("skill") skill: String? = null,
        @Query("search") search: String? = null,
        @Query("sort") sort: String? = null
    ): ApiResponse<List<MentorData>>

    @GET("api/mentors/get_mentor_detail.php")
    suspend fun getMentorDetail(
        @Query("mentor_id") mentorId: Int
    ): ApiResponse<MentorDetail>

    // --------------------------------------------------------------------------------------------

    // this is the Course Part ----------------------------------

    @GET("api/course/get_course_detail.php")
    suspend fun getCourseDetail(
        @Query("course_id") courseId: Int
    ): CourseDetailResponse

    @FormUrlEncoded
    @POST("api/course/update_course.php")
    suspend fun updateCourse(
        @Field("course_id") courseId: Int,
        @Field("user_id") userId: Int?,
        @Field("title") title: String,
        @Field("description") description: String,
        @Field("status") status: String
    ): BasicResponse

    @Multipart
    @POST("api/course/create_course.php")
    suspend fun createCourse(
        @Part("user_id") userId: okhttp3.RequestBody,
        @Part("title") title: okhttp3.RequestBody,
        @Part("description") description: okhttp3.RequestBody,
        @Part("status") status: okhttp3.RequestBody,
        @Part image: MultipartBody.Part
    ): BasicResponse

    // --------------------------------------------------------------------------------------------

    // This is User Part -------------------------------------
    @GET("api/user/get_user.php")
    suspend fun getUser(
        @Query("user_id") userId: Int
    ): UserResponse

    // ---------------------------------------------------------------------------------------------

    // This is community Part --------------------------------------

//    @GET("api/community/feed.php")
//    suspend fun getCommunityFeed(): CommunityScreenResponse
//
//    @POST("api/community/create_post.php")
//    suspend fun createPost(
//        @Body request: CreatePostRequest
//    ): CreatePostResponse

    @GET("api/community/feed.php")
    suspend fun fetchCommunityFeed(
        @Query("user_id") userId: Int, // Pass user_id to check is_liked
        @Query("limit") limit: Int = 20,
        @Query("offset") offset: Int = 0
    ): CommunityFeedResponse
    @GET("api/community/get_post_details.php")
    suspend fun getPostDetails(
        @Query("post_id") postId: Int,
        @Query("user_id") userId: Int
    ): PostDetailResponse
    @Multipart
    @POST("api/community/create_post.php")
    suspend fun createPost(
        @Part("user_id") userId: RequestBody,
        @Part("title") title: RequestBody,
        @Part("content") content: RequestBody,
        @Part("topic") topic: RequestBody,
        @Part image: MultipartBody.Part? = null
    ): GenericResponse
    @POST("api/community/toggle_like.php")
    suspend fun toggleLike(@Body request: LikeRequest): LikeResponse
    @POST("api/community/add_comment.php")
    suspend fun addComment(@Body request: CommentRequest): CommentResponse
    @POST("api/community/hide_post.php")
    suspend fun hideCommunityPost(@Body request: PostActionRequest): GenericResponse
    @POST("api/community/unhide_post.php")
    suspend fun unhideCommunityPost(@Body request: PostActionRequest): GenericResponse
    @GET("api/community/get_hidden_posts.php")
    suspend fun getHiddenPosts(@Query("user_id") userId: Int): HiddenPostsResponse
    @POST("api/community/delete_post.php")
    suspend fun deleteCommunityPost(@Body request: PostActionRequest): GenericResponse

    // --------------------------------------------------------------------------------------------------

    // This is session Part ------------------------------------------

    @GET("api/sessions/get_sessions.php")
    suspend fun getSessions(): Response<SessionListResponse>

    @GET("api/sessions/get_session_detail.php")
    suspend fun getSessionDetail(
        @Query("session_id") sessionId: Int
    ): Response<SessionDetailResponse>


    //
    // In AuthApi.kt
        // Subscription Part --------------------------------------
        @GET("api/subscription/get_plans.php")
        suspend fun getSubscriptionPlans(): ApiResponse<List<SubscriptionPlan>>

        @GET("api/subscription/check_status.php")
        suspend fun checkSubscriptionStatus(
            @Query("user_id") userId: Int
        ): Response<SubscriptionResponse>

        @FormUrlEncoded
        @POST("api/subscription/subscribe.php")
        suspend fun subscribe(
            @Field("user_id") userId: Int,
            @Field("plan_id") planId: String
        ): Response<GenericResponse>

    // Chatbot Part ------------------------------------------
    @POST("api/chatbot/chat.php")
    suspend fun sendChatbotMessage(
        @Body request: ChatbotRequest
    ): Response<ChatbotResponse>

    // User Sessions & Reviews --------------------------------
    @GET("api/sessions/get_user_sessions.php")
    suspend fun getUserSessions(
        @Query("user_id") userId: Int
    ): Response<UserSessionsResponse>

    @GET("api/reviews/get_reviews.php")
    suspend fun getReviews(
        @Query("user_id") userId: Int
    ): Response<ReviewsResponse>

    @POST("api/reviews/add_review.php")
    suspend fun addReview(
        @Body request: AddReviewRequest
    ): Response<SimpleApiResult>

    // Notifications Part -------------------------------------
    @GET("api/notifications/get_notifications.php")
    suspend fun getNotifications(
        @Query("user_id") userId: Int
    ): Response<NotificationsResponse>

    @POST("api/notifications/mark_read.php")
    suspend fun markNotificationRead(
        @Body request: MarkNotificationReadRequest
    ): Response<SimpleApiResult>

    @POST("api/notifications/register_token.php")
    suspend fun registerFcmToken(
        @Body request: FcmTokenRequest
    ): Response<SimpleApiResult>

    @POST("api/notifications/update_preference.php")
    suspend fun updateNotificationPreference(
        @Body request: NotificationPreferenceRequest
    ): Response<SimpleApiResult>

    // Feedback Part ------------------------------------------
    @POST("api/feedback/submit_feedback.php")
    suspend fun submitFeedback(
        @Body request: FeedbackRequest
    ): Response<SimpleApiResult>

    // Course AI Details --------------------------------------
    @POST("api/course/generate_course_ai.php")
    suspend fun generateCourseAi(
        @Body request: GenerateCourseAiRequest
    ): Response<ApiResponse<CourseAiDetails>>

    // Course Enrollments -------------------------------------
    @POST("api/course/enroll_course.php")
    suspend fun enrollCourse(
        @Body request: EnrollCourseRequest
    ): Response<SimpleApiResult>

    @GET("api/course/check_enrollment.php")
    suspend fun checkEnrollment(
        @Query("user_id") userId: Int,
        @Query("course_id") courseId: Int
    ): Response<CheckEnrollmentResponse>

    @GET("api/course/get_enrolled_courses.php")
    suspend fun getEnrolledCourses(
        @Query("user_id") userId: Int
    ): Response<EnrolledCoursesResponse>

    @POST("api/course/delete_my_course.php")
    suspend fun deleteMyCourse(
        @Body request: DeleteMyCourseRequest
    ): GenericResponse

    // Recently Deleted (Posts & Courses) ---------------------
    @GET("api/recently_deleted/get_items.php")
    suspend fun getRecentlyDeleted(
        @Query("user_id") userId: Int
    ): RecentlyDeletedResponse

    @POST("api/recently_deleted/restore_item.php")
    suspend fun restoreDeletedItem(
        @Body request: RecentlyDeletedActionRequest
    ): GenericResponse

    @POST("api/recently_deleted/permanent_delete_item.php")
    suspend fun permanentlyDeleteItem(
        @Body request: RecentlyDeletedActionRequest
    ): GenericResponse

    // My Learnings Module ------------------------------------
    @GET("api/learnings/get_my_learnings.php")
    suspend fun getMyLearnings(
        @Query("user_id") userId: Int
    ): Response<MyLearningsResponse>

    @GET("api/learnings/get_learning_detail.php")
    suspend fun getLearningDetail(
        @Query("user_id") userId: Int,
        @Query("enrollment_id") enrollmentId: Int
    ): Response<LearningDetailResponse>

    @POST("api/learnings/start_topic.php")
    suspend fun startTopic(
        @Body request: StartTopicRequest
    ): Response<SimpleApiResult>

    @POST("api/learnings/submit_topic_completion.php")
    suspend fun submitTopicCompletion(
        @Body request: SubmitTopicCompletionRequest
    ): Response<SimpleApiResult>

    @GET("api/learnings/get_mentor_approvals.php")
    suspend fun getMentorApprovals(
        @Query("mentor_id") mentorId: Int,
        @Query("status") status: String = "awaiting_approval"
    ): Response<MentorApprovalsResponse>

    @POST("api/learnings/review_topic_completion.php")
    suspend fun reviewTopicCompletion(
        @Body request: ReviewTopicRequest
    ): Response<SimpleApiResult>

    @GET("api/learnings/get_learner_skills.php")
    suspend fun getLearnerSkills(
        @Query("user_id") userId: Int
    ): Response<LearnerSkillsResponse>

    @GET("api/learnings/get_learning_history.php")
    suspend fun getLearningHistory(
        @Query("user_id") userId: Int,
        @Query("limit") limit: Int = 50
    ): Response<LearningHistoryResponse>

}


