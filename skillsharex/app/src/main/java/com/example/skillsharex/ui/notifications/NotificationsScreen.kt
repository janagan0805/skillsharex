package com.example.skillsharex.ui.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.skillsharex.model.MarkNotificationReadRequest
import com.example.skillsharex.model.NotificationItem
import com.example.skillsharex.navigation.Routes
import com.example.skillsharex.network.AuthApiClient
import com.example.skillsharex.utils.SessionManager
import kotlinx.coroutines.launch

private val HeaderPurple = Color(0xFF544DCA)

@Composable
fun NotificationsScreen(navController: NavController) {
    val context = LocalContext.current
    val session = remember(context) { SessionManager(context) }
    val userId = remember(session) { session.getUserId() }
    val scope = rememberCoroutineScope()

    var notifications by remember { mutableStateOf<List<NotificationItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun loadNotifications() {
        if (userId <= 0) {
            isLoading = false
            errorMsg = "Please log in to view notifications."
            return
        }
        scope.launch {
            isLoading = true
            errorMsg = null
            try {
                val res = AuthApiClient.api.getNotifications(userId)
                if (res.isSuccessful && res.body()?.success == true) {
                    notifications = res.body()?.data.orEmpty()
                } else {
                    errorMsg = res.body()?.message ?: "Unable to load notifications"
                }
            } catch (_: Exception) {
                errorMsg = "Network error while loading notifications"
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        loadNotifications()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // HEADER
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(HeaderPurple)
                .clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp))
                .padding(top = 24.dp, bottom = 20.dp, start = 20.dp, end = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier
                        .size(28.dp)
                        .clickable { navController.popBackStack() }
                )

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = "Notifications",
                    fontSize = 22.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )

                if (notifications.any { !it.is_read }) {
                    IconButton(
                        onClick = {
                            scope.launch {
                                try {
                                    AuthApiClient.api.markNotificationRead(
                                        MarkNotificationReadRequest(user_id = userId, mark_all = true)
                                    )
                                    notifications = notifications.map { it.copy(is_read = true) }
                                } catch (_: Exception) {
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Default.DoneAll, contentDescription = "Mark all read", tint = Color.White)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when {
            isLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = HeaderPurple)
                }
            }

            errorMsg != null -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(errorMsg ?: "Error", color = Color(0xFFDC2626))
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { loadNotifications() }) { Text("Retry") }
                    }
                }
            }

            notifications.isEmpty() -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "No notifications yet.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 15.sp
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(notifications, key = { it.id }) { notification ->
                        NotificationRowCard(
                            notification = notification,
                            onClick = {
                                if (!notification.is_read) {
                                    notifications = notifications.map {
                                        if (it.id == notification.id) it.copy(is_read = true) else it
                                    }
                                    scope.launch {
                                        try {
                                            AuthApiClient.api.markNotificationRead(
                                                MarkNotificationReadRequest(
                                                    user_id = userId,
                                                    notification_id = notification.id
                                                )
                                            )
                                        } catch (_: Exception) {
                                        }
                                    }
                                }
                                // Deep-link to target screen if present (including My Learnings & Mentor Approvals)
                                val tid = notification.target_id
                                when (notification.target_type) {
                                    "course" -> if (tid != null && tid > 0) navController.navigate("${Routes.COURSE_DETAIL}/$tid")
                                    "mentor" -> if (tid != null && tid > 0) navController.navigate("${Routes.MENTOR_DETAIL}/$tid")
                                    "session" -> navController.navigate(Routes.MY_LEARNINGS)
                                    "learning_detail" -> if (tid != null && tid > 0) navController.navigate("${Routes.LEARNING_DETAIL}/$tid")
                                    "topic_approval" -> navController.navigate(Routes.MENTOR_APPROVALS)
                                    "post_detail" -> if (tid != null && tid > 0) navController.navigate("${Routes.POST_DETAIL}/$tid")
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationRowCard(
    notification: NotificationItem,
    onClick: () -> Unit
) {
    val bgColor = if (notification.is_read) {
        MaterialTheme.colorScheme.surface
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            if (!notification.is_read) {
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp, end = 10.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(HeaderPurple)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = notification.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = notification.message,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = notification.created_at,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
