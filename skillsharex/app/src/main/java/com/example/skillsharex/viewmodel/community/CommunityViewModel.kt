package com.example.skillsharex.viewmodel.community

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.skillsharex.model.community.Comment
import com.example.skillsharex.model.community.CommentRequest
import com.example.skillsharex.model.community.CommunityPost
import com.example.skillsharex.model.community.LikeRequest
import com.example.skillsharex.model.community.PostActionRequest
import com.example.skillsharex.model.community.UpcomingEvent
import com.example.skillsharex.network.AuthApiClient
import com.example.skillsharex.utils.SessionManager
import kotlinx.coroutines.launch

class CommunityViewModel : ViewModel() {

    // Ordered oldest (top) -> newest (bottom) for chronological timeline UX
    var feedPosts by mutableStateOf<List<CommunityPost>>(emptyList())
        private set

    var upcomingEvents by mutableStateOf<List<UpcomingEvent>>(emptyList())
        private set

    var isLoading by mutableStateOf(false)
        private set

    var isLoadingMore by mutableStateOf(false)
        private set

    var hasMorePosts by mutableStateOf(true)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    var hiddenPosts by mutableStateOf<List<CommunityPost>>(emptyList())
        private set

    var isHiddenLoading by mutableStateOf(false)
        private set

    var hiddenError by mutableStateOf<String?>(null)
        private set

    // Signal for newly arrived posts during background/resume refresh
    var newPostsArrivalToken by mutableIntStateOf(0)
        private set

    var newPostsCount by mutableIntStateOf(0)
        private set

    private var hasLoadedOnce = false
    private var lastLoadedAtMs = 0L
    private var lastLoadedUserId = -1
    private val inFlightLikes = mutableSetOf<String>()

    // Details
    var currentPost by mutableStateOf<CommunityPost?>(null)
        private set
    var currentComments by mutableStateOf<List<Comment>>(emptyList())
        private set
    var isDetailsLoading by mutableStateOf(false)
        private set
    var isPostingComment by mutableStateOf(false)
        private set

    fun clearNewPostsIndicator() {
        newPostsCount = 0
    }

