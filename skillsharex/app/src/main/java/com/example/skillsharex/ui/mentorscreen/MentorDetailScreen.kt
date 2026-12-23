package com.example.skillsharex.ui.mentorscreen

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.skillsharex.R
import com.example.skillsharex.model.CourseData
import com.example.skillsharex.viewmodel.MentorDetailViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MentorDetailScreen(
    navController: NavController,
    mentorId: Int,
    viewModel: MentorDetailViewModel = viewModel()
) {
    LaunchedEffect(mentorId) {
        viewModel.loadMentorData(mentorId)
    }

    val context = LocalContext.current

    fun openWhatsAppChat(context: Context, rawPhone: String?) {
        val digits = rawPhone?.filter { it.isDigit() }.orEmpty()
        if (digits.isEmpty()) {
            Toast.makeText(context, "Mentor phone number is not available", Toast.LENGTH_SHORT).show()
            return
        }
        val whatsappNumber = if (digits.length == 10) "91$digits" else digits
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$whatsappNumber"))
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "WhatsApp not installed", Toast.LENGTH_SHORT).show()
        }
    }

    fun openDialer(context: Context, rawPhone: String?) {
        val cleanPhone = rawPhone?.trim().orEmpty()
        if (cleanPhone.none { it.isDigit() }) {
            Toast.makeText(context, "Mentor phone number is not available", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanPhone"))
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "Unable to open phone dialer", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Mentor Profile",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF544DCA),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        },
        bottomBar = {
            viewModel.mentor?.let { mentor ->
                MentorActionBar(
                    onChatClick = {
                        openWhatsAppChat(context, mentor.phone)
                    },
                    onCallClick = {
                        openDialer(context, mentor.phone)
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                viewModel.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color(0xFF544DCA))
                    }
                }

                viewModel.errorMessage != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = viewModel.errorMessage ?: "An unexpected error occurred",
                                color = Color.Red,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = { viewModel.loadMentorData(mentorId) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF544DCA))
                            ) {
                                Text("Retry", color = Color.White)
                            }
                        }
                    }
                }

                viewModel.mentor != null -> {
                    val mentor = viewModel.mentor!!
                    val mentorName = mentor.name?.takeIf { it.isNotBlank() } ?: "Unknown Mentor"
                    val isOnline = mentor.status.equals("online", ignoreCase = true)
                    val imageUrl = resolveMentorImageUrl(mentor.image)
                    val expertise = mentor.expertiseList.orEmpty()
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .ifEmpty {
                            mentor.skill?.trim()?.takeIf { it.isNotEmpty() }?.let { listOf(it) }
                                ?: emptyList()
                        }
                    val primarySkillText = mentor.skill?.trim()?.takeIf { it.isNotEmpty() }
                        ?: expertise.firstOrNull()
                    val activeCourses = viewModel.mentorCourses.filter {
                        it.status.equals("active", ignoreCase = true)
                    }
                    val inactiveCourses = viewModel.mentorCourses.filter {
                        !it.status.equals("active", ignoreCase = true)
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(bottom = 32.dp)
                    ) {
                        /* -------- PROFILE SECTION -------- */
                        item {
                            Spacer(Modifier.height(32.dp))
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(modifier = Modifier.size(130.dp)) {
                                    Surface(
                                        shape = CircleShape,
                                        tonalElevation = 6.dp,
                                        shadowElevation = 8.dp,
                                        color = Color.Transparent
                                    ) {
                                        if (imageUrl != null) {
                                            SubcomposeAsyncImage(
                                                model = ImageRequest.Builder(LocalContext.current)
                                                    .data(imageUrl)
                                                    .crossfade(true)
                                                    .build(),
                                                loading = {
                                                    Box(
                                                        Modifier
                                                            .fillMaxSize()
                                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        CircularProgressIndicator(
                                                            modifier = Modifier.size(24.dp),
                                                            color = Color(0xFF544DCA)
                                                        )
                                                    }
                                                },
                                                error = {
                                                    MentorAvatarPlaceholder(
                                                        name = mentorName,
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .border(5.dp, Color.White, CircleShape)
                                                    )
                                                },
                                                contentDescription = mentorName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(130.dp)
                                                    .clip(CircleShape)
                                                    .border(5.dp, Color.White, CircleShape)
                                            )
                                        } else {
                                            MentorAvatarPlaceholder(
                                                name = mentorName,
                                                modifier = Modifier
                                                    .size(130.dp)
                                                    .clip(CircleShape)
                                                    .border(5.dp, Color.White, CircleShape)
                                            )
                                        }
                                    }

                                    // Online / Offline Status Indicator
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .offset(x = (-12).dp, y = (-12).dp)
                                            .size(18.dp)
                                            .background(
                                                if (isOnline) Color(0xFF22C55E) else MaterialTheme.colorScheme.outline,
                                                CircleShape
                                            )
                                            .border(3.dp, MaterialTheme.colorScheme.background, CircleShape)
                                    )
                                }

                                Spacer(Modifier.height(20.dp))
                                Text(
                                    text = mentorName,
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(6.dp))

                                // Availability Status Pill
                                Surface(
                                    color = if (isOnline) Color(0xFF22C55E).copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Text(
                                        text = if (isOnline) "Online" else "Offline",
                                        color = if (isOnline) Color(0xFF22C55E) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }

                                if (primarySkillText != null) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = primarySkillText,
                                        fontSize = 16.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }

                                Spacer(Modifier.height(16.dp))

                                Card(
                                    shape = RoundedCornerShape(24.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    elevation = CardDefaults.cardElevation(2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            painterResource(R.drawable.star_2),
                                            contentDescription = null,
                                            tint = Color.Unspecified,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "%.1f".format(mentor.rating ?: 0.0),
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            " (${mentor.ratingCount ?: 0} reviews)",
                                            fontSize = 16.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(Modifier.height(32.dp))
                            }
                        }

                        /* -------- ABOUT SECTION -------- */
                        item {
                            Text(
                                "About Mentor",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )
                            Text(
                                mentor.bio?.takeIf { it.isNotBlank() } ?: "No bio available.",
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 24.sp
                            )
                            if ((mentor.experienceYears ?: 0) > 0) {
                                Spacer(Modifier.height(8.dp))
                                val years = mentor.experienceYears ?: 0
                                Text(
                                    text = "$years ${if (years == 1) "year" else "years"} on SkillShareX",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF544DCA)
                                )
                            }
                            Spacer(Modifier.height(32.dp))
                        }

                        /* -------- SKILLS SECTION -------- */
                        if (expertise.isNotEmpty()) {
                            item {
                                Text(
                                    "Skills & Expertise",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.padding(bottom = 16.dp)
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(expertise) { skill ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(20.dp)
                                        ) {
                                            Text(
                                                skill,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(32.dp))
                            }
                        }

                        /* -------- COURSES SECTION -------- */
                        if (viewModel.mentorCourses.isNotEmpty()) {
                            item {
                                Text(
                                    "Courses by This Mentor",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.padding(bottom = 24.dp)
                                )
                            }

                            if (activeCourses.isNotEmpty()) {
                                item {
                                    Text(
                                        "Active Courses",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.padding(bottom = 16.dp)
                                    )
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        contentPadding = PaddingValues(bottom = 8.dp)
                                    ) {
                                        items(activeCourses) { course ->
                                            CourseCard(
                                                course = course,
                                                isActive = true,
                                                onClick = { navController.navigate("courseDetail/${course.id}") }
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(24.dp))
                                }
                            }

                            if (inactiveCourses.isNotEmpty()) {
                                item {
                                    Text(
                                        "Inactive Courses",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.padding(bottom = 16.dp)
                                    )
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        contentPadding = PaddingValues(bottom = 8.dp)
                                    ) {
                                        items(inactiveCourses) { course ->
                                            CourseCard(
                                                course = course,
                                                isActive = false,
                                                onClick = { navController.navigate("courseDetail/${course.id}") }
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(24.dp))
                                }
                            }
                        }
                    }
                }

                else -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Mentor details not found.")
                    }
                }
            }
        }
    }
}

