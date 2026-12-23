package com.example.skillsharex.ui.course

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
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
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.skillsharex.R
import com.example.skillsharex.navigation.Routes
import com.example.skillsharex.network.AuthApiClient
import com.example.skillsharex.utils.SessionManager
import com.example.skillsharex.viewmodel.CourseDetailViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseDetailScreen(
    navController: NavController,
    viewModel: CourseDetailViewModel = viewModel()
) {
    val context = LocalContext.current
    val sessionManager = remember(context) { SessionManager(context) }
    val loggedInUserId = remember(sessionManager) { sessionManager.getUserId() }

    val courseId = navController.currentBackStackEntry?.arguments?.getInt("courseId") ?: return
    val tabTitles = listOf("Overview", "Reviews")
    var selectedTab by remember { mutableIntStateOf(0) }

    val isReviewsEnabled = true

    val isActive = viewModel.courseDetail?.status.equals("active", ignoreCase = true)

    var newReviewComment by remember { mutableStateOf("") }
    var newReviewRating by remember { mutableFloatStateOf(5f) }

    LaunchedEffect(courseId, loggedInUserId) {
        viewModel.loadCourseDetail(courseId, loggedInUserId)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Course Details",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            // BOTTOM CTA — Free peer-to-peer enrollment (strictly blocked for course owner)
            val isOwner = viewModel.courseDetail?.mentor?.id == loggedInUserId && loggedInUserId > 0
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp
            ) {
                if (isOwner) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "You cannot enroll in your own course.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                        )
                    }
                } else {
                    Button(
                        enabled = (isActive || viewModel.isEnrolled) && !viewModel.isEnrolling,
                        onClick = {
                            if (viewModel.isEnrolled) {
                                navController.navigate("${Routes.ENROLLED_COURSE}/$courseId")
                            } else {
                                viewModel.enrollInCourse(
                                    context = context,
                                    userId = loggedInUserId,
                                    courseId = courseId,
                                    onSuccess = {
                                        navController.navigate("${Routes.ENROLLED_COURSE}/$courseId")
                                    }
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (viewModel.isEnrolled) Color(0xFF15803D) else Color(0xFF544DCA)
                        )
                    ) {
                        Text(
                            text = when {
                                viewModel.isEnrolling -> "Enrolling..."
                                viewModel.isEnrolled -> "Enrolled • Open Course"
                                !isActive -> "Course Currently Inactive"
                                else -> "Enroll for Free"
                            },
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        when {
            viewModel.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            viewModel.errorMessage != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Text(viewModel.errorMessage ?: "Error")
                }
            }

            else -> {
                val course = viewModel.courseDetail ?: return@Scaffold

                LazyColumn(
                    modifier = Modifier
                        .padding(paddingValues)
                        .fillMaxSize()
                ) {
                    // HERO COURSE IMAGE
                    item {

                        val heroShape = RoundedCornerShape(
                            bottomStart = 24.dp,
                            bottomEnd = 24.dp
                        )
                        Box(
                            modifier = Modifier.fillMaxWidth().clip(heroShape)
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(course.cover_image?.let { AuthApiClient.IMAGE_BASE_URL + it })
                                    .crossfade(true)
                                    .build(),
                                contentDescription = course.course_name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(240.dp)
                                    .clip(
                                        RoundedCornerShape(
                                            bottomStart = 32.dp,
                                            bottomEnd = 32.dp
                                        )
                                    )
                            )

                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Black.copy(alpha = 0.75f),
                                                Color.Transparent
                                            ),
                                            startY = Float.POSITIVE_INFINITY,
                                            endY = 0f
                                        )
                                    )
                            )

                            // ACTIVE BADGE
//                            Surface(
//                                color = Color(0xFF22C55E),
//                                shape = RoundedCornerShape(12.dp),
//                                modifier = Modifier
//                                    .padding(start = 16.dp, top = 16.dp)
//                                    .align(Alignment.BottomStart)
//                            ) {
//                                Text(
//                                    text = "ACTIVE",
//                                    color = Color.White,
//                                    fontSize = 11.sp,
//                                    fontWeight = FontWeight.Bold,
//                                    modifier = Modifier.padding(
//                                        horizontal = 10.dp,
//                                        vertical = 5.dp
//                                    )
//                                )
//                            }

                            // COURSE TITLE & RATING OVERLAY // ACTIVE BADGE
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(start = 24.dp, bottom = 24.dp)
                            ) {

                                // Status badge
                                Surface(
                                    color = if (isActive) Color(0xFF22C55E) else Color(0xFF9CA3AF),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.padding(
                                        horizontal = 0.dp,
                                        vertical = 10.dp
                                    )
                                ) {
                                    Text(
                                        text = if (isActive) "ACTIVE" else "INACTIVE",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(
                                            horizontal = 10.dp,
                                            vertical = 5.dp
                                        )
                                    )
                                }

                                Text(
                                    text = course.course_name,
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                // RATING ROW
                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.star_2),
                                        contentDescription = "Rating",
                                        tint = Color(0xFFFACC15),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${course.rating} · ${course.rating_count} reviews",
                                        fontSize = 14.sp,
                                        color = Color.White,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    // MENTOR INFO CARD
                    item {
                        Card(
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 20.dp)
                                .fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {

                                // MENTOR AVATAR WITH ONLINE INDICATOR
                                Box(
                                    modifier = Modifier.size(56.dp)
                                ) {

                                    SubcomposeAsyncImage(
                                        model = ImageRequest.Builder(LocalContext.current)
                                            .data(
                                                course.mentor?.image?.let {
                                                    AuthApiClient.IMAGE_BASE_URL + it
                                                }
                                            )
                                            .crossfade(true)
                                            .build(),

                                        loading = {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(24.dp)
                                            )
                                        },

                                        contentDescription = course.mentor?.name,

                                        contentScale = ContentScale.Crop,

                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(CircleShape)
                                    )

                                    // ONLINE INDICATOR
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .background(
                                                if (course.mentor.status.equals("online", ignoreCase = true))
                                                    Color(0xFF22C55E) else Color.Gray,
                                                shape = CircleShape
                                            )
                                            .align(Alignment.BottomEnd)
                                            .border(
                                                width = 2.dp,
                                                color = Color.White,
                                                shape = RoundedCornerShape(50)
                                            )
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                // MENTOR INFO
                                Column(
                                    modifier = Modifier.weight(1f)
                                ) {

                                    Text(
                                        text = course.mentor.name?.takeIf { it.isNotBlank() } ?: "Unknown Mentor",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )

                                    Text(
                                        text = if (course.mentor.status.equals("online", ignoreCase = true))
                                            "Course Mentor • Online" else "Course Mentor • Offline",
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                // VIEW PROFILE BUTTON
                                TextButton(
                                    onClick = {

                                        course.mentor?.id?.let { mentorId ->
                                            navController.navigate("mentorDetail/$mentorId")
                                        }

                                    }
                                ) {
                                    Text(
                                        text = "View Profile",
                                        color = Color(0xFF544DCA),
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                    // TAB BAR
                    item {
                        TabRow(
                            selectedTabIndex = selectedTab,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .fillMaxWidth(),
                            indicator = { tabPositions ->
                                if (selectedTab in tabPositions.indices) {
                                    TabRowDefaults.Indicator(
                                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                        height = 3.dp,
                                        color = Color(0xFF544DCA)
                                    )
                                }
                            },
                            divider = {}
                        ) {
                            tabTitles.forEachIndexed { index, title ->

                                val enabled = when (index) {
                                    1 -> isReviewsEnabled
                                    else -> true
                                }

                                Tab(
                                    selected = selectedTab == index,
                                    enabled = enabled,
                                    onClick = {
                                        if (enabled) selectedTab = index
                                    },
                                    text = {
                                        Text(
                                            text = title,
                                            color = when {
                                                !enabled -> Color(0xFF9CA3AF) // disabled gray
                                                selectedTab == index -> Color(0xFF544DCA)
                                                else -> Color(0xFF6B7280)
                                            },
                                            fontWeight = if (selectedTab == index && enabled)
                                                FontWeight.SemiBold
                                            else
                                                FontWeight.Normal
                                        )
                                    }
                                )
                            }
                        }
                    }

                    // TAB CONTENT
                    when (selectedTab) {
                        0 -> { // OVERVIEW TAB — Dynamic DB-stored Gemini AI course details
                            val ai = course.ai_details
                            val overviewText = ai?.overview?.takeIf { it.isNotBlank() }
                                ?: course.description?.takeIf { it.isNotBlank() }
                                ?: "Course overview is not available yet."
                            val detailText = ai?.detailed_description?.takeIf { it.isNotBlank() }
                            val learnPoints = ai?.what_you_learn.orEmpty().filter { it.isNotBlank() }
                            val skillsCovered = ai?.skills_covered.orEmpty().filter { it.isNotBlank() }
                            val prerequisites = ai?.prerequisites.orEmpty().filter { it.isNotBlank() }
                            val topics = ai?.learning_topics.orEmpty().filter { it.isNotBlank() }
                            val outcomes = ai?.expected_outcomes.orEmpty().filter { it.isNotBlank() }

                            // Overview & Detailed Description
                            item {
                                Column(
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    Text(
                                        text = "About this course",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.padding(bottom = 12.dp)
                                    )
                                    Text(
                                        text = overviewText,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        lineHeight = 22.sp
                                    )
                                    if (detailText != null && detailText != overviewText) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = detailText,
                                            fontSize = 14.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            lineHeight = 22.sp
                                        )
                                    }
                                    if (ai?.ai_status == "failed") {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = ai.ai_error?.takeIf { it.isNotBlank() }
                                                ?: "Detailed AI insights could not be loaded right now.",
                                            fontSize = 12.sp,
                                            color = Color(0xFFDC2626)
                                        )
                                        TextButton(
                                            onClick = { viewModel.loadCourseDetail(course.id) }
                                        ) {
                                            Text("Retry loading details")
                                        }
                                    }
                                }
                            }

                            // What you'll learn
                            if (learnPoints.isNotEmpty()) {
                                item {
                                    Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                                        Text(
                                            text = "What you'll learn",
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            modifier = Modifier.padding(bottom = 16.dp)
                                        )
                                        learnPoints.forEach { point ->
                                            Row(
                                                verticalAlignment = Alignment.Top,
                                                modifier = Modifier.padding(bottom = 12.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.CheckCircle,
                                                    contentDescription = "Check",
                                                    tint = Color(0xFF22C55E),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Text(
                                                    text = point,
                                                    fontSize = 14.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Skills covered — clean text-only wrapping chips (no individual skill images)
                            if (skillsCovered.isNotEmpty()) {
                                item {
                                    @OptIn(ExperimentalLayoutApi::class)
                                    Column(modifier = Modifier.padding(24.dp)) {
                                        Text(
                                            text = "Skills covered",
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            modifier = Modifier.padding(bottom = 12.dp)
                                        )
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            skillsCovered.forEach { skill ->
                                                SkillChip(skill)
                                            }
                                        }
                                    }
                                }
                            }

                            // Course meta card (Level, Duration, Language)
                            item {
                                Card(
                                    modifier = Modifier
                                        .padding(horizontal = 24.dp, vertical = 8.dp)
                                        .fillMaxWidth(),
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                                ) {
                                    Column(modifier = Modifier.padding(20.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Level", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                ai?.level?.takeIf { it.isNotBlank() } ?: "Not specified",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(12.dp))
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Duration", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                ai?.duration?.takeIf { it.isNotBlank() } ?: "Self-paced",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(12.dp))
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Language", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                ai?.language?.takeIf { it.isNotBlank() } ?: "English",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }

                            // Prerequisites
                            if (prerequisites.isNotEmpty()) {
                                item {
                                    Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
                                        Text(
                                            "Prerequisites",
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            modifier = Modifier.padding(bottom = 8.dp)
                                        )
                                        prerequisites.forEach { prereq ->
                                            Text(
                                                "• $prereq",
                                                fontSize = 14.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(bottom = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Key learning topics
                            if (topics.isNotEmpty()) {
                                item {
                                    Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
                                        Text(
                                            "Key Learning Topics",
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            modifier = Modifier.padding(bottom = 8.dp)
                                        )
                                        topics.forEachIndexed { idx, topic ->
                                            Text(
                                                "${idx + 1}. $topic",
                                                fontSize = 14.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(bottom = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Expected outcomes
                            if (outcomes.isNotEmpty()) {
                                item {
                                    Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
                                        Text(
                                            "Expected Outcomes",
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            modifier = Modifier.padding(bottom = 8.dp)
                                        )
                                        outcomes.forEach { outcome ->
                                            Text(
                                                "• $outcome",
                                                fontSize = 14.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(bottom = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        1 -> { // REVIEWS TAB — Real reviews + submission saved to MySQL
                            item {
                                Card(
                                    modifier = Modifier
                                        .padding(horizontal = 24.dp, vertical = 12.dp)
                                        .fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text(
                                            "Write a Review",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                "Rating: ${newReviewRating.toInt()}/5",
                                                fontSize = 13.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Slider(
                                                value = newReviewRating,
                                                onValueChange = { newReviewRating = it },
                                                valueRange = 1f..5f,
                                                steps = 3,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        OutlinedTextField(
                                            value = newReviewComment,
                                            onValueChange = { newReviewComment = it },
                                            label = { Text("Share your feedback") },
                                            modifier = Modifier.fillMaxWidth(),
                                            minLines = 2
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Button(
                                            onClick = {
                                                viewModel.submitReview(
                                                    context = context,
                                                    reviewerId = loggedInUserId,
                                                    mentorId = course.mentor.id,
                                                    rating = newReviewRating,
                                                    comment = newReviewComment,
                                                    onSuccess = {
                                                        newReviewComment = ""
                                                        newReviewRating = 5f
                                                    }
                                                )
                                            },
                                            enabled = !viewModel.isSubmittingReview,
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF544DCA))
                                        ) {
                                            Text(
                                                if (viewModel.isSubmittingReview) "Submitting..." else "Submit Review",
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }

                            val reviews = viewModel.mentorReviews
                            if (reviews.isEmpty()) {
                                item {
                                    Text(
                                        "No reviews yet. Be the first to review!",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                                    )
                                }
                            } else {
                                items(reviews, key = { it.id }) { rev ->
                                    ReviewCard(
                                        review = ReviewData(
                                            reviewerName = rev.reviewer_name ?: "Learner",
                                            date = rev.created_at ?: "",
                                            rating = rev.rating.toInt().coerceIn(1, 5),
                                            reviewText = rev.comment
                                        )
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                }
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
}

@Composable
fun SkillChip(skill: String) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(
            text = skill,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

data class ReviewData(
    val reviewerName: String,
    val date: String,
    val rating: Int,
    val reviewText: String
)

@Composable
fun ReviewCard(review: ReviewData) {
    Card(
        modifier = Modifier
            .padding(horizontal = 24.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            // REVIEWER HEADER
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                // AVATAR
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, shape = CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = review.reviewerName.take(2).uppercase(),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // REVIEWER INFO
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = review.reviewerName,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = review.date,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // STAR RATING
                    Row {
                        repeat(5) { index ->
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = "Star",
                                tint = if (index < review.rating) Color(0xFFFACC15) else MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // REVIEW TEXT
            Text(
                text = review.reviewText,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 22.sp
            )
        }
    }
}
