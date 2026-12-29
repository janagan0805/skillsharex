package com.example.skillsharex

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.skillsharex.navigation.RootNavHost
import com.example.skillsharex.ui.theme.SkillShareXTheme
import com.example.skillsharex.utils.SecureTokenStore
import com.example.skillsharex.utils.SessionManager

class MainActivity : ComponentActivity() {
    @RequiresApi(Build.VERSION_CODES.P)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SecureTokenStore.init(applicationContext)
        val sessionManager = SessionManager(applicationContext)

        setContent {
            var isDarkMode by remember { mutableStateOf(sessionManager.isDarkMode()) }

            SkillShareXTheme(
                darkTheme = isDarkMode,
                onToggleDark = { enabled ->
                    isDarkMode = enabled
                    sessionManager.saveDarkMode(enabled)
                }
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    RootNavHost()
                }
            }
        }
    }
}
