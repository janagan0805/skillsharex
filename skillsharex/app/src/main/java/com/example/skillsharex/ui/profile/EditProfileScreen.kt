package com.example.skillsharex.ui.profile

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil.compose.SubcomposeAsyncImage
import com.example.skillsharex.viewmodel.ProfileViewModel

private val HeaderPurple = Color(0xFF544DCA)
private val PrimaryBlue = Color(0xFF1022FF)

@RequiresApi(Build.VERSION_CODES.P)
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditProfileScreen(
    navController: NavController,
    viewModel: ProfileViewModel = viewModel()
) {
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.initSession(context)
        viewModel.fetchProfile()
    }

    var newSkill by remember { mutableStateOf("") }
    var newInterest by remember { mutableStateOf("") }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }

    val userId = viewModel.getCurrentUserId()
    val imagePath = viewModel.profileImagePath.value
    val reloadKey = viewModel.imageReloadKey.longValue
    val imageRequest = remember(userId, imagePath, reloadKey) {
        buildProfileImageRequest(context, userId, imagePath, reloadKey)
    }

    val imagePicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.GetContent()
        ) { uri ->
            if (uri != null) {
                selectedImageUri = uri
                viewModel.errorMessage.value = null
            }
        }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState())
        ) {
            /* ---------------- HEADER ---------------- */
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(HeaderPurple)
                    .statusBarsPadding()
                    .clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp))
                    .padding(horizontal = 20.dp, vertical = 16.dp)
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

                    Text(
                        text = "Edit Profile",
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            /* ---------------- PROFILE PHOTO ---------------- */
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(modifier = Modifier.size(120.dp)) {
                    val displayModel: Any? = selectedImageUri ?: imageRequest

                    if (displayModel != null) {
                        SubcomposeAsyncImage(
                            model = displayModel,
                            loading = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.surface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.dp,
                                        color = HeaderPurple
                                    )
                                }
                            },
                            error = {
                                Icon(
                                    Icons.Default.Person,
                                    contentDescription = "Profile photo placeholder",
                                    tint = HeaderPurple,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(20.dp)
                                )
                            },
                            contentDescription = "Profile photo",
                            modifier = Modifier
                                .size(100.dp)
                                .align(Alignment.Center)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = "Profile photo placeholder",
                            tint = HeaderPurple,
                            modifier = Modifier
                                .size(100.dp)
                                .align(Alignment.Center)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(20.dp)
                        )
                    }

                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "Edit Photo",
                        tint = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(PrimaryBlue)
                            .clickable(enabled = !viewModel.isUploading.value) {
                                imagePicker.launch("image/*")
                            }
                            .padding(6.dp)
                    )
                }

                Spacer(Modifier.height(8.dp))

                if (selectedImageUri != null) {
                    Button(
                        onClick = {
                            val uriToUpload = selectedImageUri ?: return@Button
                            viewModel.uploadProfileImage(
                                context = context,
                                imageUri = uriToUpload,
                                onSuccess = {
                                    selectedImageUri = null
                                    navController.previousBackStackEntry
                                        ?.savedStateHandle
                                        ?.set("profile_updated", true)
                                }
                            )
                        },
                        enabled = !viewModel.isUploading.value,
                        colors = ButtonDefaults.buttonColors(PrimaryBlue)
                    ) {
                        Text(
                            if (viewModel.isUploading.value) "Uploading..." else "Upload Photo",
                            color = Color.White
                        )
                    }
                }

                viewModel.errorMessage.value?.let { error ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = error,
                        color = Color(0xFFDC2626),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            /* ---------------- FORM SECTION ---------------- */
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text("Full Name", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                OutlinedTextField(
                    value = viewModel.name.value,
                    onValueChange = { viewModel.name.value = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )

                Spacer(Modifier.height(14.dp))

                Text("Email Address", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                OutlinedTextField(
                    value = viewModel.email.value,
                    onValueChange = {},
                    modifier = Modifier.fillMaxWidth(),
                    enabled = false,
                    readOnly = true,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )

                Spacer(Modifier.height(14.dp))

                Text("Phone Number", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                OutlinedTextField(
                    value = viewModel.phone.value,
                    onValueChange = { input ->
                        if (input.all { it.isDigit() } && input.length <= 15) {
                            viewModel.phone.value = input
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(14.dp)
                )

                Spacer(Modifier.height(14.dp))

                Text("Role / Position", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                OutlinedTextField(
                    value = viewModel.role.value,
                    onValueChange = {},
                    modifier = Modifier.fillMaxWidth(),
                    enabled = false,
                    readOnly = true,
                    shape = RoundedCornerShape(14.dp)
                )

                Spacer(Modifier.height(20.dp))

                Text("Skills", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    viewModel.skills.forEach { skill ->
                        SkillChip(skill = skill, onRemove = { viewModel.skills.remove(skill) })
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newSkill,
                        onValueChange = { newSkill = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text("Add skill") }
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val trimmed = newSkill.trim()
                            if (trimmed.isNotEmpty() && viewModel.skills.none { it.equals(trimmed, true) }) {
                                viewModel.skills.add(trimmed)
                                newSkill = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(PrimaryBlue)
                    ) { Text("+ Add", color = Color.White) }
                }

                Spacer(Modifier.height(20.dp))

                Text("Interests", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    viewModel.interests.forEach { interest ->
                        SkillChip(skill = interest, onRemove = { viewModel.interests.remove(interest) })
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newInterest,
                        onValueChange = { newInterest = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text("Add interest") }
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val trimmed = newInterest.trim()
                            if (trimmed.isNotEmpty() && viewModel.interests.none { it.equals(trimmed, true) }) {
                                viewModel.interests.add(trimmed)
                                newInterest = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(PrimaryBlue)
                    ) { Text("+ Add", color = Color.White) }
                }
            }

            Spacer(Modifier.height(28.dp))

            Button(
                onClick = {
                    viewModel.saveProfileChanges(context) {
                        navController.previousBackStackEntry
                            ?.savedStateHandle
                            ?.set("profile_updated", true)
                        navController.popBackStack()
                    }
                },
                enabled = !viewModel.isLoading.value && !viewModel.isUploading.value,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(55.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(PrimaryBlue)
            ) {
                Text(
                    if (viewModel.isLoading.value) "Saving..." else "Save Changes",
                    color = Color.White,
                    fontSize = 18.sp
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun SkillChip(
    skill: String,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = HeaderPurple.copy(alpha = 0.15f)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(skill, fontSize = 14.sp, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.width(6.dp))
            Text(
                text = "✕",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.clickable { onRemove() }
            )
        }
    }
}
