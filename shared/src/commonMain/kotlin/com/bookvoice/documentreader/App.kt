package com.bookvoice.documentreader

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.bookvoice.documentreader.model.AppSettings
import com.bookvoice.documentreader.model.Document
import com.bookvoice.documentreader.model.Folder
import com.bookvoice.documentreader.storage.documentsDirectory
import com.bookvoice.documentreader.storage.loadDocuments
import com.bookvoice.documentreader.storage.loadFolders
import com.bookvoice.documentreader.storage.loadSettings
import com.bookvoice.documentreader.storage.saveDocuments
import com.bookvoice.documentreader.storage.saveFolders
import com.bookvoice.documentreader.storage.saveSettings
import com.bookvoice.documentreader.storage.shareFile
import com.bookvoice.documentreader.ui.PlatformBackHandler
import com.bookvoice.documentreader.ui.home.HomeScreen
import com.bookvoice.documentreader.ui.login.LoginScreen
import com.bookvoice.documentreader.ui.theme.DocVaultTheme
import com.bookvoice.documentreader.ui.viewer.ViewerScreen

enum class Screen { Login, Home, Viewer }

@Composable
@Suppress("FunctionName")
fun App() {
    var settings by remember { mutableStateOf(loadSettings()) }
    var documents by remember { mutableStateOf(loadDocuments()) }
    var folders by remember { mutableStateOf(loadFolders()) }
    var screen by remember { mutableStateOf(if (settings.email.isBlank()) Screen.Login else Screen.Home) }
    var selectedDoc by remember { mutableStateOf<Document?>(null) }
    val systemDark = isSystemInDarkTheme()
    val darkTheme = settings.darkTheme ?: systemDark

    DocVaultTheme(darkTheme = darkTheme) {
        PlatformBackHandler(enabled = screen == Screen.Viewer) { screen = Screen.Home }
        when (screen) {
            Screen.Login -> LoginScreen(onLogin = { email ->
                val newSettings = settings.copy(email = email)
                settings = newSettings
                saveSettings(newSettings)
                screen = Screen.Home
            })
            Screen.Home -> HomeScreen(
                email = settings.email,
                documents = documents,
                folders = folders,
                darkTheme = darkTheme,
                onToggleTheme = {
                    val newSettings = settings.copy(darkTheme = !darkTheme)
                    settings = newSettings
                    saveSettings(newSettings)
                },
                onDocumentsChange = { newDocs ->
                    documents = newDocs
                    saveDocuments(newDocs)
                },
                onFoldersChange = { newFolders ->
                    folders = newFolders
                    saveFolders(newFolders)
                },
                onOpen = { doc ->
                    selectedDoc = doc
                    screen = Screen.Viewer
                },
                onLogout = {
                    val newSettings = AppSettings()
                    settings = newSettings
                    saveSettings(newSettings)
                    screen = Screen.Login
                },
            )
            Screen.Viewer -> {
                val doc = selectedDoc
                if (doc != null) {
                    ViewerScreen(
                        document = doc,
                        onBack = { screen = Screen.Home },
                        onShare = { shareDoc(doc) },
                    )
                } else {
                    screen = Screen.Home
                }
            }
        }
    }
}

private fun shareDoc(doc: Document) {
    val path = "${documentsDirectory()}/${doc.relativePath}"
    shareFile(path, doc.mimeType)
}