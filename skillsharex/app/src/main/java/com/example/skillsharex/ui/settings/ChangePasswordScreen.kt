package com.example.skillsharex.ui.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.skillsharex.network.AuthApiClient
import com.example.skillsharex.utils.SessionManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ChangePasswordScreen(navController: NavController) {
    val context = LocalContext.current
    val session = remember(context) { SessionManager(context) }
    val scope = rememberCoroutineScope()

    var email by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var newPasswordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }

    // step: 0 = request OTP, 1 = verify OTP, 2 = enter new password
    var step by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf("") }
    var infoMsg by remember { mutableStateOf("") }
    var cooldown by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        val uid = session.getUserId()
        if (uid > 0) {
            try {
                val res = AuthApiClient.api.getProfile(uid)
                if (res.isSuccessful && res.body()?.success == true) {
                    email = res.body()?.data?.email.orEmpty()
                }
            } catch (_: Exception) {
            }
        }
    }

    LaunchedEffect(cooldown) {
        if (cooldown > 0) {
            delay(1000L)
            cooldown -= 1
        }
    }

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
                    modifier = Modifier
                        .size(28.dp)
                        .clickable { navController.popBackStack() }
                )
                Spacer(Modifier.width(12.dp))
                Text("Change Password", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = when (step) {
                        0 -> "We will send a 6-digit OTP to your registered email address."
                        1 -> "Enter the 6-digit OTP sent to $email."
                        else -> "Create and confirm your new password."
                    },
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(16.dp))

                OutlinedTextField(
                    value = email,
                    onValueChange = {},
                    label = { Text("Registered Email") },
                    enabled = false,
                    readOnly = true,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (step >= 1) {
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = otp,
                        onValueChange = { if (it.all(Char::isDigit) && it.length <= 6) otp = it },
                        label = { Text("6-Digit OTP") },
                        enabled = step == 1 && !isLoading,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (step == 2) {
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it },
                        label = { Text("New Password") },
                        enabled = !isLoading,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        visualTransformation = if (newPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { newPasswordVisible = !newPasswordVisible }) {
                                Icon(
                                    if (newPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle password"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = { Text("Confirm New Password") },
                        enabled = !isLoading,
                        singleLine = true,
                        isError = confirmPassword.isNotEmpty() && confirmPassword != newPassword,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                                Icon(
                                    if (confirmPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle confirm password"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (infoMsg.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(infoMsg, color = Color(0xFF15803D), fontSize = 13.sp)
                }

                if (errorMsg.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(errorMsg, color = Color(0xFFEF4444), fontSize = 13.sp)
                }

                Spacer(Modifier.height(22.dp))

                Button(
                    onClick = {
                        errorMsg = ""
                        infoMsg = ""
                        scope.launch {
                            isLoading = true
                            try {
                                when (step) {
                                    0 -> {
                                        if (email.isBlank()) {
                                            errorMsg = "Registered email could not be loaded."
                                            return@launch
                                        }
                                        val res = AuthApiClient.api.requestPasswordOtp(email.trim(), "password_change")
                                        val body = res.body()
                                        if (res.isSuccessful && body?.success == true) {
                                            step = 1
                                            cooldown = 60
                                            infoMsg = body.message
                                        } else {
                                            errorMsg = body?.message ?: "Failed to send OTP"
                                        }
                                    }

                                    1 -> {
                                        if (otp.length != 6) {
                                            errorMsg = "Enter the 6-digit OTP"
                                            return@launch
                                        }
                                        val res = AuthApiClient.api.verifyPasswordOtp(email.trim(), otp, "password_change")
                                        val body = res.body()
                                        if (res.isSuccessful && body?.success == true) {
                                            step = 2
                                            infoMsg = "OTP verified. Enter your new password."
                                        } else {
                                            errorMsg = body?.message ?: "Invalid OTP"
                                        }
                                    }

                                    2 -> {
                                        if (newPassword.length < 6) {
                                            errorMsg = "Password must be at least 6 characters"
                                            return@launch
                                        }
                                        if (newPassword != confirmPassword) {
                                            errorMsg = "Passwords do not match"
                                            return@launch
                                        }
                                        val res = AuthApiClient.api.updatePasswordWithOtp(
                                            email = email.trim(),
                                            otp = otp,
                                            newPassword = newPassword,
                                            confirmPassword = confirmPassword,
                                            purpose = "password_change"
                                        )
                                        val body = res.body()
                                        if (res.isSuccessful && body?.success == true) {
                                            Toast.makeText(context, "Password updated successfully!", Toast.LENGTH_LONG).show()
                                            navController.popBackStack()
                                        } else {
                                            errorMsg = body?.message ?: "Failed to update password"
                                        }
                                    }
                                }
                            } catch (e: Exception) {
                                errorMsg = "Network error. Please try again."
                            } finally {
                                isLoading = false
                            }
                        }
                    },
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF544DCA))
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text(
                            when (step) {
                                0 -> "Send OTP"
                                1 -> "Verify OTP"
                                else -> "Update Password"
                            },
                            color = Color.White
                        )
                    }
                }

                if (step == 1) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            scope.launch {
                                isLoading = true
                                errorMsg = ""
                                try {
                                    val res = AuthApiClient.api.requestPasswordOtp(email.trim(), "password_change")
                                    val body = res.body()
                                    if (res.isSuccessful && body?.success == true) {
                                        otp = ""
                                        cooldown = 60
                                        infoMsg = body.message
                                    } else {
                                        errorMsg = body?.message ?: "Please wait before resending."
                                    }
                                } catch (_: Exception) {
                                    errorMsg = "Network error"
                                } finally {
                                    isLoading = false
                                }
                            }
                        },
                        enabled = !isLoading && cooldown == 0,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(if (cooldown > 0) "Resend OTP in ${cooldown}s" else "Resend OTP")
                    }
                }
            }
        }
    }
}
