package com.purecopy.reader

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.purecopy.reader.core.ui.theme.PureCopyTheme
import com.purecopy.reader.di.AppContainer
import com.purecopy.reader.ui.AppNavigator
import com.purecopy.reader.ui.AppRoot

fun main() = application {
    val container = remember { AppContainer() }
    val navigator = remember { AppNavigator() }
    val prefs by container.prefs.settings.collectAsState()

    PureCopyTheme(themeMode = prefs.themeMode, dynamicColor = false) {
        Window(
            onCloseRequest = ::exitApplication,
            title = "CopyCopy — 漫画 & 轻小说阅读器",
            state = rememberWindowState(width = 1200.dp, height = 820.dp),
        ) {
            Surface(color = MaterialTheme.colorScheme.background) {
                AppRoot(container = container, navigator = navigator)
            }
        }
    }
}
