package com.example.skillsharex.ui.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
import com.example.skillsharex.model.NotificationPreferenceRequest
import com.example.skillsharex.navigation.Routes
import com.example.skillsharex.network.AuthApiClient
import com.example.skillsharex.ui.theme.LocalThemeController
import com.example.skillsharex.utils.SessionManager
import kotlinx.coroutines.launch

private val HeaderPurple = Color(0xFF544DCA)

@Composable
fun SettingsScreen(
    navController: NavController,
    rootNavController: NavController
) {
    val context = LocalContext.current
    val session = remember(context) { SessionManager(context) }
    val scope = rememberCoroutineScope()
    val themeController = LocalThemeController.current

    var notificationsOn by remember { mutableStateOf(session.isNotificationsEnabled()) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Logout") },
            text = { Text("Are you sure you want to log out of SkillShareX?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        scope.launch {
                            try {
                                val userId = session.getUserId()
                                if (userId > 0) AuthApiClient.api.logout(userId)
                            } catch (_: Exception) {
                            } finally {
                                session.logout()
                                rootNavController.navigate(Routes.AUTH_GRAPH) {
                                    popUpTo(Routes.MAIN_GRAPH) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        }
                    }
                ) {
                    Text("Logout", color = Color(0xFFDC2626))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            // ---------------- HEADER ----------------
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(HeaderPurple)
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier
                            .size(28.dp)
                            .clickable { navController.popBackStack() }
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Text(
                        text = "Settings",
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // ---------------- ACCOUNT SECTION ----------------
            SettingsSectionTitle("Account")

            SettingItem(
                icon = Icons.Default.Person,
                title = "Edit Profile",
                onClick = { navController.navigate(Routes.EDIT_PROFILE) }
            )

            SettingItem(
                icon = Icons.Default.Key,
                title = "Change Password",
                onClick = { navController.navigate(Routes.CHANGE_PASSWORD) }
            )

            Divider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f))

            // ---------------- PREFERENCES ----------------
            SettingsSectionTitle("Preferences")

            SettingSwitchItem(
                icon = Icons.Default.Notifications,
                title = "Notifications",
                checked = notificationsOn,
                onCheckedChange = { enabled ->
                    notificationsOn = enabled
                    session.saveNotificationsEnabled(enabled)
                    val userId = session.getUserId()
                    if (userId > 0) {
                        scope.launch {
                            try {
                                AuthApiClient.api.updateNotificationPreference(
                                    NotificationPreferenceRequest(userId, enabled)
                                )
                            } catch (_: Exception) {
                                Toast.makeText(
                                    context,
                                    "Saved locally; server sync will retry later.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                }
            )

            SettingItem(
                icon = Icons.Default.NotificationsActive,
                title = "View Notifications",
                onClick = { navController.navigate(Routes.NOTIFICATIONS) }
            )

            SettingSwitchItem(
                icon = Icons.Default.Brightness4,
                title = "Dark Mode",
                checked = themeController.isDark,
                onCheckedChange = { enabled ->
                    themeController.onToggleDark(enabled)
                }
            )

            Divider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f))

            // ---------------- SUPPORT ----------------
            SettingsSectionTitle("Support")

            SettingItem(
                icon = Icons.Default.Help,
                title = "Help & Feedback",
                onClick = { navController.navigate(Routes.HELP_FEEDBACK) }
            )

            SettingItem(
                icon = Icons.Default.Info,
                title = "About App",
                onClick = { navController.navigate(Routes.ABOUT_APP) }
            )

            Divider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f))

            // ---------------- LOGOUT ----------------
            SettingItem(
                icon = Icons.Default.Logout,
                title = "Logout",
                titleColor = Color(0xFFDC2626),
                onClick = { showLogoutDialog = true }
            )
        }
    }
}

@Composable
fun SettingsSectionTitle(title: String) {
    Text(
        text = title,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 14.sp,
        modifier = Modifier.padding(start = 20.dp, top = 10.dp, bottom = 6.dp)
    )
}

@Composable
fun SettingItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    titleColor: Color = MaterialTheme.colorScheme.onBackground,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.width(16.dp))
        Text(text = title, color = titleColor, fontSize = 16.sp)
    }
}

@Composable
fun SettingSwitchItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = title,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 16.sp,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
