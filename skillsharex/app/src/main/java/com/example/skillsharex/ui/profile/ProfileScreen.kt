package com.example.skillsharex.ui.profile

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.skillsharex.model.Course
import com.example.skillsharex.model.LearnerSkillProgressItem
import com.example.skillsharex.model.ReviewItem
import com.example.skillsharex.navigation.Routes
import com.example.skillsharex.network.AuthApiClient
import com.example.skillsharex.ui.learnings.SkillProgressCard
import com.example.skillsharex.utils.SessionManager
import com.example.skillsharex.viewmodel.ProfileViewModel
import kotlinx.coroutines.launch

internal fun buildProfileImageRequest(
    context: Context,
    userId: Int,
    imagePath: String?,
    version: Long
): ImageRequest? {
    val cleanPath = imagePath?.trim().orEmpty()
    if (cleanPath.isEmpty() || cleanPath.equals("null", ignoreCase = true)) {
        return null
    }
    val baseUrl = if (cleanPath.startsWith("http://", ignoreCase = true) ||
        cleanPath.startsWith("https://", ignoreCase = true)
    ) {
        cleanPath
    } else {
        AuthApiClient.IMAGE_BASE_URL + cleanPath.trimStart('/')
    }
    val separator = if (baseUrl.contains("?")) "&" else "?"
    val versionedUrl = if (version > 0L) "$baseUrl${separator}v=$version" else baseUrl
    val cacheKey = ProfileViewModel.profileImageCacheKey(userId, cleanPath, version)

    return ImageRequest.Builder(context)
        .data(versionedUrl)
        .memoryCacheKey(cacheKey)
        .diskCacheKey(cacheKey)
        .crossfade(true)
        .build()
}

@Composable
fun ProfileScreen(
    navController: NavController,
    rootNavController: NavController,
    viewModel: ProfileViewModel = viewModel()
) {
    val context = LocalContext.current
    val session = remember(context) { SessionManager(context) }
    val scope = rememberCoroutineScope()

    val tabs = listOf("Profile", "Reviews")
    var selectedTab by remember { mutableIntStateOf(0) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    var myCourses by remember { mutableStateOf<List<Course>>(emptyList()) }

    fun loadMyCourses() {
        val userId = session.getUserId()
        if (userId <= 0) return
        scope.launch {
            try {
                val response = AuthApiClient.api.getUserCourses(userId)
                if (response.isSuccessful && response.body()?.status == true) {
                    myCourses = response.body()!!.data
                }
            } catch (_: Exception) {
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.initSession(context)
        viewModel.fetchProfile()
        viewModel.fetchLearnerSkills()
        viewModel.fetchReviews()
        loadMyCourses()
    }

    val savedStateHandle = navController.currentBackStackEntry?.savedStateHandle
    LaunchedEffect(savedStateHandle) {
        savedStateHandle
            ?.getStateFlow("profile_updated", false)
            ?.collect { updated ->
                if (updated) {
                    viewModel.initSession(context)
                    viewModel.fetchProfile()
                    viewModel.fetchLearnerSkills()
                    viewModel.fetchReviews()
                    loadMyCourses()
                    savedStateHandle["profile_updated"] = false
                }
            }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Logout") },
            text = { Text("Are you sure you want to log out of SkillShareX?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        scope.launch {
                            try {
                                val userId = session.getUserId()
                                if (userId > 0) AuthApiClient.api.logout(userId)
                            } catch (_: Exception) {
                            } finally {
                                session.logout()
                                rootNavController.navigate(Routes.AUTH_GRAPH) {
                                    popUpTo(Routes.MAIN_GRAPH) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        }
                    }
                ) { Text("Logout", color = Color(0xFFDC2626)) }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Spacer(Modifier.height(20.dp))

        ProfileHeader(
            viewModel = viewModel,
            userName = viewModel.name.value.ifBlank { session.getUserName() },
            onEditClick = { navController.navigate(Routes.EDIT_PROFILE) }
        )

        SkillSection(skills = viewModel.skills.toList())
        StatsRow(
            rating = viewModel.rating.doubleValue,
            ratingCount = viewModel.ratingCount.intValue
        )

        Spacer(Modifier.height(16.dp))

        TabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, text ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text,
                            fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                )
            }
        }

        when (selectedTab) {
            0 -> ProfileTabContent(
                courses = myCourses,
                learnerSkills = viewModel.learnerSkills.toList(),
                isLearnerSkillsLoading = viewModel.isLearnerSkillsLoading.value,
                onEditProfile = { navController.navigate(Routes.EDIT_PROFILE) },
                onUserCourse = { navController.navigate(Routes.MY_COURSES) },
                onMyLearnings = { navController.navigate(Routes.MY_LEARNINGS) },
                onHelpSupport = { navController.navigate(Routes.HELP_FEEDBACK) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onLogout = { showLogoutDialog = true },
                onSubscription = { navController.navigate("subscription") }
            )

            1 -> ReviewsTabContent(
                reviewsReceived = viewModel.reviews.toList(),
                reviewsGiven = viewModel.reviewsGiven.toList(),
                isLoading = viewModel.isReviewsLoading.value
            )
        }
    }
}

@Composable
fun ProfileHeader(
    viewModel: ProfileViewModel,
    userName: String,
    onEditClick: () -> Unit
) {
    val context = LocalContext.current
    val userId = viewModel.getCurrentUserId()
    val imagePath = viewModel.profileImagePath.value
    val reloadKey = viewModel.imageReloadKey.longValue

    val imageRequest = remember(userId, imagePath, reloadKey) {
        buildProfileImageRequest(context, userId, imagePath, reloadKey)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box {
            if (imageRequest != null) {
                SubcomposeAsyncImage(
                    model = imageRequest,
                    loading = {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surface),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        }
                    },
                    error = {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = "Profile photo placeholder",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(20.dp)
                        )
                    },
                    contentDescription = "Profile photo",
                    modifier = Modifier
                        .size(100.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface),
                    contentScale = ContentScale.Crop
                )
            } else {
                Icon(
                    Icons.Default.Person,
                    contentDescription = "Profile photo placeholder",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(100.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(20.dp)
                )
            }

            Icon(
                Icons.Default.Edit,
                contentDescription = "Edit",
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1022FF))
                    .clickable { onEditClick() }
                    .padding(6.dp)
            )
        }

        Spacer(Modifier.height(10.dp))
        Text(
            userName,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            viewModel.role.value.replaceFirstChar { it.uppercase() },
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ProfileTabContent(
    onEditProfile: () -> Unit,
    onUserCourse: () -> Unit,
    onMyLearnings: () -> Unit,
    onHelpSupport: () -> Unit,
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit,
    onSubscription: () -> Unit,
    courses: List<Course>,
    learnerSkills: List<LearnerSkillProgressItem>,
    isLearnerSkillsLoading: Boolean
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item { ProfileOption("Edit Profile", onEditProfile) }
        item { ProfileOption("My Learnings", onMyLearnings) }
        item { ProfileOption("My Courses", onUserCourse) }
        item { ProfileOption("Help & Feedback", onHelpSupport) }
        item { ProfileOption("Settings", onOpenSettings) }

        // Verified Learning Skill Progress (derived strictly from mentor-approved topics)
        item {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "My Skills",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    "Verified progress",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(6.dp))
        }

        if (isLearnerSkillsLoading && learnerSkills.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                }
            }
        } else if (learnerSkills.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Enroll in a course and complete mentor-approved topics to track verified skill progress here.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(learnerSkills, key = { it.skill_name }) { skill ->
                SkillProgressCard(skill)
            }
        }

        if (courses.isNotEmpty()) {
            item {
                Spacer(Modifier.height(12.dp))
                Text(
                    "My Courses",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
            items(courses) { course ->
                CourseRow(course)
            }
        }

        item {
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Logout")
            }

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = onSubscription,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD700))
            ) {
                Icon(Icons.Default.Star, contentDescription = null, tint = Color.Black)
                Spacer(Modifier.width(8.dp))
                Text("Subscribe Now", color = Color.Black)
            }
        }
    }
}

