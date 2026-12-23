package com.example.skillsharex.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController

@Composable
fun AboutAppScreen(navController: NavController) {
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
                Text("About SkillShareX", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
        }

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoSection(
                "SkillShareX",
                "A free peer-to-peer skill-sharing and collaboration platform where anyone can act as both a mentor and a learner."
            )
            InfoSection(
                "Main Objectives",
                "• Connect learners directly with peer mentors at no cost.\n• Make discovering skills, mentors, and collaborative learning simple.\n• Foster a supportive community for feedback and shared growth."
            )
            InfoSection(
                "Core Features",
                "• Mentor & Learner Profiles with skills, interests, ratings, and availability.\n• Free peer-to-peer Course & Learning management.\n• Community feed for sharing posts, ideas, and feedback.\n• Communication via chat, calls, and AI-powered app assistance.\n• Email OTP verification for registration and secure password updates."
            )
            InfoSection(
                "Technology Stack",
                "• Android Frontend: Kotlin & Jetpack Compose (Material 3)\n• Networking: Retrofit, Gson & OkHttp\n• Backend: PHP (XAMPP)\n• Database: MySQL\n• AI Assistant & Course Insights: Groq API (LLM Integration)"
            )
        }
    }
}

@Composable
private fun InfoSection(title: String, body: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(6.dp))
            Text(body, fontSize = 14.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
