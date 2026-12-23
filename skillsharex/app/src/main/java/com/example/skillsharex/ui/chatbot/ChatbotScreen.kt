package com.example.skillsharex.ui.chatbot

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.skillsharex.model.chatbot.ChatMessage
import com.example.skillsharex.model.chatbot.NavigationActionPayload
import com.example.skillsharex.model.chatbot.VoiceAssistantState
import com.example.skillsharex.utils.SessionManager
import com.example.skillsharex.viewmodel.ChatbotViewModel
import java.util.Locale

private val AppPrimary = Color(0xFF544DCA)
private val UserBubble = Color(0xFF544DCA)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatbotScreen(
    navController: NavController,
    viewModel: ChatbotViewModel = viewModel()
) {
    val context = LocalContext.current
    val sessionManager = remember(context) { SessionManager(context) }
    val userId = remember(sessionManager) {
        sessionManager.getUserId().takeIf { it > 0 }
    }
    val userName = remember(sessionManager) { sessionManager.getUserName() }

    // Bind strictly to current authenticated user (clears old user's chat history on account switch)
    LaunchedEffect(userId, userName) {
        viewModel.bindUserSession(userId, userName)
    }

    // Track TTS readiness safely
    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                instance?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        viewModel.updateVoiceState(VoiceAssistantState.SPEAKING)
                    }

                    override fun onDone(utteranceId: String?) {
                        viewModel.updateVoiceState(VoiceAssistantState.IDLE)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        viewModel.updateVoiceState(VoiceAssistantState.ERROR, "Speech playback failed.")
                    }
                })
            }
        }
        instance
    }

    fun speakText(text: String) {
        if (!ttsReady) {
            viewModel.updateVoiceState(VoiceAssistantState.IDLE)
            return
        }
        val locale = if (viewModel.voiceLanguage == "ta-IN") Locale("ta", "IN") else Locale("en", "IN")
        val langResult = tts.setLanguage(locale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.setLanguage(Locale.ENGLISH)
        }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "skillsharex_reply_${System.currentTimeMillis()}")
    }

    fun stopVoiceOutput() {
        runCatching { tts.stop() }
    }

    // Prevent duplicate SpeechRecognizer sessions
    var speechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var isListeningSessionActive by remember { mutableStateOf(false) }

    fun stopListeningSession(newState: VoiceAssistantState = VoiceAssistantState.DISCONNECTED) {
        isListeningSessionActive = false
        stopVoiceOutput()
        runCatching {
            speechRecognizer?.cancel()
            speechRecognizer?.stopListening()
        }
        viewModel.updateLiveTranscript("")
        viewModel.updateVoiceState(newState)
    }

    fun startListeningSession() {
        if (isListeningSessionActive) return
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            viewModel.updateVoiceState(
                VoiceAssistantState.ERROR,
                "Voice recognition is not available on this device. You can keep using text chat."
            )
            return
        }

        stopVoiceOutput()
        viewModel.updateVoiceState(VoiceAssistantState.CONNECTING)
        viewModel.updateLiveTranscript("")

        val recognizer = speechRecognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also {
            speechRecognizer = it
        }

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListeningSessionActive = true
                viewModel.updateVoiceState(VoiceAssistantState.LISTENING)
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                isListeningSessionActive = false
                if (viewModel.voiceState == VoiceAssistantState.LISTENING) {
                    viewModel.updateVoiceState(VoiceAssistantState.PROCESSING)
                }
            }

            override fun onError(error: Int) {
                isListeningSessionActive = false
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "I didn't catch that. Tap mic to try again."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Tap mic to speak."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Network unavailable for voice input. You can use text chat."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        "Microphone permission is required for voice mode."
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                        "Microphone is busy. Please wait a moment and retry."
                    else -> "Voice input encountered an issue. You can continue with text chat."
                }
                viewModel.updateLiveTranscript("")
                viewModel.updateVoiceState(VoiceAssistantState.ERROR, msg)
            }

            override fun onResults(results: Bundle?) {
                isListeningSessionActive = false
                val spokenText = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()

                if (spokenText.isEmpty()) {
                    viewModel.updateVoiceState(VoiceAssistantState.ERROR, "No speech recognized. Please try again.")
                    return
                }

                viewModel.sendMessage(
                    userId = userId,
                    explicitText = spokenText,
                    fromVoice = true,
                    onAssistantReply = { replyText -> speakText(replyText) },
                    onNavigationAction = { navAction ->
                        viewModel.executeValidatedNavigation(navController, navAction)
                    }
                )
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    viewModel.updateLiveTranscript(partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, viewModel.voiceLanguage)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, viewModel.voiceLanguage)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        try {
            recognizer.startListening(intent)
        } catch (_: Exception) {
            isListeningSessionActive = false
            viewModel.updateVoiceState(
                VoiceAssistantState.ERROR,
                "Could not start microphone. Please use text mode or retry."
            )
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startListeningSession()
        } else {
            viewModel.updateVoiceState(
                VoiceAssistantState.ERROR,
                "Microphone permission denied. Text chat remains available."
            )
        }
    }

    fun onMicButtonClick() {
        val current = viewModel.voiceState
        if (current == VoiceAssistantState.LISTENING ||
            current == VoiceAssistantState.CONNECTING ||
            current == VoiceAssistantState.SPEAKING
        ) {
            stopListeningSession(VoiceAssistantState.DISCONNECTED)
            return
        }

        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPermission) {
            startListeningSession()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Proper cleanup when exiting the screen (never leak mic or TTS!)
    DisposableEffect(Unit) {
        onDispose {
            isListeningSessionActive = false
            runCatching { speechRecognizer?.destroy() }
            runCatching {
                tts.stop()
                tts.shutdown()
            }
        }
    }

    val messages = viewModel.messages
    val inputText = viewModel.inputText
    val canSend = inputText.isNotBlank() && !viewModel.isTyping
    val voiceActive = viewModel.voiceState != VoiceAssistantState.IDLE

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("SkillShareX AI", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                        Text(
                            text = if (userName.isNullOrBlank()) "Voice & Smart Assistant" else "Personalized for $userName",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        stopListeningSession(VoiceAssistantState.IDLE)
                        navController.popBackStack()
                    }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    // EN / Tamil language toggle chip
                    Surface(
                        onClick = {
                            val next = if (viewModel.voiceLanguage == "ta-IN") "en-IN" else "ta-IN"
                            viewModel.setLanguage(next)
                        },
                        color = Color.White.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.padding(end = 10.dp)
                    ) {
                        Text(
                            text = if (viewModel.voiceLanguage == "ta-IN") "தமிழ்" else "EN",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AppPrimary)
            )
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {

            /* ---------- VOICE STATUS BANNER ---------- */
            AnimatedVisibility(visible = voiceActive) {
                Surface(
                    color = when (viewModel.voiceState) {
                        VoiceAssistantState.ERROR -> MaterialTheme.colorScheme.errorContainer
                        VoiceAssistantState.LISTENING, VoiceAssistantState.SPEAKING -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (viewModel.voiceState == VoiceAssistantState.ERROR) {
                                Icons.Default.Mic
                            } else {
                                Icons.Default.GraphicEq
                            },
                            contentDescription = null,
                            tint = if (viewModel.voiceState == VoiceAssistantState.ERROR) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = viewModel.voiceState.label,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (viewModel.voiceState == VoiceAssistantState.ERROR) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            val subText = viewModel.voiceError?.takeIf { viewModel.voiceState == VoiceAssistantState.ERROR }
                                ?: viewModel.liveTranscript.takeIf { it.isNotBlank() }
                            if (!subText.isNullOrBlank()) {
                                Text(
                                    text = subText,
                                    fontSize = 12.sp,
                                    color = if (viewModel.voiceState == VoiceAssistantState.ERROR) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }

                        if (viewModel.voiceState == VoiceAssistantState.ERROR ||
                            viewModel.voiceState == VoiceAssistantState.DISCONNECTED
                        ) {
                            TextButton(onClick = { onMicButtonClick() }) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Retry", fontSize = 12.sp)
                            }
                        } else if (viewModel.voiceState == VoiceAssistantState.LISTENING ||
                            viewModel.voiceState == VoiceAssistantState.SPEAKING ||
                            viewModel.voiceState == VoiceAssistantState.CONNECTING
                        ) {
                            IconButton(onClick = { stopListeningSession(VoiceAssistantState.DISCONNECTED) }) {
                                Icon(
                                    Icons.Default.Stop,
                                    contentDescription = "Stop Voice",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            /* ---------- MESSAGES ---------- */
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
                reverseLayout = true
            ) {
                if (viewModel.isTyping) {
                    item {
                        AppChatBubble(
                            message = ChatMessage(text = "Thinking…", isUser = false),
                            onNavigate = {}
                        )
                    }
                }

                items(messages.reversed()) { message ->
                    AppChatBubble(
                        message = message,
                        onNavigate = { action ->
                            viewModel.executeValidatedNavigation(navController, action)
                        }
                    )
                }
            }

            /* ---------- INPUT BAR (Text + Mic + Send) ---------- */
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .imePadding()
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Voice Microphone Button
                val isMicBusy = viewModel.voiceState == VoiceAssistantState.LISTENING ||
                    viewModel.voiceState == VoiceAssistantState.CONNECTING ||
                    viewModel.voiceState == VoiceAssistantState.SPEAKING
                IconButton(
                    onClick = { onMicButtonClick() },
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(
                            if (isMicBusy) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primaryContainer
                        )
                ) {
                    Icon(
                        imageVector = if (isMicBusy) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = if (isMicBusy) "Stop Voice" else "Speak",
                        tint = if (isMicBusy) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(24.dp))
                        .padding(horizontal = 14.dp, vertical = 2.dp)
                ) {
                    TextField(
                        value = inputText,
                        onValueChange = viewModel::onInputChange,
                        placeholder = {
                            Text(
                                if (viewModel.voiceLanguage == "ta-IN") "தமிழில் அல்லது ஆங்கிலத்தில் கேளுங்கள்…"
                                else "Ask or say \"Open My Learnings\"…",
                                fontSize = 13.sp
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = false,
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (canSend) {
                                    viewModel.sendMessage(
                                        userId = userId,
                                        onNavigationAction = { navAction ->
                                            viewModel.executeValidatedNavigation(navController, navAction)
                                        }
                                    )
                                }
                            }
                        ),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        )
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = {
                        viewModel.sendMessage(
                            userId = userId,
                            onNavigationAction = { navAction ->
                                viewModel.executeValidatedNavigation(navController, navAction)
                            }
                        )
                    },
                    enabled = canSend,
                    modifier = Modifier
                        .size(46.dp)
                        .background(
                            color = if (canSend) AppPrimary else AppPrimary.copy(alpha = 0.45f),
                            shape = CircleShape
                        )
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun AppChatBubble(
    message: ChatMessage,
    onNavigate: (NavigationActionPayload) -> Unit
) {
    val isUser = message.isUser
    val bubbleColor = when {
        isUser -> UserBubble
        message.isError -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val textColor = when {
        isUser -> Color.White
        message.isError -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Column(
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .background(
                        color = bubbleColor,
                        shape = RoundedCornerShape(
                            topStart = 16.dp,
                            topEnd = 16.dp,
                            bottomEnd = if (isUser) 4.dp else 16.dp,
                            bottomStart = if (isUser) 16.dp else 4.dp
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = message.text,
                    color = textColor,
                    fontSize = 14.sp
                )
            }

            // Optional validated navigation chip on assistant replies
            val navAction = message.navigationAction
            if (!isUser && navAction != null && navAction.action.isNotBlank() && navAction.action != "none") {
                Spacer(Modifier.height(4.dp))
                Surface(
                    onClick = { onNavigate(navAction) },
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.OpenInNew,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "Open ${navAction.label ?: "Screen"}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }
}