@Composable
fun CourseCard(course: CourseData, isActive: Boolean, onClick: () -> Unit) {
    val coverUrl = resolveMentorImageUrl(course.cover_image)
    val courseTitle = (course.course_name as String?)?.takeIf { it.isNotBlank() } ?: "Untitled Course"
    val courseRating = (course.rating as Double?) ?: 0.0
    val courseRatingCount = (course.rating_count as Int?) ?: 0

    Card(
        modifier = Modifier
            .width(260.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth()) {
                if (coverUrl != null) {
                    SubcomposeAsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(coverUrl)
                            .crossfade(true)
                            .build(),
                        loading = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        error = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("No Image", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            }
                        },
                        contentDescription = courseTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No Image", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                }

                Surface(
                    color = if (isActive) Color(0xFF22C55E) else MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .padding(10.dp)
                        .align(Alignment.TopEnd)
                ) {
                    Text(
                        if (isActive) "ACTIVE" else "INACTIVE",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    courseTitle,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painterResource(R.drawable.star_2),
                        contentDescription = null,
                        tint = Color.Unspecified,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "%.1f".format(courseRating),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        " ($courseRatingCount)",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun MentorActionBar(onChatClick: () -> Unit, onCallClick: () -> Unit) {
    Surface(tonalElevation = 6.dp, shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Button(
                onClick = onChatClick,
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF544DCA))
            ) {
                Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Chat", fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }
            OutlinedButton(
                onClick = onCallClick,
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                border = ButtonDefaults.outlinedButtonBorder.copy(width = 1.5.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF544DCA))
            ) {
                Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Call", fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}
