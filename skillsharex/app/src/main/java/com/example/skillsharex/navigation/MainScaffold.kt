package com.example.skillsharex.navigation

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.skillsharex.utils.NotificationDisplayHelper
import kotlinx.coroutines.delay

import com.example.skillsharex.ui.chatbot.ChatbotScreen
import com.example.skillsharex.ui.components.BottomNavBar
import com.example.skillsharex.ui.community.*
import com.example.skillsharex.ui.course.*
import com.example.skillsharex.ui.home.HomeDashboardScreen
import com.example.skillsharex.ui.learnings.LearningDetailScreen
import com.example.skillsharex.ui.learnings.MentorApprovalsScreen
import com.example.skillsharex.ui.learnings.MyLearningsScreen
import com.example.skillsharex.ui.mentorscreen.*
import com.example.skillsharex.ui.notifications.NotificationsScreen
import com.example.skillsharex.ui.profile.*
import com.example.skillsharex.ui.requests.MentorshipRequestsScreen
import com.example.skillsharex.ui.settings.AboutAppScreen
import com.example.skillsharex.ui.settings.ChangePasswordScreen
import com.example.skillsharex.ui.settings.HelpFeedbackScreen
import com.example.skillsharex.ui.settings.SettingsScreen
import com.example.skillsharex.ui.subscription.SubscriptionScreen

import com.example.skillsharex.viewmodel.*
import com.example.skillsharex.viewmodel.community.CommunityViewModel
import com.example.skillsharex.viewmodel.home.DashboardViewModel

