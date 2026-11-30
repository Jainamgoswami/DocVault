package com.bookvoice.documentreader.model

data class Document(
    val id: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val addedAtMillis: Long,
    val relativePath: String,
    val folderId: String? = null,
) {
    fun sizeLabel(): String {
        if (sizeBytes < 1024) return "$sizeBytes B"
        val kb = sizeBytes / 1024.0
        if (kb < 1024) return "${kotlin.math.round(kb * 10) / 10} KB"
        val mb = kb / 1024.0
        return "${kotlin.math.round(mb * 10) / 10} MB"
    }

    fun dateLabel(): String = com.bookvoice.documentreader.storage.formatTimestamp(addedAtMillis)
}

data class Folder(
    val id: String,
    val name: String,
    val createdAtMillis: Long,
)

data class AppSettings(
    val email: String = "",
    val darkTheme: Boolean? = null,
)