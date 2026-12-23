package com.example.skillsharex.ui.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.skillsharex.model.FeedbackRequest
import com.example.skillsharex.network.AuthApiClient
import com.example.skillsharex.utils.SessionManager
import kotlinx.coroutines.launch

@Composable
fun HelpFeedbackScreen(navController: NavController) {
    val context = LocalContext.current
    val session = remember(context) { SessionManager(context) }
    val scope = rememberCoroutineScope()

    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF544DCA))
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp).clickable { navController.popBackStack() }
                )
                Spacer(Modifier.width(12.dp))
                Text("Help & Feedback", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
        }

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HelpCard(
                "How to use SkillShareX",
                "Explore courses and mentors from Home, collaborate in Community, join Sessions, and manage your skills under Profile."
            )
            HelpCard(
                "Profile & Account Help",
                "Update your photo, phone, skills, and interests in Edit Profile. Change your password securely anytime using Email OTP in Settings."
            )
            HelpCard(
                "Mentors & Learners",
                "Any user can share skills as a mentor or learn from peers for free. Tap a mentor profile to check online status, skills, courses, and contact options."
            )
            HelpCard(
                "Sessions Help",
                "View Live, Upcoming, Completed, and Cancelled sessions from your Profile or the Sessions tab."
            )

            Text(
                "Frequently Asked Questions",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 6.dp)
            )
            HelpCard("Is SkillShareX free?", "Yes! SkillShareX is a free peer-to-peer skill-sharing and collaboration platform.")
            HelpCard("Why didn't I receive my OTP?", "Check your spam/junk folder, verify your email spelling, and wait 60 seconds before tapping Resend OTP.")

            Text(
                "Send Feedback",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 8.dp)
            )

            OutlinedTextField(
                value = subject,
                onValueChange = { subject = it },
                label = { Text("Subject") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                label = { Text("Your feedback or issue") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    if (subject.isBlank() || message.isBlank()) {
                        Toast.makeText(context, "Please enter both subject and message", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    scope.launch {
                        isSubmitting = true
                        try {
                            val res = AuthApiClient.api.submitFeedback(
                                FeedbackRequest(
                                    user_id = session.getUserId().takeIf { it > 0 },
                                    subject = subject.trim(),
                                    message = message.trim()
                                )
                            )
                            val body = res.body()
                            if (res.isSuccessful && body?.success == true) {
                                Toast.makeText(context, body.message, Toast.LENGTH_LONG).show()
                                subject = ""
                                message = ""
                            } else {
                                Toast.makeText(context, body?.message ?: "Submission failed", Toast.LENGTH_SHORT).show()
                            }
                        } catch (_: Exception) {
                            Toast.makeText(context, "Network error", Toast.LENGTH_SHORT).show()
                        } finally {
                            isSubmitting = false
                        }
                    }
                },
                enabled = !isSubmitting,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF544DCA))
            ) {
                Text(if (isSubmitting) "Submitting..." else "Submit Feedback", color = Color.White)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun HelpCard(title: String, body: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(body, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
