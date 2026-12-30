package com.mdcapp.ui.utils

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import com.mdcapp.domain.logic.SharedDocument

@Composable
expect fun AppBackHandler(enabled: Boolean = true, onBack: () -> Unit)

@Composable
expect fun getScreenWidthDp(): Dp

@Composable
expect fun rememberFilePickerLauncher(onFilePicked: (SharedDocument) -> Unit): () -> Unit

expect fun showToast(message: String)

expect fun closeApp()

expect fun shareText(text: String, title: String = "Compartir")

interface AppInstaller {
    fun downloadAndInstall(url: String, version: String)
}

expect fun getAppInstaller(context: Any? = null): AppInstaller

expect val isAndroid: Boolean