    fun loadCommunityFeed(context: Context, force: Boolean = false) {
        if (isLoading) return
        val userId = SessionManager(context).getUserId()
        val accountSwitched = userId != lastLoadedUserId
        if (accountSwitched) {
            feedPosts = emptyList()
            upcomingEvents = emptyList()
            newPostsCount = 0
            lastLoadedAtMs = 0L
        }

        val now = System.currentTimeMillis()
        val cacheFresh = hasLoadedOnce && !accountSwitched && (now - lastLoadedAtMs) < CACHE_TTL_MS
        if (cacheFresh && !force) return

        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            try {
                val previousIds = feedPosts.mapTo(HashSet()) { it.postId }
                val response = AuthApiClient.api.fetchCommunityFeed(
                    userId = userId,
                    limit = PAGE_SIZE,
                    offset = 0
                )

                val incoming = response.feedPosts
                    .distinctBy { it.postId }
                    .sortedBy { it.timestamp } // Oldest at top, newest at bottom

                // Preserve any older paginated posts already loaded while updating fresh ones
                val incomingIds = incoming.mapTo(HashSet()) { it.postId }
                val keptOlder = if (!accountSwitched) {
                    feedPosts.filter { it.postId !in incomingIds }
                } else {
                    emptyList()
                }
                val merged = (keptOlder + incoming)
                    .distinctBy { it.postId }
                    .sortedBy { it.timestamp }

                val addedCount = if (hasLoadedOnce && !accountSwitched) {
                    incoming.count { it.postId !in previousIds }
                } else {
                    0
                }

                feedPosts = merged
                upcomingEvents = response.upcomingEvents
                hasMorePosts = response.feedPosts.size >= PAGE_SIZE
                hasLoadedOnce = true
                lastLoadedAtMs = System.currentTimeMillis()
                lastLoadedUserId = userId

                if (addedCount > 0) {
                    newPostsCount += addedCount
                    newPostsArrivalToken++
                }
            } catch (e: Exception) {
                Log.e("CommunityVM", "Failed to load community feed", e)
                if (feedPosts.isEmpty()) {
                    errorMessage = "Unable to load community posts. Please check your connection."
                }
            } finally {
                isLoading = false
            }
        }
    }

    /**
     * Loads older posts and prepends them above existing older items.
     */
    fun loadMoreOlderPosts(context: Context) {
        if (isLoading || isLoadingMore || !hasMorePosts) return
        val userId = SessionManager(context).getUserId()
        val offset = feedPosts.size

        viewModelScope.launch {
            isLoadingMore = true
            try {
                val response = AuthApiClient.api.fetchCommunityFeed(
                    userId = userId,
                    limit = PAGE_SIZE,
                    offset = offset
                )
                val nextPage = response.feedPosts
                if (nextPage.isEmpty()) {
                    hasMorePosts = false
                } else {
                    val existingIds = feedPosts.mapTo(HashSet()) { it.postId }
                    val uniqueOlder = nextPage.filter { it.postId !in existingIds }
                    feedPosts = (uniqueOlder + feedPosts)
                        .distinctBy { it.postId }
                        .sortedBy { it.timestamp }
                    hasMorePosts = nextPage.size >= PAGE_SIZE
                }
            } catch (e: Exception) {
                Log.e("CommunityVM", "Failed to load older posts", e)
            } finally {
                isLoadingMore = false
            }
        }
    }

    fun loadPostDetails(context: Context, postId: Int) {
        val userId = SessionManager(context).getUserId()

        viewModelScope.launch {
            isDetailsLoading = true
            try {
                val response = AuthApiClient.api.getPostDetails(postId, userId)
                if (response.success) {
                    currentPost = response.post
                    currentComments = response.comments.orEmpty()
                }
            } catch (e: Exception) {
                Log.e("CommunityVM", "Failed to load post details for id=$postId", e)
            } finally {
                isDetailsLoading = false
            }
        }
    }

    fun toggleLike(context: Context, post: CommunityPost) {
        if (!inFlightLikes.add(post.postId)) return // Prevent duplicate concurrent taps

        val userId = SessionManager(context).getUserId()
        val previousLiked = post.isLiked
        val previousCount = post.likeCount
        val optimisticLiked = !previousLiked
        val optimisticCount = (if (optimisticLiked) previousCount + 1 else previousCount - 1).coerceAtLeast(0)

        fun applyLikeState(liked: Boolean, count: Int) {
            feedPosts = feedPosts.map {
                if (it.postId == post.postId) it.copy(isLiked = liked, likeCount = count) else it
            }
            if (currentPost?.postId == post.postId) {
                currentPost = currentPost?.copy(isLiked = liked, likeCount = count)
            }
        }

        applyLikeState(optimisticLiked, optimisticCount)

        viewModelScope.launch {
            try {
                val resp = AuthApiClient.api.toggleLike(LikeRequest(userId, post.postId.toInt()))
                if (resp.success) {
                    applyLikeState(resp.isLiked, resp.likeCount)
                } else {
                    applyLikeState(previousLiked, previousCount)
                }
            } catch (_: Exception) {
                applyLikeState(previousLiked, previousCount)
            } finally {
                inFlightLikes.remove(post.postId)
            }
        }
    }

    fun addComment(
        context: Context,
        postId: Int,
        content: String,
        parentCommentId: Int? = null,
        onSuccess: () -> Unit = {}
    ) {
        val clean = content.trim()
        if (clean.isEmpty() || isPostingComment) return
        val userId = SessionManager(context).getUserId()

        viewModelScope.launch {
            isPostingComment = true
            try {
                val response = AuthApiClient.api.addComment(
                    CommentRequest(
                        userId = userId,
                        postId = postId,
                        content = clean,
                        parentCommentId = parentCommentId
                    )
                )
                if (response.success) {
                    // Immediately update comment count in feed
                    feedPosts = feedPosts.map {
                        if (it.postId == postId.toString()) it.copy(commentCount = response.commentCount) else it
                    }
                    lastLoadedAtMs = 0L
                    loadPostDetails(context, postId)
                    onSuccess()
                }
            } catch (e: Exception) {
                Log.e("CommunityVM", "Failed to add comment on post=$postId", e)
            } finally {
                isPostingComment = false
            }
        }
    }

    fun hidePost(
        context: Context,
        post: CommunityPost,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val userId = SessionManager(context).getUserId()
        val postIdInt = post.postId.toIntOrNull() ?: return
        if (userId <= 0) {
            onComplete(false, "Please log in first.")
            return
        }

        viewModelScope.launch {
            try {
                val res = AuthApiClient.api.hideCommunityPost(PostActionRequest(userId, postIdInt))
                if (res.success) {
                    feedPosts = feedPosts.filterNot { it.postId == post.postId }
                    if (currentPost?.postId == post.postId) currentPost = null
                    lastLoadedAtMs = 0L
                    onComplete(true, res.message ?: "Post hidden from your feed.")
                } else {
                    onComplete(false, res.message ?: "Could not hide post.")
                }
            } catch (e: Exception) {
                Log.e("CommunityVM", "Failed to hide post id=$postIdInt", e)
                onComplete(false, "Network error while hiding post.")
            }
        }
    }

    fun loadHiddenPosts(context: Context) {
        val userId = SessionManager(context).getUserId()
        if (userId <= 0) {
            hiddenError = "Please log in to view hidden posts."
            return
        }
        viewModelScope.launch {
            isHiddenLoading = true
            hiddenError = null
            try {
                val res = AuthApiClient.api.getHiddenPosts(userId)
                if (res.success) {
                    hiddenPosts = res.data
                } else {
                    hiddenError = res.message ?: "Unable to load hidden posts."
                }
            } catch (e: Exception) {
                Log.e("CommunityVM", "Failed to load hidden posts", e)
                hiddenError = "Unable to load hidden posts. Please check your connection."
            } finally {
                isHiddenLoading = false
            }
        }
    }

    fun unhidePost(
        context: Context,
        post: CommunityPost,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val userId = SessionManager(context).getUserId()
        val postIdInt = post.postId.toIntOrNull() ?: return
        if (userId <= 0) {
            onComplete(false, "Please log in first.")
            return
        }

        viewModelScope.launch {
            try {
                val res = AuthApiClient.api.unhideCommunityPost(PostActionRequest(userId, postIdInt))
                if (res.success) {
                    hiddenPosts = hiddenPosts.filterNot { it.postId == post.postId }
                    lastLoadedAtMs = 0L
                    loadCommunityFeed(context, force = true)
                    onComplete(true, res.message ?: "Post restored to your Community feed.")
                } else {
                    onComplete(false, res.message ?: "Could not unhide post.")
                }
            } catch (e: Exception) {
                Log.e("CommunityVM", "Failed to unhide post id=$postIdInt", e)
                onComplete(false, "Network error while unhiding post.")
            }
        }
    }

    fun deletePostForEveryone(
        context: Context,
        post: CommunityPost,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val userId = SessionManager(context).getUserId()
        val postIdInt = post.postId.toIntOrNull() ?: return
        if (userId <= 0) {
            onComplete(false, "Please log in first.")
            return
        }

        viewModelScope.launch {
            try {
                val res = AuthApiClient.api.deleteCommunityPost(PostActionRequest(userId, postIdInt))
                if (res.success) {
                    feedPosts = feedPosts.filterNot { it.postId == post.postId }
                    if (currentPost?.postId == post.postId) currentPost = null
                    lastLoadedAtMs = 0L
                    onComplete(true, res.message ?: "Post deleted for everyone.")
                } else {
                    onComplete(false, res.message ?: "Unable to delete this post.")
                }
            } catch (e: Exception) {
                Log.e("CommunityVM", "Failed to delete post id=$postIdInt", e)
                onComplete(false, "Network error or unauthorized request.")
            }
        }
    }

    companion object {
        private const val CACHE_TTL_MS = 60_000L
        private const val PAGE_SIZE = 20
    }
}
