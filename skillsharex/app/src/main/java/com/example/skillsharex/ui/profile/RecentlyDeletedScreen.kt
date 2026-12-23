package com.example.skillsharex.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.skillsharex.model.RecentlyDeletedActionRequest
import com.example.skillsharex.model.RecentlyDeletedItem
import com.example.skillsharex.network.AuthApiClient
import com.example.skillsharex.utils.SessionManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentlyDeletedScreen(navController: NavController) {
    val context = LocalContext.current
    val session = remember(context) { SessionManager(context) }
    val userId = remember(session) { session.getUserId() }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var items by remember { mutableStateOf<List<RecentlyDeletedItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var pendingPermanentDelete by remember { mutableStateOf<RecentlyDeletedItem?>(null) }

    suspend fun refresh() {
        if (userId <= 0) {
            errorMessage = "Please log in to view recently deleted items."
            isLoading = false
            return
        }
        isLoading = true
        errorMessage = null
        try {
            val res = AuthApiClient.api.getRecentlyDeleted(userId)
            if (res.success) {
                items = res.data
            } else {
                errorMessage = res.message ?: "Unable to load recently deleted items."
            }
        } catch (_: Exception) {
            errorMessage = "Unable to load recently deleted items. Please check your connection."
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(userId) {
        refresh()
    }

    pendingPermanentDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingPermanentDelete = null },
            title = { Text("Permanently delete this item?") },
            text = {
                Text(
                    if (target.itemType == "course") {
                        "\"${target.title}\" will be permanently removed from your My Courses and Recently Deleted. Other users will not be affected."
                    } else {
                        "\"${target.title}\" will be permanently deleted and cannot be restored."
                    }
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    onClick = {
                        pendingPermanentDelete = null
                        scope.launch {
                            try {
                                val res = AuthApiClient.api.permanentlyDeleteItem(
                                    RecentlyDeletedActionRequest(
                                        userId = userId,
                                        itemType = target.itemType,
                                        itemId = target.itemId,
                                        courseType = target.courseType
                                    )
                                )
                                if (res.success) {
                                    items = items.filterNot {
                                        it.itemType == target.itemType &&
                                            it.itemId == target.itemId &&
                                            it.courseType == target.courseType
                                    }
                                    snackbarHostState.showSnackbar(res.message ?: "Item permanently deleted.")
                                } else {
                                    snackbarHostState.showSnackbar(res.message ?: "Could not delete item.")
                                }
                            } catch (_: Exception) {
                                snackbarHostState.showSnackbar("Network error while deleting item.")
                            }
                        }
                    }
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPermanentDelete = null }) {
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
                title = {
                    Text(
                        text = "Recently Deleted",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        when {
            isLoading && items.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            errorMessage != null && items.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = errorMessage ?: "Unable to load items.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp
                    )
                }
            }

            items.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "No recently deleted items",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Deleted Community posts and My Courses appear here.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = items,
                        key = { "${it.itemType}_${it.courseType.orEmpty()}_${it.itemId}" }
                    ) { item ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = item.label.ifBlank {
                                                if (item.itemType == "course") "Course" else "Community Post"
                                            },
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Text(
                                        text = "Deleted ${item.deletedAt.take(16)}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = item.title.ifBlank { "Untitled" },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )

                                if (item.contentPreview.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = item.contentPreview,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                try {
                                                    val res = AuthApiClient.api.restoreDeletedItem(
                                                        RecentlyDeletedActionRequest(
                                                            userId = userId,
                                                            itemType = item.itemType,
                                                            itemId = item.itemId,
                                                            courseType = item.courseType
                                                        )
                                                    )
                                                    if (res.success) {
                                                        items = items.filterNot {
                                                            it.itemType == item.itemType &&
                                                                it.itemId == item.itemId &&
                                                                it.courseType == item.courseType
                                                        }
                                                        val flag = if (item.itemType == "post") "community_refresh" else "courses_refresh"
                                                        navController.previousBackStackEntry
                                                            ?.savedStateHandle
                                                            ?.set(flag, true)
                                                        snackbarHostState.showSnackbar(res.message ?: "Item restored.")
                                                    } else {
                                                        snackbarHostState.showSnackbar(res.message ?: "Could not restore item.")
                                                    }
                                                } catch (_: Exception) {
                                                    snackbarHostState.showSnackbar("Network error while restoring item.")
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                    ) {
                                        Text("Restore", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }

                                    Spacer(Modifier.width(8.dp))

                                    Button(
                                        onClick = { pendingPermanentDelete = item },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.error,
                                            contentColor = MaterialTheme.colorScheme.onError
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                    ) {
                                        Text("Delete Forever", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
