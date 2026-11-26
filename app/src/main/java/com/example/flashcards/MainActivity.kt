package com.example.flashcards

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.flashcards.ui.FlashCardsApp
import com.example.flashcards.ui.FlashCardsViewModel
import com.example.flashcards.ui.FlashCardsViewModelFactory
import com.example.flashcards.data.FlashCardsDatabase

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = FlashCardsDatabase.getInstance(applicationContext).flashCardsDao()
        setContent {
            val vm: FlashCardsViewModel = viewModel(factory = FlashCardsViewModelFactory(dao))
            val prefs = getSharedPreferences("flashcards_settings", MODE_PRIVATE)
            var themeMode by remember { mutableStateOf(prefs.getString("theme_mode", "light") ?: "light") }
            val dark = when (themeMode) {
                "dark" -> true
                "system" -> androidx.compose.foundation.isSystemInDarkTheme()
                else -> false
            }
            FlashCardsTheme(dark) { FlashCardsApp(vm, themeMode, { mode -> themeMode = mode; prefs.edit().putString("theme_mode", mode).apply() }) }
        }
    }
}

@Composable
private fun FlashCardsTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            view.context.findActivity()?.window?.let { window ->
                window.statusBarColor = if (darkTheme) android.graphics.Color.rgb(16, 18, 17) else android.graphics.Color.rgb(247, 248, 247)
                window.navigationBarColor = if (darkTheme) android.graphics.Color.rgb(16, 18, 17) else android.graphics.Color.rgb(247, 248, 247)
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    val scheme = if (darkTheme) darkColorScheme(
        primary = Color(0xFF79C99A), onPrimary = Color(0xFF102719),
        secondary = Color(0xFF79C99A), background = Color(0xFF101211),
        surface = Color(0xFF191D1A), surfaceVariant = Color(0xFF242A26),
        onBackground = Color(0xFFE8EEE9), onSurface = Color(0xFFE8EEE9),
        onSurfaceVariant = Color(0xFFABB5AE), outline = Color(0xFF414A44)
    ) else lightColorScheme(
        primary = Color(0xFF39845B), onPrimary = Color.White,
        secondary = Color(0xFF39845B), background = Color(0xFFF7F8F7),
        surface = Color.White, surfaceVariant = Color(0xFFE8F2EB),
        onBackground = Color(0xFF26332B), onSurface = Color(0xFF26332B),
        onSurfaceVariant = Color(0xFF657168), outline = Color(0xFFD8DED9)
    )
    MaterialTheme(colorScheme = scheme) { Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() } }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
