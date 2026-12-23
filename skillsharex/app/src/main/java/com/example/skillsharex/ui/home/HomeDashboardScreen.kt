package com.example.skillsharex.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.skillsharex.R
import com.example.skillsharex.model.CourseData
import com.example.skillsharex.model.EnrolledLearningCourse
import com.example.skillsharex.model.MentorData
import com.example.skillsharex.navigation.Routes
import com.example.skillsharex.network.AuthApiClient
import com.example.skillsharex.ui.learnings.LearningProgressBar
import com.example.skillsharex.ui.learnings.LearningStatusChip
import com.example.skillsharex.ui.learnings.resolveLearningImageUrl
import com.example.skillsharex.utils.SessionManager
import com.example.skillsharex.viewmodel.home.DashboardViewModel
import com.google.accompanist.swiperefresh.SwipeRefresh
import com.google.accompanist.swiperefresh.rememberSwipeRefreshState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeDashboardScreen(
    navController: NavController,
    viewModel: DashboardViewModel
) {
    val context = LocalContext.current
    val session = remember(context) { SessionManager(context) }
    val userId = remember(session) { session.getUserId() }
    val sessionUserName = remember(session) { session.getUserName() }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(userId, sessionUserName) {
        viewModel.syncUserName(sessionUserName)
        viewModel.loadDashboardData(userId = userId)
    }

    val effectiveUserName = viewModel.displayUserName
        ?: sessionUserName.takeIf { it.isNotBlank() && !it.equals("User", ignoreCase = true) }

    val swipeState = rememberSwipeRefreshState(
        isRefreshing = viewModel.isLoading
    )

    // Get courses from ViewModel (show filtered courses when a category is active, otherwise active courses)
    val displayedCourses by remember(viewModel.selectedCategory, viewModel.courses) {
        derivedStateOf {
            if (viewModel.selectedCategory != null) {
                viewModel.courses
            } else {
                viewModel.courses.filter { it.status == "active" }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { navController.navigate(Routes.CHATBOT) },
                containerColor = Color(0xFF0285ff),
                shape = RoundedCornerShape(50)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ai_chat),
                    contentDescription = "AI Assistant",
                    tint = Color.Unspecified,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    ) { padding ->

        SwipeRefresh(
            state = swipeState,
            onRefresh = { viewModel.loadDashboardData(force = true, userId = userId) },
            modifier = Modifier.padding(padding)
        ) {

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize()
            ) {

                // 1. HEADER SECTION
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(0.dp)
                    ) {

                        HomeDashboardHeader(userName = effectiveUserName)
                        Column(
                            modifier = Modifier.padding(
                                horizontal = 16.dp,
                                vertical = 0.dp
                            )
                        ) {

                            Spacer(modifier = Modifier.height(16.dp))

                            // 2. CATEGORY CHIPS ROW (with selected highlight & X clear button)
                            val selectedCategory = viewModel.selectedCategory
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                items(listOf("UI/UX", "Android", "Java", "Design", "React", "Node", "Python")) { category ->
                                    val isSelected = selectedCategory.equals(category, ignoreCase = true)
                                    Surface(
                                        onClick = {
                                            if (isSelected) {
                                                viewModel.clearCategoryFilter()
                                            } else {
                                                viewModel.selectCategory(category)
                                            }
                                        },
                                        shape = RoundedCornerShape(15.dp),
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                        border = androidx.compose.foundation.BorderStroke(
                                            width = 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                        )
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(
                                                horizontal = if (isSelected) 12.dp else 16.dp,
                                                vertical = 8.dp
                                            )
                                        ) {
                                            Text(
                                                text = category,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp
                                            )
                                            if (isSelected) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Clear filter",
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .clickable {
                                                            viewModel.clearCategoryFilter()
                                                        }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(24.dp))
                }

                // 3. CONTINUE LEARNING SECTION (Connected to My Learnings)
                item {
                    ContinueLearningSection(
                        courses = viewModel.continueLearningCourses,
                        isLoading = viewModel.isLearningsLoading && viewModel.continueLearningCourses.isEmpty(),
                        errorMessage = viewModel.learningsError,
                        onRetry = { viewModel.loadContinueLearning(userId, force = true) },
                        onViewAll = { navController.navigate(Routes.MY_LEARNINGS) },
                        onContinueClick = { enrollmentId ->
                            navController.navigate("${Routes.LEARNING_DETAIL}/$enrollmentId")
                        },
                        onExploreCourses = {
                            viewModel.clearCategoryFilter()
                            coroutineScope.launch {
                                listState.animateScrollToItem(4)
                            }
                        }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(24.dp))
                }

                // 4. COURSES AVAILABLE NOW

                item {
                    Spacer(modifier = Modifier.height(12.dp))
                }

                item {
                    CoursesAvailableNowSection(
                        courses = displayedCourses,
                        selectedCategory = viewModel.selectedCategory,
                        isLoading = viewModel.isFilteringCourses || (viewModel.isLoading && displayedCourses.isEmpty()),
                        errorMessage = viewModel.errorMessage,
                        onRetry = { viewModel.loadDashboardData(force = true) },
                        onCourseClick = { course ->
                            navController.navigate("courseDetail/${course.id}")
                        }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(32.dp))
                }

                // 6. RECOMMENDED MENTORS (only real skill/interest matches, excluding self)
                if (viewModel.recommendedMentors.isNotEmpty()) {
                    item {
                        TopMentorsSection(
                            title = "Recommended Mentors",
                            mentors = viewModel.recommendedMentors,
                            onMentorClick = { mentor ->
                                navController.navigate("mentorDetail/${mentor.id}")
                            }
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }

                // 7. TOP MENTORS FOR YOU
                item {
                    TopMentorsSection(
                        title = "Top Mentors For You",
                        mentors = viewModel.mentors,
                        onMentorClick = { mentor ->
                            navController.navigate("mentorDetail/${mentor.id}")
                        }
                    )
                }

                // 8. RECENT LEARNING ACTIVITY (real backend records only)
                if (viewModel.recentActivities.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(24.dp))
                        Text(
                            text = "Recent Learning Activity",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                    items(viewModel.recentActivities.take(3), key = { "home_act_${it.id}" }) { activity ->
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            com.example.skillsharex.ui.learnings.LearningActivityItemRow(activity)
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(80.dp))
                }
            }
        }
    }
}

/* ------------------ HEADER SECTION ---------------*/

@Composable
fun HomeDashboardHeader(userName: String?) {
    val gradientColors = listOf(
        Color(0xFF5B4EDB),
        Color(0xFF7C64D9)
    )

    val safeName = userName?.trim()?.takeIf { it.isNotEmpty() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .background(
                brush = Brush.horizontalGradient(colors = gradientColors),
                shape = RoundedCornerShape(
                    bottomStart = 25.dp,
                    bottomEnd = 25.dp
                )
            )
            .padding(horizontal = 20.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Welcome back,",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 14.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1
        )
        Text(
            text = safeName ?: "Learner",
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "Let's continue your learning journey",
            color = Color.White.copy(alpha = 0.82f),
            fontSize = 14.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/* ---------------- CONTINUE LEARNING SECTION ---------------- */

@Composable
fun ContinueLearningSection(
    courses: List<EnrolledLearningCourse>,
    isLoading: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    onViewAll: () -> Unit,
    onContinueClick: (Int) -> Unit,
    onExploreCourses: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Continue Learning",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (courses.isNotEmpty()) {
                TextButton(
                    onClick = onViewAll,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = "View All",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        when {
            isLoading -> {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.7f)
                                        .height(14.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.45f)
                                        .height(12.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )
                    }
                }
            }

            errorMessage != null && courses.isEmpty() -> {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = errorMessage,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onRetry,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }

            courses.isEmpty() -> {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.School,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "You haven't started learning yet.",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Enroll in a course to track topics and mentor approvals.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onExploreCourses,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text("Explore Courses")
                        }
                    }
                }
            }

            courses.size == 1 -> {
                ContinueLearningCard(
                    course = courses.first(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    onContinueClick = { onContinueClick(courses.first().enrollment_id) }
                )
            }

            else -> {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(courses, key = { it.enrollment_id }) { course ->
                        ContinueLearningCard(
                            course = course,
                            modifier = Modifier.width(296.dp),
                            onContinueClick = { onContinueClick(course.enrollment_id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueLearningCard(
    course: EnrolledLearningCourse,
    modifier: Modifier = Modifier,
    onContinueClick: () -> Unit
) {
    val imageUrl = resolveLearningImageUrl(course.cover_image)
    val pctInt = course.progress_percentage.toInt().coerceIn(0, 100)
    val isCompleted = course.has_topics && course.completed_topics >= course.total_topics
    val nextTopicObj = course.topics.firstOrNull { it.status != "completed" }
    val nextTopicStatus = nextTopicObj?.status?.lowercase().orEmpty()

    Card(
        modifier = modifier.clickable { onContinueClick() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                if (imageUrl != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(imageUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = course.course_name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = course.course_name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (course.mentor_name.isNotBlank()) {
                        Text(
                            text = "Mentor: ${course.mentor_name}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LearningStatusChip(course.learning_status)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (course.has_topics) {
                        "Topics: ${course.completed_topics} / ${course.total_topics} completed"
                    } else {
                        "Topics not added yet"
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (course.has_topics) "$pctInt%" else "—",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            LearningProgressBar(percentage = if (course.has_topics) course.progress_percentage else 0.0)

            Spacer(modifier = Modifier.height(8.dp))
            val nextTopicLine = when {
                isCompleted -> "All required topics completed"
                !course.has_topics -> "Roadmap will appear when topics are published"
                nextTopicStatus == "awaiting_approval" -> "Awaiting mentor approval: ${course.next_topic ?: "Topic"}"
                nextTopicStatus == "rejected" -> "Revision needed: ${course.next_topic ?: "Topic"}"
                nextTopicStatus == "locked" -> "Locked until previous step is approved"
                !course.next_topic.isNullOrBlank() -> "Next Topic: ${course.next_topic}"
                else -> "Open roadmap to view topics"
            }
            Text(
                text = nextTopicLine,
                fontSize = 12.sp,
                fontWeight = if (nextTopicStatus == "awaiting_approval" || nextTopicStatus == "rejected") {
                    FontWeight.SemiBold
                } else {
                    FontWeight.Normal
                },
                color = when (nextTopicStatus) {
                    "awaiting_approval" -> Color(0xFFD97706)
                    "rejected" -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onContinueClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isCompleted) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primary,
                    contentColor = if (isCompleted) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    text = when {
                        isCompleted -> "View Completed Roadmap"
                        nextTopicStatus == "awaiting_approval" -> "View Approval Status"
                        else -> "Continue Learning"
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/* ---------------- COURSES AVAILABLE NOW SECTION ---------------- */
@Composable
fun CoursesAvailableNowSection(
    courses: List<CourseData>,
    selectedCategory: String? = null,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    onRetry: () -> Unit = {},
    onCourseClick: (CourseData) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        // SECTION TITLE
        Text(
            text = if (selectedCategory != null) "Courses in $selectedCategory" else "Courses Available Now",
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(
                start = 16.dp,
                bottom = 12.dp
            )
        )

        when {
            isLoading -> {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(3) {
                        Card(
                            modifier = Modifier
                                .width(250.dp)
                                .height(220.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 16.dp)
                                        .fillMaxWidth(0.75f)
                                        .height(16.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 16.dp)
                                        .fillMaxWidth(0.45f)
                                        .height(12.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                )
                            }
                        }
                    }
                }
            }

            courses.isEmpty() && errorMessage != null -> {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = errorMessage,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onRetry,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }

            courses.isEmpty() -> {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        text = if (selectedCategory != null) {
                            "No courses available for \"$selectedCategory\" yet."
                        } else {
                            "No active courses available right now."
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }

            else -> {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(courses) { course ->
                        CourseCardHorizontal(
                            course = course,
                            onClick = { onCourseClick(course) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CourseCardHorizontal(
    course: CourseData,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .width(250.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column {
            // COURSE IMAGE SECTION
            Box(
                modifier = Modifier.fillMaxWidth()
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(course.cover_image?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) }?.let { AuthApiClient.IMAGE_BASE_URL + it.trimStart('/') })
                        .crossfade(true)
                        .build(),
                    contentDescription = course.course_name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                )

                // STATUS BADGE (only if active)
                if (course.status == "active") {
                    Surface(
                        color = Color(0xFF22C55E),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .padding(top = 12.dp, end = 12.dp)
                            .align(Alignment.TopEnd)
                    ) {
                        Text(
                            text = "ACTIVE",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(
                                horizontal = 8.dp,
                                vertical = 4.dp
                            )
                        )
                    }
                }
            }

            // CARD CONTENT
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                // COURSE TITLE
                Text(
                    text = course.course_name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                // MENTOR NAME WITH ONLINE INDICATOR
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = course.mentor_name,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(
                                if (course.mentor_online_status.equals("online", true))
                                    Color(0xFF22C55E) else Color.Gray,
                                shape = RoundedCornerShape(50)
                            )
                    )
                }
            }
        }
    }
}

/* ---------------- TOP MENTORS SECTION ---------------- */
@Composable
fun TopMentorsSection(
    mentors: List<MentorData>,
    title: String = "Top Mentors For You",
    onMentorClick: (MentorData) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        // SECTION TITLE
        Text(
            text = title,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(
                start = 16.dp,
                bottom = 12.dp
            )
        )

        // MENTOR LIST
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(mentors) { mentor ->
                MentorCardHorizontal(
                    mentor = mentor,
                    onClick = { onMentorClick(mentor) }
                )
            }
        }
    }
}

@Composable
fun MentorCardHorizontal(
    mentor: MentorData,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .width(160.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column {
            // MENTOR IMAGE SECTION
            Box(
                modifier = Modifier.fillMaxWidth()
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(mentor.imageUrl?.let { AuthApiClient.IMAGE_BASE_URL + it })
                        .crossfade(true)
                        .build(),
                    contentDescription = mentor.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .padding(13.dp)
                        .clip(RoundedCornerShape(16.dp))
                )

                // ONLINE STATUS INDICATOR
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = (-20).dp, y = (-20).dp)
                        .size(12.dp)
                        .background(
                            if (mentor.status.equals("online", ignoreCase = true))
                                Color(0xFF22C55E) else MaterialTheme.colorScheme.outline,
                            shape = RoundedCornerShape(50)
                        )
                        .border(
                            width = 2.dp,
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(50)
                        )
                )
            }

            // CARD CONTENT
            Column(
                modifier = Modifier.padding(16.dp, 0.dp, 16.dp, 16.dp)
            ) {
                // MENTOR SKILL / CATEGORY
                Text(
                    text = mentor.skill.firstOrNull() ?: "Mentor",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 4.dp)
                )

                // MENTOR NAME
                Text(
                    text = mentor.name ?: "Unknown Mentor",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                // RATING + AVAILABILITY ROW
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(id = R.drawable.star_2),
                            contentDescription = "Rating",
                            tint = Color.Unspecified,
                            modifier = Modifier.size(16.dp)
                        )

                        Spacer(modifier = Modifier.width(4.dp))

                        Text(
                            text = "%.1f".format(mentor.rating ?: 0.0),
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    val isOnline = mentor.status.equals("online", ignoreCase = true)
                    Text(
                        text = if (isOnline) "Online" else "Offline",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isOnline) Color(0xFF16A34A) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}