package com.example.skillsharex.ui.forgot

import android.util.Patterns
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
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
import com.example.skillsharex.network.AuthApiClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ForgotPasswordScreen(
    onBackToLogin: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var email by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var newPasswordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }

    // 0 = email, 1 = verify OTP, 2 = new password, 3 = success
    var step by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var cooldown by remember { mutableIntStateOf(0) }

    LaunchedEffect(cooldown) {
        if (cooldown > 0) {
            delay(1000L)
            cooldown -= 1
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(28.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Reset Your Password",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    Text(
                        text = when (step) {
                            0 -> "Enter your registered email address to receive a 6-digit OTP."
                            1 -> "Enter the 6-digit OTP sent to ${email.trim()}."
                            2 -> "Enter and confirm your new password."
                            else -> "Your password has been updated successfully."
                        },
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 24.dp)
                    )

                    if (step == 3) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFD1FAE5))
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF065F46))
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    "Password reset complete! You can now log in.",
                                    color = Color(0xFF065F46),
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Email Address") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            enabled = step == 0 && !isLoading
                        )

                        if (step >= 1) {
                            Spacer(Modifier.height(14.dp))
                            OutlinedTextField(
                                value = otp,
                                onValueChange = { if (it.all(Char::isDigit) && it.length <= 6) otp = it },
                                label = { Text("6-Digit OTP") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                enabled = step == 1 && !isLoading
                            )
                        }

                        if (step == 2) {
                            Spacer(Modifier.height(14.dp))
                            OutlinedTextField(
                                value = newPassword,
                                onValueChange = { newPassword = it },
                                label = { Text("New Password") },
                                modifier = Modifier.fillMaxWidth(),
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
                                enabled = !isLoading
                            )

                            Spacer(Modifier.height(14.dp))
                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = { confirmPassword = it },
                                label = { Text("Confirm Password") },
                                modifier = Modifier.fillMaxWidth(),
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
                                enabled = !isLoading
                            )
                        }

                        infoMessage?.let {
                            Spacer(Modifier.height(10.dp))
                            Text(it, color = Color(0xFF15803D), fontSize = 13.sp, modifier = Modifier.fillMaxWidth())
                        }

                        errorMessage?.let {
                            Spacer(Modifier.height(10.dp))
                            Text(it, color = Color(0xFFEF4444), fontSize = 13.sp, modifier = Modifier.fillMaxWidth())
                        }

                        Spacer(Modifier.height(24.dp))

                        Button(
                            onClick = {
                                errorMessage = null
                                infoMessage = null
                                val cleanEmail = email.trim().lowercase()

                                scope.launch {
                                    isLoading = true
                                    try {
                                        when (step) {
                                            0 -> {
                                                if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
                                                    errorMessage = "Enter a valid email address"
                                                    return@launch
                                                }
                                                val res = AuthApiClient.api.requestPasswordOtp(cleanEmail, "forgot_password")
                                                val body = res.body()
                                                if (res.isSuccessful && body?.success == true) {
                                                    step = 1
                                                    cooldown = 60
                                                    infoMessage = body.message
                                                } else {
                                                    errorMessage = body?.message ?: "Failed to send OTP"
                                                }
                                            }

                                            1 -> {
                                                if (otp.length != 6) {
                                                    errorMessage = "Please enter the 6-digit OTP"
                                                    return@launch
                                                }
                                                val res = AuthApiClient.api.verifyPasswordOtp(cleanEmail, otp, "forgot_password")
                                                val body = res.body()
                                                if (res.isSuccessful && body?.success == true) {
                                                    step = 2
                                                    infoMessage = "OTP verified! Set your new password."
                                                } else {
                                                    errorMessage = body?.message ?: "Invalid OTP"
                                                }
                                            }

                                            2 -> {
                                                if (newPassword.length < 6) {
                                                    errorMessage = "Password must be at least 6 characters"
                                                    return@launch
                                                }
                                                if (newPassword != confirmPassword) {
                                                    errorMessage = "Passwords do not match"
                                                    return@launch
                                                }
                                                val res = AuthApiClient.api.updatePasswordWithOtp(
                                                    email = cleanEmail,
                                                    otp = otp,
                                                    newPassword = newPassword,
                                                    confirmPassword = confirmPassword,
                                                    purpose = "forgot_password"
                                                )
                                                val body = res.body()
                                                if (res.isSuccessful && body?.success == true) {
                                                    Toast.makeText(context, "Password updated successfully!", Toast.LENGTH_LONG).show()
                                                    step = 3
                                                } else {
                                                    errorMessage = body?.message ?: "Failed to reset password"
                                                }
                                            }
                                        }
                                    } catch (e: Exception) {
                                        errorMessage = "Network Error: ${e.localizedMessage ?: "Please try again"}"
                                    } finally {
                                        isLoading = false
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(54.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF544DCA)),
                            enabled = !isLoading
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Text(
                                    when (step) {
                                        0 -> "Send OTP"
                                        1 -> "Verify OTP"
                                        else -> "Reset Password"
                                    },
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium,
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
                                        errorMessage = null
                                        try {
                                            val res = AuthApiClient.api.requestPasswordOtp(email.trim().lowercase(), "forgot_password")
                                            val body = res.body()
                                            if (res.isSuccessful && body?.success == true) {
                                                otp = ""
                                                cooldown = 60
                                                infoMessage = body.message
                                            } else {
                                                errorMessage = body?.message ?: "Please wait before resending."
                                            }
                                        } catch (_: Exception) {
                                            errorMessage = "Network error"
                                        } finally {
                                            isLoading = false
                                        }
                                    }
                                },
                                enabled = !isLoading && cooldown == 0
                            ) {
                                Text(if (cooldown > 0) "Resend OTP in ${cooldown}s" else "Resend OTP")
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    TextButton(onClick = onBackToLogin, modifier = Modifier.fillMaxWidth()) {
                        Text("Back to Login", color = Color(0xFF544DCA), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}
