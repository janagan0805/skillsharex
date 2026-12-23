package com.example.skillsharex.ui.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import coil.request.ImageRequest
import com.example.skillsharex.R
import com.example.skillsharex.model.CourseData
import com.example.skillsharex.model.EnrolledCourseItem
import com.example.skillsharex.navigation.Routes
import com.example.skillsharex.network.AuthApiClient
import com.example.skillsharex.utils.SessionManager
import com.example.skillsharex.viewmodel.UserCourseViewModel
import kotlinx.coroutines.launch

private data class PendingCourseDelete(
    val courseId: Int,
    val title: String,
    val courseType: String // "enrolled" or "created"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserCourseScreen(
    navController: NavController,
    viewModel: UserCourseViewModel = viewModel()
) {
    val context = LocalContext.current
    val session = remember(context) { SessionManager(context) }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var enrolledCourses by remember { mutableStateOf<List<EnrolledCourseItem>>(emptyList()) }
    var isLoadingEnrolled by remember { mutableStateOf(true) }
    var pendingDelete by remember { mutableStateOf<PendingCourseDelete?>(null) }

    suspend fun loadEnrolled() {
        val uid = session.getUserId()
        if (uid > 0) {
            try {
                val res = AuthApiClient.api.getEnrolledCourses(uid)
                if (res.isSuccessful && res.body()?.success == true) {
                    enrolledCourses = res.body()?.data.orEmpty()
                }
            } catch (_: Exception) {
            }
        }
        isLoadingEnrolled = false
    }

    LaunchedEffect(Unit) {
        viewModel.initSession(context)
        viewModel.loadMyCourses()
        loadEnrolled()
    }

    val savedStateHandle = navController.currentBackStackEntry?.savedStateHandle
    LaunchedEffect(savedStateHandle) {
        savedStateHandle
            ?.getStateFlow("courses_refresh", false)
            ?.collect { refresh ->
                if (refresh) {
                    viewModel.initSession(context)
                    viewModel.loadMyCourses()
                    loadEnrolled()
                    savedStateHandle["courses_refresh"] = false
                }
            }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Remove from My Courses?") },
            text = {
                Text("\"${target.title}\" will be moved to Recently Deleted. The shared course and other users will not be affected.")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    onClick = {
                        pendingDelete = null
                        viewModel.deleteMyCourse(target.courseId, target.courseType) { ok, msg ->
                            if (ok && target.courseType == "enrolled") {
                                enrolledCourses = enrolledCourses.filterNot { it.id == target.courseId }
                            }
                            scope.launch {
                                val result = snackbarHostState.showSnackbar(
                                    message = msg,
                                    actionLabel = if (ok) "View" else null,
                                    duration = SnackbarDuration.Short
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    navController.navigate(Routes.RECENTLY_DELETED)
                                }
                            }
                        }
                    }
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("My Courses") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { navController.navigate(Routes.RECENTLY_DELETED) }) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Recently Deleted",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { navController.navigate("create_course") }
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Course")
            }
        }
    ) { padding ->
        when {
            viewModel.isLoading && isLoadingEnrolled -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            viewModel.myCourses.isEmpty() && enrolledCourses.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No created or enrolled courses yet.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    if (enrolledCourses.isNotEmpty()) {
                        item {
                            Text(
                                text = "Enrolled Courses",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(enrolledCourses, key = { it.enrollment_id }) { item ->
                                    EnrolledCourseCard(
                                        course = item,
                                        onClick = {
                                            navController.navigate("${Routes.ENROLLED_COURSE}/${item.id}")
                                        },
                                        onDeleteClick = {
                                            pendingDelete = PendingCourseDelete(
                                                courseId = item.id,
                                                title = item.course_name,
                                                courseType = "enrolled"
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (viewModel.activeCourses.isNotEmpty()) {
                        item {
                            CourseHorizontalSection(
                                title = "Active Created Courses",
                                courses = viewModel.activeCourses,
                                onCourseClick = { course ->
                                    navController.navigate("edit_course/${course.id}")
                                },
                                onDeleteClick = { course ->
                                    pendingDelete = PendingCourseDelete(
                                        courseId = course.id,
                                        title = course.course_name,
                                        courseType = "created"
                                    )
                                }
                            )
                        }
                    }

                    if (viewModel.inactiveCourses.isNotEmpty()) {
                        item {
                            CourseHorizontalSection(
                                title = "Inactive Created Courses",
                                courses = viewModel.inactiveCourses,
                                onCourseClick = { course ->
                                    navController.navigate("edit_course/${course.id}")
                                },
                                onDeleteClick = { course ->
                                    pendingDelete = PendingCourseDelete(
                                        courseId = course.id,
                                        title = course.course_name,
                                        courseType = "created"
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EnrolledCourseCard(
    course: EnrolledCourseItem,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val coverUrl = course.cover_image?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) }
        ?.let { AuthApiClient.IMAGE_BASE_URL + it.trimStart('/') }

    Card(
        modifier = Modifier
            .width(190.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(coverUrl)
                    .crossfade(true)
                    .build(),
                placeholder = painterResource(id = R.drawable.android),
                error = painterResource(id = R.drawable.android),
                contentDescription = course.course_name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(110.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = course.course_name,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = course.enrollment_status.uppercase(),
                        fontSize = 11.sp,
                        color = Color(0xFF15803D),
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Course options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Remove from My Courses", color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                onDeleteClick()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CourseHorizontalSection(
    title: String,
    courses: List<CourseData>,
    onCourseClick: (CourseData) -> Unit,
    onDeleteClick: (CourseData) -> Unit
) {
    if (courses.isEmpty()) return

    Text(
        text = title,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(bottom = 10.dp)
    )

    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(courses, key = { it.id }) { course ->
            CourseCard(
                course = course,
                onClick = { onCourseClick(course) },
                onDeleteClick = { onDeleteClick(course) }
            )
        }
    }
}

@Composable
fun CourseCard(
    course: CourseData,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit = {}
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .width(180.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(course.cover_image?.let { AuthApiClient.IMAGE_BASE_URL + it.trimStart('/') })
                    .crossfade(true)
                    .build(),
                placeholder = painterResource(id = R.drawable.android),
                error = painterResource(id = R.drawable.android),
                contentDescription = course.course_name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(110.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = course.course_name,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Course options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Remove from My Courses", color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                onDeleteClick()
                            }
                        )
                    }
                }
            }
        }
    }
}
