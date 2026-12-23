package com.example.skillsharex.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.outlined.School
import androidx.compose.ui.graphics.vector.ImageVector

object Routes {

    // Root graph
    const val ROOT_GRAPH = "root_graph"
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"

    // Auth graph
    const val AUTH_GRAPH = "auth_graph"
    const val LOGIN = "login"
    const val SIGNUP = "signup"
    const val FORGOT_PASSWORD = "forgot_password"

    // Main graph
    const val MAIN_GRAPH = "main_graph"

    // Bottom tabs
    const val HOME = "home"
    const val COMMUNITY = "community"
    const val MY_LEARNINGS = "my_learnings"
    const val MENTORS = "mentors"
    const val PROFILE = "profile"

    // Other screens
    const val NOTIFICATIONS = "notifications"
    const val SETTINGS = "settings"
    const val EDIT_PROFILE = "edit_profile"
    const val MY_COURSES = "user_course"
    const val CREATE_COURSE = "create_course"
    const val CREATE_POST = "create_post"
    const val HIDDEN_POSTS = "hidden_posts"
    const val RECENTLY_DELETED = "recently_deleted"
    const val MENTORSHIP_REQUESTS = "mentorship_requests"
    const val CHATBOT = "chatbot"
    const val CHANGE_PASSWORD = "change_password"
    const val HELP_FEEDBACK = "help_feedback"
    const val ABOUT_APP = "about_app"
    const val MENTOR_APPROVALS = "mentor_approvals"

    // Dynamic
    const val COURSE_DETAIL = "courseDetail"
    const val ENROLLED_COURSE = "enrolled_course"
    const val LEARNING_DETAIL = "learning_detail"
    const val EDIT_COURSE = "edit_course"
    const val MENTOR_DETAIL = "mentorDetail"
    const val POST_DETAIL = "post_detail"
}

sealed class BottomNavItem(
    val route: String,
    val icon: ImageVector,
    val label: String
) {
    object Home : BottomNavItem(Routes.HOME, Icons.Default.Home, "Home")
    object Community : BottomNavItem(Routes.COMMUNITY, Icons.Default.People, "Commu")
    object MyLearnings : BottomNavItem(Routes.MY_LEARNINGS, Icons.Outlined.School, "Learnings")
    object Mentors : BottomNavItem(Routes.MENTORS, Icons.Default.People, "Mentors")
    object Profile : BottomNavItem(Routes.PROFILE, Icons.Default.AccountCircle, "Profile")
}
