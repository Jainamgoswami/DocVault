package com.bookvoice.documentreader.storage

import androidx.compose.runtime.Composable
import com.bookvoice.documentreader.model.AppSettings
import com.bookvoice.documentreader.model.Folder
import com.bookvoice.documentreader.model.Document

data class PickedDocument(
    val name: String,
    val bytes: ByteArray,
    val mimeType: String?,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PickedDocument) return false
        return name == other.name && bytes.contentEquals(other.bytes) && mimeType == other.mimeType
    }
    override fun hashCode(): Int = name.hashCode() * 31 + bytes.contentHashCode()
}

expect fun documentsDirectory(): String

expect fun writeFile(path: String, bytes: ByteArray): Boolean
expect fun readFile(path: String): ByteArray?
expect fun deleteFile(path: String): Boolean
expect fun fileExists(path: String): Boolean
expect fun fileSize(path: String): Long

expect fun loadSettings(): AppSettings
expect fun saveSettings(settings: AppSettings)

expect fun loadDocuments(): List<Document>
expect fun saveDocuments(docs: List<Document>)

expect fun loadFolders(): List<Folder>
expect fun saveFolders(folders: List<Folder>)

@Composable
expect fun rememberDocumentPicker(onResult: (PickedDocument?) -> Unit): () -> Unit

@Composable
expect fun rememberCameraCapture(onResult: (PickedDocument?) -> Unit): () -> Unit


expect fun shareFile(path: String, mimeType: String?)

expect fun openFile(path: String, mimeType: String?)

expect fun formatTimestamp(millis: Long): String