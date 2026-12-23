package com.example.skillsharex.ui.signup

import android.util.Patterns
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.skillsharex.model.SignUpResponse
import com.example.skillsharex.network.AuthApiClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignUpScreen(
    onSignUpSuccess: () -> Unit,
    onBackToLogin: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }
    var phone by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf("") }
    var infoMsg by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    // Email OTP verification step state (registration only)
    var isOtpStep by remember { mutableStateOf(false) }
    var pendingEmail by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var resendCountdown by remember { mutableIntStateOf(0) }

    LaunchedEffect(isOtpStep, resendCountdown) {
        if (isOtpStep && resendCountdown > 0) {
            delay(1000L)
            resendCountdown -= 1
        }
    }

    fun extractCooldownSeconds(body: SignUpResponse?, key: String, fallback: Int): Int {
        val map = body?.data as? Map<*, *> ?: return fallback
        val value = map[key]
        return when (value) {
            is Number -> value.toInt().coerceAtLeast(0)
            is String -> value.toIntOrNull()?.coerceAtLeast(0) ?: fallback
            else -> fallback
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .imePadding(),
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
                        .verticalScroll(scrollState),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!isOtpStep) {
                        /* ---------- STEP 1: REGISTRATION FORM ---------- */
                        Text(
                            text = "Create Your Account",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )

                        Text(
                            text = "Start learning with SkillShareX",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 32.dp)
                        )

                        // Full Name Field
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Full Name") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            enabled = !isLoading,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF544DCA),
                                unfocusedBorderColor = Color(0xFFD1D5DB),
                                focusedLabelColor = Color(0xFF544DCA)
                            )
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Email Field
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Email Address") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            enabled = !isLoading,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF544DCA),
                                unfocusedBorderColor = Color(0xFFD1D5DB),
                                focusedLabelColor = Color(0xFF544DCA)
                            )
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Password Field
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Password") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) {
                                            Icons.Default.VisibilityOff
                                        } else {
                                            Icons.Default.Visibility
                                        },
                                        contentDescription = if (passwordVisible) {
                                            "Hide password"
                                        } else {
                                            "Show password"
                                        },
                                        tint = Color(0xFF6B7280)
                                    )
                                }
                            },
                            enabled = !isLoading,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF544DCA),
                                unfocusedBorderColor = Color(0xFFD1D5DB),
                                focusedLabelColor = Color(0xFF544DCA)
                            )
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Confirm Password Field
                        val passwordsMismatch =
                            confirmPassword.isNotEmpty() && confirmPassword != password
                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = { confirmPassword = it },
                            label = { Text("Confirm Password") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            isError = passwordsMismatch,
                            supportingText = if (passwordsMismatch) {
                                {
                                    Text(
                                        text = "Passwords do not match",
                                        color = Color(0xFFEF4444)
                                    )
                                }
                            } else {
                                null
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            visualTransformation = if (confirmPasswordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { confirmPasswordVisible = !confirmPasswordVisible }
                                ) {
                                    Icon(
                                        imageVector = if (confirmPasswordVisible) {
                                            Icons.Default.VisibilityOff
                                        } else {
                                            Icons.Default.Visibility
                                        },
                                        contentDescription = if (confirmPasswordVisible) {
                                            "Hide confirm password"
                                        } else {
                                            "Show confirm password"
                                        },
                                        tint = Color(0xFF6B7280)
                                    )
                                }
                            },
                            enabled = !isLoading,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF544DCA),
                                unfocusedBorderColor = Color(0xFFD1D5DB),
                                focusedLabelColor = Color(0xFF544DCA),
                                errorBorderColor = Color(0xFFEF4444),
                                errorLabelColor = Color(0xFFEF4444)
                            )
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Phone Field
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { input ->
                                if (input.all { it.isDigit() } && input.length <= 15) {
                                    phone = input
                                }
                            },
                            label = { Text("Phone Number") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            enabled = !isLoading,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF544DCA),
                                unfocusedBorderColor = Color(0xFFD1D5DB),
                                focusedLabelColor = Color(0xFF544DCA)
                            )
                        )

                        // Error Message
                        if (errorMsg.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = errorMsg,
                                color = Color(0xFFEF4444),
                                fontSize = 13.sp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(modifier = Modifier.height(32.dp))

                        // Sign Up Button
                        Button(
                            onClick = {
                                val trimmedName = name.trim()
                                val trimmedEmail = email.trim().lowercase()
                                val trimmedPhone = phone.trim()

                                if (trimmedName.isEmpty() || trimmedEmail.isEmpty() ||
                                    password.isBlank() || confirmPassword.isBlank() ||
                                    trimmedPhone.isEmpty()
                                ) {
                                    errorMsg = "All fields are required"
                                    return@Button
                                }

                                if (!Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
                                    errorMsg = "Enter a valid email address"
                                    return@Button
                                }

                                if (password.length < 6) {
                                    errorMsg = "Password must be at least 6 characters"
                                    return@Button
                                }

                                if (password != confirmPassword) {
                                    errorMsg = "Passwords do not match"
                                    return@Button
                                }

                                if (trimmedPhone.length < 10) {
                                    Toast.makeText(
                                        context,
                                        "Enter valid mobile number",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    return@Button
                                }

                                isLoading = true
                                errorMsg = ""
                                infoMsg = ""

                                scope.launch {
                                    try {
                                        val response = AuthApiClient.api.register(
                                            name = trimmedName,
                                            email = trimmedEmail,
                                            password = password,
                                            phone = trimmedPhone
                                        )

                                        if (response.isSuccessful) {
                                            val body = response.body()
                                            if (body?.success == true) {
                                                pendingEmail = trimmedEmail
                                                otpCode = ""
                                                resendCountdown = extractCooldownSeconds(
                                                    body,
                                                    "resend_cooldown",
                                                    60
                                                )
                                                infoMsg = body.message
                                                isOtpStep = true
                                            } else {
                                                errorMsg = body?.message ?: "Registration failed"
                                            }
                                        } else {
                                            errorMsg = "Server error"
                                        }
                                    } catch (e: Exception) {
                                        errorMsg = e.message ?: "Network error"
                                    } finally {
                                        isLoading = false
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF544DCA)
                            ),
                            enabled = !isLoading
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = "Sign Up",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        // Login Link
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Already have an account?",
                                color = Color(0xFF6B7280),
                                fontSize = 14.sp
                            )
                            TextButton(onClick = onBackToLogin) {
                                Text(
                                    text = "Login",
                                    color = Color(0xFF544DCA),
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    } else {
                        /* ---------- STEP 2: EMAIL OTP VERIFICATION ---------- */
                        Text(
                            text = "Verify Your Email",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF111827),
                            modifier = Modifier.padding(bottom = 8.dp)
                        )

                        Text(
                            text = "Enter the 6-digit OTP sent to\n$pendingEmail",
                            fontSize = 14.sp,
                            color = Color(0xFF6B7280),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(bottom = 24.dp)
                        )

                        OutlinedTextField(
                            value = otpCode,
                            onValueChange = { input ->
                                if (input.all { it.isDigit() } && input.length <= 6) {
                                    otpCode = input
                                }
                            },
                            label = { Text("6-Digit OTP") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            enabled = !isLoading,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF544DCA),
                                unfocusedBorderColor = Color(0xFFD1D5DB),
                                focusedLabelColor = Color(0xFF544DCA)
                            )
                        )

                        if (infoMsg.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = infoMsg,
                                color = Color(0xFF065F46),
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (errorMsg.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = errorMsg,
                                color = Color(0xFFEF4444),
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(modifier = Modifier.height(28.dp))

                        // Verify Button
                        Button(
                            onClick = {
                                if (otpCode.length != 6) {
                                    errorMsg = "Please enter the 6-digit OTP"
                                    return@Button
                                }

                                isLoading = true
                                errorMsg = ""
                                infoMsg = ""

                                scope.launch {
                                    try {
                                        val response = AuthApiClient.api.verifyRegistrationOtp(
                                            email = pendingEmail,
                                            otp = otpCode
                                        )
                                        if (response.isSuccessful) {
                                            val body = response.body()
                                            if (body?.success == true) {
                                                Toast.makeText(
                                                    context,
                                                    body.message.ifBlank { "Email verified successfully!" },
                                                    Toast.LENGTH_LONG
                                                ).show()
                                                onSignUpSuccess()
                                            } else {
                                                errorMsg = body?.message ?: "Invalid OTP"
                                            }
                                        } else {
                                            errorMsg = "Server error"
                                        }
                                    } catch (e: Exception) {
                                        errorMsg = e.message ?: "Network error"
                                    } finally {
                                        isLoading = false
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF544DCA)
                            ),
                            enabled = !isLoading
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = "Verify Email",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Resend OTP Button with cooldown timer
                        TextButton(
                            onClick = {
                                isLoading = true
                                errorMsg = ""
                                infoMsg = ""

                                scope.launch {
                                    try {
                                        val response = AuthApiClient.api.resendRegistrationOtp(
                                            email = pendingEmail
                                        )
                                        if (response.isSuccessful) {
                                            val body = response.body()
                                            if (body?.success == true) {
                                                otpCode = ""
                                                resendCountdown = extractCooldownSeconds(
                                                    body,
                                                    "resend_cooldown",
                                                    60
                                                )
                                                infoMsg = body.message
                                            } else {
                                                val retryAfter = extractCooldownSeconds(
                                                    body,
                                                    "retry_after",
                                                    0
                                                )
                                                if (retryAfter > 0) {
                                                    resendCountdown = retryAfter
                                                }
                                                errorMsg = body?.message ?: "Unable to resend OTP"
                                            }
                                        } else {
                                            errorMsg = "Server error"
                                        }
                                    } catch (e: Exception) {
                                        errorMsg = e.message ?: "Network error"
                                    } finally {
                                        isLoading = false
                                    }
                                }
                            },
                            enabled = !isLoading && resendCountdown == 0
                        ) {
                            Text(
                                text = if (resendCountdown > 0) {
                                    "Resend OTP in ${resendCountdown}s"
                                } else {
                                    "Resend OTP"
                                },
                                color = if (!isLoading && resendCountdown == 0) {
                                    Color(0xFF544DCA)
                                } else {
                                    Color(0xFF9CA3AF)
                                },
                                fontWeight = FontWeight.Medium
                            )
                        }

                        TextButton(
                            onClick = {
                                isOtpStep = false
                                otpCode = ""
                                errorMsg = ""
                                infoMsg = ""
                            },
                            enabled = !isLoading
                        ) {
                            Text(
                                text = "Change Email",
                                color = Color(0xFF6B7280),
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