@RequiresApi(Build.VERSION_CODES.P)
@Composable
fun MainScaffold(
    rootNavController: NavController
) {

    val bottomBarRoutes = setOf(
        Routes.HOME,
        Routes.COMMUNITY,
        Routes.MY_LEARNINGS,
        Routes.MENTORS,
        Routes.PROFILE
    )

    val homeViewModel: DashboardViewModel = viewModel()
    val communityViewModel: CommunityViewModel = viewModel()
    val mentorListViewModel: MentorListViewModel = viewModel()
    val myLearningsViewModel: MyLearningsViewModel = viewModel()

    val context = LocalContext.current
    val mainNavController = rememberNavController()
    val sessionManager = remember(context) { com.example.skillsharex.utils.SessionManager(context) }
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current

    // Request Android 13+ notification permission once if needed
    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        NotificationDisplayHelper.ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationDisplayHelper.hasNotificationPermission(context)
        ) {
            notifPermLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Sync real unread backend notifications while the app is actively foregrounded (every 30s)
    LaunchedEffect(lifecycleOwner, context) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                NotificationDisplayHelper.syncAndShowNewNotifications(context)
                delay(30_000L)
            }
        }
    }

    val currentRoute =
        mainNavController.currentBackStackEntryAsState().value?.destination?.route

    LaunchedEffect(currentRoute) {
        when (currentRoute) {
            Routes.HOME -> homeViewModel.loadDashboardData(userId = sessionManager.getUserId())
            Routes.COMMUNITY -> communityViewModel.loadCommunityFeed(context)
            Routes.MY_LEARNINGS -> myLearningsViewModel.loadMyLearnings(sessionManager.getUserId())
            Routes.MENTORS -> mentorListViewModel.loadMentorsList(userId = sessionManager.getUserId())
        }
    }

    Scaffold(
        bottomBar = {
            AnimatedVisibility(
                visible = currentRoute in bottomBarRoutes,
                enter = slideInVertically(tween(300)) { it } + fadeIn(),
                exit = slideOutVertically(tween(250)) { it } + fadeOut()
            ) {
                BottomNavBar(navController = mainNavController)
            }
        }
    ) { innerPadding ->

        NavHost(
            navController = mainNavController,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(innerPadding)
        ) {

            /* ---------- HOME ---------- */
            composable(Routes.HOME) {
                HomeDashboardScreen(mainNavController, homeViewModel)
            }

            /* ---------- COMMUNITY ---------- */
            composable(Routes.COMMUNITY) {
                CommunityScreen(mainNavController, communityViewModel)
            }

            /* ---------- MENTORS ---------- */
            composable(Routes.MENTORS) {
                MentorListScreen(mainNavController, mentorListViewModel)
            }

            /* ---------- MY LEARNINGS ---------- */
            composable(Routes.MY_LEARNINGS) {
                MyLearningsScreen(mainNavController, myLearningsViewModel)
            }

            composable(
                route = "${Routes.LEARNING_DETAIL}/{enrollmentId}",
                arguments = listOf(navArgument("enrollmentId") { type = NavType.IntType })
            ) { backStackEntry ->
                val enrollmentId = backStackEntry.arguments?.getInt("enrollmentId") ?: 0
                LearningDetailScreen(mainNavController, enrollmentId, myLearningsViewModel)
            }

            composable(Routes.MENTOR_APPROVALS) {
                MentorApprovalsScreen(mainNavController, myLearningsViewModel)
            }

            /* ---------- PROFILE ---------- */
            composable(Routes.PROFILE) {
                ProfileScreen(mainNavController, rootNavController)
            }

            composable(Routes.NOTIFICATIONS) {
                NotificationsScreen(mainNavController)
            }

            composable(Routes.SETTINGS) {
                SettingsScreen(mainNavController, rootNavController)
            }

            composable(Routes.CHANGE_PASSWORD) {
                ChangePasswordScreen(mainNavController)
            }

            composable(Routes.HELP_FEEDBACK) {
                HelpFeedbackScreen(mainNavController)
            }

            composable(Routes.ABOUT_APP) {
                AboutAppScreen(mainNavController)
            }

            composable(Routes.EDIT_PROFILE) {
                EditProfileScreen(mainNavController)
            }

            composable(Routes.MENTORSHIP_REQUESTS) {
                MentorshipRequestsScreen(mainNavController)
            }

            composable(Routes.MY_COURSES) {
                UserCourseScreen(mainNavController)
            }

            composable(Routes.CREATE_COURSE) {
                CreateCourseScreen(mainNavController)
            }

            /* ---------- COURSE ---------- */
            composable(
                route = "${Routes.COURSE_DETAIL}/{courseId}",
                arguments = listOf(navArgument("courseId") { type = NavType.IntType })
            ) {
                CourseDetailScreen(mainNavController)
            }

            composable(
                route = "${Routes.EDIT_COURSE}/{courseId}",
                arguments = listOf(navArgument("courseId") { type = NavType.IntType })
            ) {
                EditCourseDetailScreen(mainNavController)
            }

            composable(
                route = "${Routes.ENROLLED_COURSE}/{courseId}",
                arguments = listOf(navArgument("courseId") { type = NavType.IntType })
            ) { backStackEntry ->
                val courseId = backStackEntry.arguments?.getInt("courseId") ?: 0
                EnrolledCourseScreen(mainNavController, courseId)
            }

            /* ---------- MENTOR ---------- */
            composable(
                route = "${Routes.MENTOR_DETAIL}/{mentorId}",
                arguments = listOf(navArgument("mentorId") { type = NavType.IntType })
            ) { backStackEntry ->
                val mentorId = backStackEntry.arguments?.getInt("mentorId") ?: 0
                MentorDetailScreen(mainNavController, mentorId)
            }

            /* ---------- POSTS ---------- */
            composable(Routes.CREATE_POST) {
                CreatePostScreen(mainNavController)
            }

            composable(Routes.HIDDEN_POSTS) {
                HiddenPostsScreen(mainNavController, communityViewModel)
            }

            composable(Routes.RECENTLY_DELETED) {
                RecentlyDeletedScreen(mainNavController)
            }

            composable(
                route = "${Routes.POST_DETAIL}/{postId}",
                arguments = listOf(navArgument("postId") { type = NavType.StringType })
            ) { backStackEntry ->
                val postId = backStackEntry.arguments?.getString("postId") ?: ""
                PostDetailScreen(mainNavController, postId)
            }

            /* ---------- CHATBOT ---------- */
            composable(Routes.CHATBOT) {
                ChatbotScreen(mainNavController)
            }

            /* ---------- SUBSCRIPTION ---------- */
            composable("subscription") {
                SubscriptionScreen(mainNavController)
            }
        }
    }
}
