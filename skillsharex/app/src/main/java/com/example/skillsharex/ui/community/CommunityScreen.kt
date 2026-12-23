package com.example.skillsharex.ui.community

import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.skillsharex.model.community.CommunityPost
import com.example.skillsharex.navigation.Routes
import com.example.skillsharex.network.AuthApiClient
import com.example.skillsharex.utils.SessionManager
import com.example.skillsharex.viewmodel.community.CommunityViewModel
import com.google.accompanist.swiperefresh.SwipeRefresh
import com.google.accompanist.swiperefresh.rememberSwipeRefreshState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal fun formatCommunityTimestamp(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    // Convert ISO-8601 "2026-04-01T13:32:30+02:00" to crisp "2026-04-01 · 13:32"
    return if (raw.length >= 16 && raw.contains("T")) {
        "${raw.substring(0, 10)} · ${raw.substring(11, 16)}"
    } else {
        raw.take(16)
    }
}

private fun sharePost(context: Context, post: CommunityPost) {
    val shareText = buildString {
        append(post.postTitle)
        if (!post.postContent.isNullOrBlank()) {
            append("\n\n").append(post.postContent)
        }
        append("\n\n— Shared on SkillShareX by ${post.userName}")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Share post"))
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CommunityScreen(
    navController: NavController,
    viewModel: CommunityViewModel = viewModel()
) {
    val context = LocalContext.current
    val session = remember(context) { SessionManager(context) }
    val currentUserId = remember(session) { session.getUserId() }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var didInitialBottomScroll by remember { mutableStateOf(false) }
    var postPendingDelete by remember { mutableStateOf<CommunityPost?>(null) }
    var topMenuExpanded by remember { mutableStateOf(false) }

    val filteredPosts = remember(viewModel.feedPosts, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) viewModel.feedPosts
        else viewModel.feedPosts.filter { post ->
            post.postTitle.contains(q, ignoreCase = true) ||
                post.postContent.orEmpty().contains(q, ignoreCase = true) ||
                post.userName.contains(q, ignoreCase = true) ||
                post.postType.contains(q, ignoreCase = true)
        }
    }

    // Track whether the user is currently near the bottom (newest posts)
    val isNearBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            total == 0 || lastVisible >= (total - 2)
        }
    }

    // Clear "new posts" pill automatically once user scrolls to bottom
    LaunchedEffect(isNearBottom) {
        if (isNearBottom && viewModel.newPostsCount > 0) {
            viewModel.clearNewPostsIndicator()
        }
    }

    // Auto-scroll to bottom (latest post) on initial load
    LaunchedEffect(filteredPosts.size) {
        if (!didInitialBottomScroll && filteredPosts.isNotEmpty()) {
            listState.scrollToItem(filteredPosts.lastIndex)
            didInitialBottomScroll = true
        }
    }

    // Auto-scroll when a new post arrives ONLY if user is already near the bottom
    LaunchedEffect(viewModel.newPostsArrivalToken) {
        if (viewModel.newPostsArrivalToken > 0 && isNearBottom && filteredPosts.isNotEmpty()) {
            listState.animateScrollToItem(filteredPosts.lastIndex)
            viewModel.clearNewPostsIndicator()
        }
    }

    // Automatically refresh when returning to Community and poll every 15s while visibly resumed
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, context) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.loadCommunityFeed(context, force = true)
            while (true) {
                delay(15_000L)
                viewModel.loadCommunityFeed(context, force = true)
            }
        }
    }

    // Handle post-create refresh immediately & scroll to newest post at bottom
    val savedStateHandle = navController.currentBackStackEntry?.savedStateHandle
    LaunchedEffect(savedStateHandle) {
        savedStateHandle
            ?.getStateFlow("community_refresh", false)
            ?.collect { shouldRefresh ->
                if (shouldRefresh) {
                    viewModel.loadCommunityFeed(context, force = true)
                    savedStateHandle["community_refresh"] = false
                    if (viewModel.feedPosts.isNotEmpty()) {
                        scope.launch {
                            delay(300L)
                            if (filteredPosts.isNotEmpty()) {
                                listState.animateScrollToItem(filteredPosts.lastIndex)
                            }
                        }
                    }
                }
            }
    }

    val swipeRefreshState = rememberSwipeRefreshState(
        isRefreshing = viewModel.isLoading && viewModel.feedPosts.isNotEmpty()
    )

    postPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { postPendingDelete = null },
            title = { Text("Delete this post for everyone?") },
            text = {
                Text("This post will be removed for all users. Nobody will be able to view it again.")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    onClick = {
                        postPendingDelete = null
                        viewModel.deletePostForEveryone(context, target) { _, msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    }
                ) {
                    Text("Delete for Everyone")
                }
            },
            dismissButton = {
                TextButton(onClick = { postPendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Community",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        showSearch = !showSearch
                        if (!showSearch) searchQuery = ""
                    }) {
                        Icon(
                            imageVector = if (showSearch) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = "Search Community",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = { navController.navigate(Routes.NOTIFICATIONS) }) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Notifications",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Box {
                        IconButton(onClick = { topMenuExpanded = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "More options",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        DropdownMenu(
                            expanded = topMenuExpanded,
                            onDismissRequest = { topMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Hidden Posts") },
                                onClick = {
                                    topMenuExpanded = false
                                    navController.navigate(Routes.HIDDEN_POSTS)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Recently Deleted") },
                                onClick = {
                                    topMenuExpanded = false
                                    navController.navigate(Routes.RECENTLY_DELETED)
                                }
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = showSearch) {
                    TextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search posts, topics, or authors…", fontSize = 14.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        )
                    )
                }

                HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { navController.navigate(Routes.CREATE_POST) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape
            ) {
                Icon(Icons.Default.Add, contentDescription = "Create Post")
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            SwipeRefresh(
                state = swipeRefreshState,
                onRefresh = { viewModel.loadCommunityFeed(context, force = true) }
            ) {
                when {
                    viewModel.isLoading && viewModel.feedPosts.isEmpty() -> {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(4) {
                                CommunityPostPlaceholderRow()
                                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }

                    viewModel.errorMessage != null && viewModel.feedPosts.isEmpty() -> {
                        ErrorState(
                            message = viewModel.errorMessage ?: "Failed to load community",
                            onRetry = { viewModel.loadCommunityFeed(context, force = true) }
                        )
                    }

                    filteredPosts.isEmpty() -> {
                        EmptyState(
                            message = if (searchQuery.isNotBlank()) {
                                "No posts match \"$searchQuery\"."
                            } else {
                                "No community posts yet. Be the first to share!"
                            }
                        )
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 88.dp)
                        ) {
                            // Load older posts at the TOP (chronological timeline)
                            if (viewModel.hasMorePosts && searchQuery.isBlank()) {
                                item(key = "load_older_header") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (viewModel.isLoadingMore) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        } else {
                                            TextButton(
                                                onClick = { viewModel.loadMoreOlderPosts(context) }
                                            ) {
                                                Text(
                                                    "Load earlier posts",
                                                    fontSize = 13.sp,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }

                            items(
                                items = filteredPosts,
                                key = { it.postId }
                            ) { post ->
                                Column(modifier = Modifier.animateItemPlacement()) {
                                    CommunityPostRow(
                                        post = post,
                                        isOwner = currentUserId > 0 && post.authorId == currentUserId,
                                        onClick = {
                                            navController.navigate("${Routes.POST_DETAIL}/${post.postId}")
                                        },
                                        onLikeClick = {
                                            viewModel.toggleLike(context, post)
                                        },
                                        onShareClick = {
                                            sharePost(context, post)
                                        },
                                        onHideClick = {
                                            viewModel.hidePost(context, post) { ok, msg ->
                                                scope.launch {
                                                    if (ok) {
                                                        snackbarHostState.currentSnackbarData?.dismiss()
                                                        val res = snackbarHostState.showSnackbar(
                                                            message = msg,
                                                            actionLabel = "Undo",
                                                            duration = SnackbarDuration.Long
                                                        )
                                                        if (res == SnackbarResult.ActionPerformed) {
                                                            viewModel.unhidePost(context, post) { _, undoMsg ->
                                                                scope.launch {
                                                                    snackbarHostState.showSnackbar(undoMsg)
                                                                }
                                                            }
                                                        }
                                                    } else {
                                                        snackbarHostState.showSnackbar(msg)
                                                    }
                                                }
                                            }
                                        },
                                        onDeleteForEveryoneClick = {
                                            postPendingDelete = post
                                        }
                                    )
                                    HorizontalDivider(
                                        thickness = 0.5.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Floating "New posts ↓" indicator when new content arrives off-screen
            AnimatedVisibility(
                visible = viewModel.newPostsCount > 0 && !isNearBottom && filteredPosts.isNotEmpty(),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp)
            ) {
                Surface(
                    onClick = {
                        scope.launch {
                            listState.animateScrollToItem(filteredPosts.lastIndex)
                            viewModel.clearNewPostsIndicator()
                        }
                    },
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (viewModel.newPostsCount == 1) "1 new post" else "${viewModel.newPostsCount} new posts",
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Default.ArrowDownward,
                            contentDescription = "Jump to latest",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CommunityAvatar(
    name: String,
    avatarPath: String?,
    sizeDp: Int = 40
) {
    val cleanPath = avatarPath?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) }
    val imageUrl = cleanPath?.let {
        if (it.startsWith("http://", true) || it.startsWith("https://", true)) it
        else AuthApiClient.IMAGE_BASE_URL + it.trimStart('/')
    }

    if (imageUrl != null) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(imageUrl)
                .crossfade(true)
                .build(),
            contentDescription = "$name avatar",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
        )
    } else {
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "U",
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold,
                fontSize = (sizeDp * 0.42f).sp
            )
        }
    }
}

@Composable
fun CommunityPostRow(
    post: CommunityPost,
    isOwner: Boolean,
    onClick: () -> Unit,
    onLikeClick: () -> Unit,
    onShareClick: () -> Unit,
    onHideClick: () -> Unit,
    onDeleteForEveryoneClick: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Left avatar rail
        CommunityAvatar(
            name = post.userName,
            avatarPath = post.userAvatarUrl,
            sizeDp = 40
        )

        Spacer(Modifier.width(12.dp))

        // Right content column
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = post.userName,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatCommunityTimestamp(post.timestamp),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Post options",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Hide for You") },
                                onClick = {
                                    menuExpanded = false
                                    onHideClick()
                                }
                            )
                            if (isOwner) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "Delete for Everyone",
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onDeleteForEveryoneClick()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (post.postType.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = post.postType.replaceFirstChar { it.uppercase() },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = post.postTitle,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (!post.postContent.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = post.postContent,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!post.postImage.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(AuthApiClient.IMAGE_BASE_URL + post.postImage.trimStart('/'))
                        .crossfade(true)
                        .build(),
                    contentDescription = "Post attachment",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentScale = ContentScale.Crop
                )
            }

            Spacer(Modifier.height(10.dp))

            // Minimal horizontal engagement bar
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onLikeClick() }
                        .padding(vertical = 2.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (post.isLiked) Icons.Filled.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (post.isLiked) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "${post.likeCount}",
                        fontSize = 13.sp,
                        color = if (post.isLiked) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onClick() }
                        .padding(vertical = 2.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ChatBubbleOutline,
                        contentDescription = "Reply",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "${post.commentCount}",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = "Share",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { onShareClick() }
                )
            }
        }
    }
}

@Composable
private fun CommunityPostPlaceholderRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .height(13.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .height(14.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.65f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
        }
    }
}

@Composable
fun EmptyState(message: String = "No community posts yet.") {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun ErrorState(
    message: String = "Failed to load community",
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onRetry,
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
