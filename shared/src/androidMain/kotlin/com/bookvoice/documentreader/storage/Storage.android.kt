package com.bookvoice.documentreader.storage

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.bookvoice.documentreader.AppContext
import com.bookvoice.documentreader.model.AppSettings
import com.bookvoice.documentreader.model.Document
import com.bookvoice.documentreader.model.Folder
import java.io.File
import kotlin.time.Clock

actual fun documentsDirectory(): String {
    val dir = File(AppContext.context.filesDir, "documents")
    if (!dir.exists()) dir.mkdirs()
    return dir.absolutePath
}

actual fun writeFile(path: String, bytes: ByteArray): Boolean = try {
    File(path).writeBytes(bytes)
    true
} catch (e: Exception) {
    false
}

actual fun readFile(path: String): ByteArray? = try {
    val f = File(path)
    if (f.exists()) f.readBytes() else null
} catch (e: Exception) {
    null
}

actual fun deleteFile(path: String): Boolean = try {
    File(path).delete()
} catch (e: Exception) {
    false
}

actual fun fileExists(path: String): Boolean = File(path).exists()

actual fun fileSize(path: String): Long = try {
    File(path).length()
} catch (e: Exception) {
    0L
}

private const val SEP = "\u001F"

actual fun loadSettings(): AppSettings {
    val prefs = AppContext.context.getSharedPreferences("docvault", android.content.Context.MODE_PRIVATE)
    val dark = if (prefs.contains("darkTheme")) prefs.getBoolean("darkTheme", false) else null
    return AppSettings(
        email = prefs.getString("email", "") ?: "",
        darkTheme = dark,
    )
}

actual fun saveSettings(settings: AppSettings) {
    val prefs = AppContext.context.getSharedPreferences("docvault", android.content.Context.MODE_PRIVATE)
    prefs.edit().apply {
        putString("email", settings.email)
        if (settings.darkTheme == null) remove("darkTheme") else putBoolean("darkTheme", settings.darkTheme)
        apply()
    }
}

actual fun loadDocuments(): List<Document> {
    val file = File(AppContext.context.filesDir, "documents.txt")
    if (!file.exists()) return emptyList()
    return file.readLines().mapNotNull { line ->
        if (line.isBlank()) null else {
            val parts = line.split(SEP)
            if (parts.size < 6) null else Document(
                id = parts[0],
                name = parts[1],
                mimeType = parts[2],
                sizeBytes = parts[3].toLongOrNull() ?: 0L,
                addedAtMillis = parts[4].toLongOrNull() ?: 0L,
                relativePath = parts[5],
                folderId = parts.getOrElse(6) { "" }.ifBlank { null },
            )
        }
    }
}

actual fun saveDocuments(docs: List<Document>) {
    val file = File(AppContext.context.filesDir, "documents.txt")
    file.writeText(docs.joinToString("\n") { d ->
        listOf(d.id, d.name.replace(SEP, " "), d.mimeType, d.sizeBytes.toString(), d.addedAtMillis.toString(), d.relativePath, d.folderId ?: "").joinToString(SEP)
    })
}

actual fun loadFolders(): List<Folder> {
    val file = File(AppContext.context.filesDir, "folders.txt")
    if (!file.exists()) return emptyList()
    return file.readLines().mapNotNull { line ->
        if (line.isBlank()) null else {
            val parts = line.split(SEP)
            if (parts.size < 3) null else Folder(
                id = parts[0],
                name = parts[1],
                createdAtMillis = parts[2].toLongOrNull() ?: 0L,
            )
        }
    }
}

actual fun saveFolders(folders: List<Folder>) {
    val file = File(AppContext.context.filesDir, "folders.txt")
    file.writeText(folders.joinToString("\n") { f ->
        listOf(f.id, f.name.replace(SEP, " "), f.createdAtMillis.toString()).joinToString(SEP)
    })
}

@Composable
actual fun rememberDocumentPicker(onResult: (PickedDocument?) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) {
            onResult(null)
            return@rememberLauncherForActivityResult
        }
        val cr = context.contentResolver
        var name = "document"
        cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) name = c.getString(idx) ?: name
            }
        }
        val mime = cr.getType(uri) ?: "application/octet-stream"
        val bytes = cr.openInputStream(uri)?.use { it.readBytes() }
        if (bytes == null) onResult(null) else onResult(PickedDocument(name, bytes, mime))
    }
    return { launcher.launch(arrayOf("*/*")) }
}

actual fun formatTimestamp(millis: Long): String {
    val sdf = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault())
    return sdf.format(java.util.Date(millis))
}

@Composable
actual fun rememberCameraCapture(onResult: (PickedDocument?) -> Unit): () -> Unit {
    val context = LocalContext.current
    var photoFile by remember { mutableStateOf<File?>(null) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val f = photoFile
        if (success && f != null && f.exists()) {
            val bytes = f.readBytes()
            onResult(PickedDocument("photo_${Clock.System.now().toEpochMilliseconds()}.jpg", bytes, "image/jpeg"))
            f.delete()
        } else {
            onResult(null)
        }
    }
    return {
        val f = File(context.cacheDir, "camera_${Clock.System.now().toEpochMilliseconds()}.jpg")
        photoFile = f
        val uri = androidx.core.content.FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", f
        )
        launcher.launch(uri)
    }
}

actual fun openFile(path: String, mimeType: String?) {
    val ctx = AppContext.context
    try {
        val file = File(path)
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType ?: "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
    } catch (e: Exception) {
        shareFile(path, mimeType)
    }
}

actual fun shareFile(path: String, mimeType: String?) {
    val ctx = AppContext.context
    try {
        val file = File(path)
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType ?: "*/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(Intent.createChooser(intent, "Share document").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    } catch (e: Exception) {
        // fallback: try opening
    }
}
