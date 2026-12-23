package com.example.skillsharex.ui.learnings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.skillsharex.model.EnrolledLearningCourse
import com.example.skillsharex.model.LearnerSkillProgressItem
import com.example.skillsharex.model.LearningActivityItem
import com.example.skillsharex.model.LearningTopicItem
import com.example.skillsharex.network.AuthApiClient

internal fun resolveLearningImageUrl(path: String?): String? {
    val clean = path?.trim().orEmpty()
    if (clean.isEmpty() || clean.equals("null", ignoreCase = true)) return null
    return if (clean.startsWith("http://", true) || clean.startsWith("https://", true)) {
        clean
    } else {
        AuthApiClient.IMAGE_BASE_URL + clean.trimStart('/')
    }
}

private fun formatShortDate(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    return raw.take(10)
}

@Composable
fun LearningProgressBar(
    percentage: Double,
    modifier: Modifier = Modifier,
    heightDp: Int = 8
) {
    val clamped = (percentage / 100.0).toFloat().coerceIn(0f, 1f)
    LinearProgressIndicator(
        progress = clamped,
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(50)),
        color = if (clamped >= 1f) Color(0xFF16A34A) else MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
        strokeCap = StrokeCap.Round
    )
}

@Composable
fun LearningStatusChip(status: String) {
    val normalized = status.lowercase().replace("_", " ").trim()
    val (bg, fg, label) = when (normalized) {
        "completed", "course completed" -> Triple(Color(0xFF16A34A).copy(alpha = 0.16f), Color(0xFF16A34A), status.ifBlank { "Completed" })
        "awaiting approval", "awaiting mentor approval" -> Triple(Color(0xFFD97706).copy(alpha = 0.18f), Color(0xFFD97706), "Awaiting Approval")
        "in progress" -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, "In Progress")
        "rejected" -> Triple(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, "Needs Revision")
        "locked" -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, "Locked")
        "not started" -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, "Not Started")
        else -> Triple(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, status.ifBlank { "Enrolled" })
    }

    Surface(color = bg, shape = RoundedCornerShape(10.dp)) {
        Text(
            text = label,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun EnrolledCourseCard(
    course: EnrolledLearningCourse,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenDetail: () -> Unit
) {
    val imageUrl = resolveLearningImageUrl(course.cover_image)
    val pctInt = course.progress_percentage.toInt().coerceIn(0, 100)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggleExpand() },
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
                            .size(76.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = course.course_name,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (expanded) "Collapse" else "Expand",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Mentor: ${course.mentor_name.ifBlank { "Unavailable" }}",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LearningStatusChip(course.learning_status)
                        if (course.enrolled_at.isNotBlank()) {
                            Text(
                                text = "Enrolled ${formatShortDate(course.enrolled_at)}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Progress summary row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (course.has_topics) {
                        "Completed Topics: ${course.completed_topics} / ${course.total_topics}"
                    } else {
                        "Topics will appear once the roadmap is ready"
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

            Spacer(Modifier.height(6.dp))
            LearningProgressBar(percentage = if (course.has_topics) course.progress_percentage else 0.0)

            if (!course.next_topic.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Next Topic: ${course.next_topic}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Expandable detail section (already loaded in payload — no extra network call!)
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(10.dp))

                    if (course.course_status.lowercase() != "active") {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "This course is currently inactive, but your progress is safely preserved.",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    if (course.overview.isNotBlank()) {
                        Text(
                            text = "Course Overview",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = course.overview,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(10.dp))
                    }

                    if (course.topics.isNotEmpty()) {
                        Text(
                            text = "Topics Roadmap (${course.topics.size})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(6.dp))
                        course.topics.forEach { topic ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TopicStatusIcon(topic.status, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${topic.topic_order}. ${topic.topic_title}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = prettyTopicStatus(topic.status),
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    Button(
                        onClick = onOpenDetail,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text("Open Full Learning Details")
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Default.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

private fun prettyTopicStatus(raw: String): String = when (raw.lowercase()) {
    "completed" -> "Approved"
    "awaiting_approval" -> "Pending"
    "in_progress" -> "In Progress"
    "rejected" -> "Revision"
    "locked" -> "Locked"
    else -> "Not Started"
}

@Composable
private fun TopicStatusIcon(status: String, modifier: Modifier = Modifier) {
    when (status.lowercase()) {
        "completed" -> Icon(
            Icons.Default.CheckCircle,
            contentDescription = "Completed",
            tint = Color(0xFF16A34A),
            modifier = modifier
        )
        "awaiting_approval" -> Icon(
            Icons.Default.HourglassTop,
            contentDescription = "Awaiting Approval",
            tint = Color(0xFFD97706),
            modifier = modifier
        )
        "in_progress" -> Icon(
            Icons.Default.PlayCircleOutline,
            contentDescription = "In Progress",
            tint = MaterialTheme.colorScheme.primary,
            modifier = modifier
        )
        "rejected" -> Icon(
            Icons.Default.Close,
            contentDescription = "Needs Revision",
            tint = MaterialTheme.colorScheme.error,
            modifier = modifier
        )
        "locked" -> Icon(
            Icons.Default.Lock,
            contentDescription = "Locked",
            tint = MaterialTheme.colorScheme.outline,
            modifier = modifier
        )
        else -> Icon(
            Icons.Default.RadioButtonUnchecked,
            contentDescription = "Not Started",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier
        )
    }
}

@Composable
fun LearningTopicItemCard(
    topic: LearningTopicItem,
    isSubmitting: Boolean,
    onStartClick: () -> Unit,
    onSubmitClick: () -> Unit
) {
    val status = topic.status.lowercase()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            when (status) {
                                "completed" -> Color(0xFF16A34A).copy(alpha = 0.16f)
                                "awaiting_approval" -> Color(0xFFD97706).copy(alpha = 0.18f)
                                "in_progress" -> MaterialTheme.colorScheme.primaryContainer
                                "rejected" -> MaterialTheme.colorScheme.errorContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${topic.topic_order}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = when (status) {
                            "completed" -> Color(0xFF16A34A)
                            "awaiting_approval" -> Color(0xFFD97706)
                            "in_progress" -> MaterialTheme.colorScheme.onPrimaryContainer
                            "rejected" -> MaterialTheme.colorScheme.onErrorContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Step ${topic.topic_order} – ${topic.topic_title}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (topic.topic_description.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = topic.topic_description,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TopicStatusIcon(status, modifier = Modifier.size(16.dp))
                        LearningStatusChip(
                            when (status) {
                                "completed" -> "Completed"
                                "awaiting_approval" -> "Awaiting Approval"
                                "in_progress" -> "In Progress"
                                "rejected" -> "Rejected"
                                "locked" -> "Locked"
                                else -> "Not Started"
                            }
                        )
                    }
                }
            }

            if (status == "rejected" && !topic.rejection_reason.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Mentor feedback: ${topic.rejection_reason}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (status == "completed" && !topic.approved_at.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Approved by mentor on ${formatShortDate(topic.approved_at)}",
                    fontSize = 11.sp,
                    color = Color(0xFF16A34A),
                    fontWeight = FontWeight.Medium
                )
            }

            if (status == "awaiting_approval") {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Submitted on ${formatShortDate(topic.submitted_at)}. Waiting for mentor review.",
                    fontSize = 12.sp,
                    color = Color(0xFFD97706)
                )
            }

            // Learner actions (learners CANNOT mark completed directly)
            when (status) {
                "not_started" -> {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onStartClick,
                            enabled = !isSubmitting,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Start Topic")
                        }
                        Button(
                            onClick = onSubmitClick,
                            enabled = !isSubmitting,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Request Approval", fontSize = 12.sp)
                        }
                    }
                }

                "in_progress", "rejected" -> {
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onSubmitClick,
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (status == "rejected") "Resubmit for Mentor Approval" else "Submit for Mentor Approval")
                    }
                }

                "locked" -> {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Complete and get mentor approval on the previous step to unlock.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun SkillProgressCard(skill: LearnerSkillProgressItem) {
    val pctInt = skill.progress_percentage.toInt().coerceIn(0, 100)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        Icons.Default.TrendingUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = skill.skill_name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "$pctInt%",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (skill.related_courses.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = skill.related_courses,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(8.dp))
            LearningProgressBar(percentage = skill.progress_percentage, heightDp = 7)

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${skill.completed_topics} / ${skill.total_topics} approved topics",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LearningStatusChip(skill.learning_status)
            }
        }
    }
}

@Composable
fun LearningActivityItemRow(activity: LearningActivityItem) {
    val (icon, tint) = when (activity.activity_type.lowercase()) {
        "topic_approved", "course_completed" -> Icons.Default.CheckCircle to Color(0xFF16A34A)
        "completion_submitted" -> Icons.Default.HourglassTop to Color(0xFFD97706)
        "topic_rejected" -> Icons.Default.Close to MaterialTheme.colorScheme.error
        "topic_started" -> Icons.Default.PlayCircleOutline to MaterialTheme.colorScheme.primary
        "enrolled" -> Icons.Default.MenuBook to MaterialTheme.colorScheme.primary
        else -> Icons.Default.CalendarToday to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activity.activity_title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (activity.activity_description.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = activity.activity_description,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(4.dp))
                val meta = buildString {
                    if (activity.course_name.isNotBlank()) append(activity.course_name).append(" · ")
                    append(formatShortDate(activity.created_at))
                }
                Text(
                    text = meta,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