@Composable
fun CourseRow(course: Course) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(
                course.title,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (course.description.isNotBlank()) {
                Text(
                    course.description,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SkillSection(skills: List<String>) {
    if (skills.isEmpty()) return
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        contentPadding = PaddingValues(horizontal = 16.dp)
    ) {
        items(skills) { skill ->
            AssistChip(
                onClick = {},
                label = { Text(skill, fontSize = 11.sp) }
            )
        }
    }
}

@Composable
fun StatsRow(rating: Double, ratingCount: Int) {
    Spacer(Modifier.height(14.dp))
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        StatItem("⭐ %.1f".format(rating), "Rating")
        StatItem("$ratingCount", "Reviews")
    }
}

@Composable
fun StatItem(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ReviewsTabContent(
    reviewsReceived: List<ReviewItem>,
    reviewsGiven: List<ReviewItem>,
    isLoading: Boolean
) {
    if (isLoading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    if (reviewsReceived.isEmpty() && reviewsGiven.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                "No reviews yet.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "Reviews Received (${reviewsReceived.size})",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (reviewsReceived.isEmpty()) {
            item {
                Text(
                    text = "No reviews received as a mentor yet.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
        } else {
            items(reviewsReceived, key = { "recv_${it.id}" }) { review ->
                ReviewEntryCard(review = review, isGiven = false)
            }
        }

        item {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Reviews Given (${reviewsGiven.size})",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (reviewsGiven.isEmpty()) {
            item {
                Text(
                    text = "You haven't submitted any mentor reviews yet.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(reviewsGiven, key = { "given_${it.id}" }) { review ->
                ReviewEntryCard(review = review, isGiven = true)
            }
        }
    }
}

@Composable
private fun ReviewEntryCard(
    review: ReviewItem,
    isGiven: Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isGiven) {
                        "For Mentor: ${review.mentor_name ?: "Mentor"}"
                    } else {
                        review.reviewer_name ?: "Learner"
                    },
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "⭐ %.1f".format(review.rating),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (!review.course_title.isNullOrBlank()) {
                Text(
                    "Course: ${review.course_title}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                review.comment,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!review.created_at.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    review.created_at,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ProfileOption(title: String, onClick: () -> Unit = {}) {
    Text(
        title,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 12.dp)
    )
    Divider()
}
