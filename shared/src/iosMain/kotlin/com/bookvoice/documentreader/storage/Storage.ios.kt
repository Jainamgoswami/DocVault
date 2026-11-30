package com.bookvoice.documentreader.storage

import com.bookvoice.documentreader.model.AppSettings
import com.bookvoice.documentreader.model.Document
import com.bookvoice.documentreader.model.Folder
import kotlin.time.Clock
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.refTo
import kotlinx.cinterop.usePinned
import platform.Foundation.*
import platform.UIKit.*
import androidx.compose.runtime.Composable
import platform.darwin.NSObject

private const val SEP = "\u001F"
private const val INDEX_FILE = "documents.txt"

@OptIn(ExperimentalForeignApi::class)
actual fun documentsDirectory(): String {
    val paths = NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true)
    val dir = (paths.firstOrNull() as? String) ?: ""
    NSFileManager.defaultManager.createDirectoryAtPath(dir, withIntermediateDirectories = true, attributes = null, error = null)
    return dir
}

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    val n = length.toInt()
    if (n == 0) return ByteArray(0)
    val out = ByteArray(n)
    out.usePinned { pinned ->
        platform.posix.memcpy(pinned.addressOf(0), bytes, n.toULong())
    }
    return out
}

@OptIn(ExperimentalForeignApi::class)
actual fun writeFile(path: String, bytes: ByteArray): Boolean {
    return try {
        if (bytes.isEmpty()) {
            NSFileManager.defaultManager.createFileAtPath(path, contents = null, attributes = null)
            return true
        }
        bytes.usePinned { pinned ->
            val data = NSData.dataWithBytes(pinned.addressOf(0), bytes.size.toULong())
            data.writeToFile(path, atomically = true)
        }
    } catch (e: Exception) {
        false
    }
}

actual fun readFile(path: String): ByteArray? {
    val data = NSData.dataWithContentsOfFile(path) ?: return null
    return data.toByteArray()
}

@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
actual fun deleteFile(path: String): Boolean {
    return try {
        NSFileManager.defaultManager.removeItemAtPath(path, error = null)
    } catch (e: Exception) {
        false
    }
}

actual fun fileExists(path: String): Boolean {
    return NSFileManager.defaultManager.fileExistsAtPath(path)
}

@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
actual fun fileSize(path: String): Long {
    val attrs = NSFileManager.defaultManager.attributesOfItemAtPath(path, error = null)
    val n = attrs?.get(NSFileSize) as? NSNumber
    return n?.longLongValue ?: 0L
}

actual fun loadSettings(): AppSettings {
    val d = NSUserDefaults.standardUserDefaults
    val email = d.stringForKey("email") ?: ""
    val hasDark = d.objectForKey("darkTheme") != null
    val dark = if (hasDark) d.boolForKey("darkTheme") else null
    return AppSettings(email = email, darkTheme = dark)
}

actual fun saveSettings(settings: AppSettings) {
    val d = NSUserDefaults.standardUserDefaults
    d.setObject(settings.email, forKey = "email")
    if (settings.darkTheme == null) d.removeObjectForKey("darkTheme") else d.setBool(settings.darkTheme, forKey = "darkTheme")
    d.synchronize()
}

@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
actual fun loadDocuments(): List<Document> {
    val path = "${documentsDirectory()}/$INDEX_FILE"
    val content = NSString.stringWithContentsOfFile(path, NSUTF8StringEncoding, null) as? String ?: return emptyList()
    return content.lines().mapNotNull { line ->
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

@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
actual fun saveDocuments(docs: List<Document>) {
    val path = "${documentsDirectory()}/$INDEX_FILE"
    val content = docs.joinToString("\n") { d ->
        listOf(d.id, d.name.replace(SEP, " "), d.mimeType, d.sizeBytes.toString(), d.addedAtMillis.toString(), d.relativePath, d.folderId ?: "").joinToString(SEP)
    }
    NSString.create(string = content).writeToFile(path, atomically = true, encoding = NSUTF8StringEncoding, error = null)
}

@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
actual fun loadFolders(): List<Folder> {
    val path = "${documentsDirectory()}/folders.txt"
    val content = NSString.stringWithContentsOfFile(path, NSUTF8StringEncoding, null) as? String ?: return emptyList()
    return content.lines().mapNotNull { line ->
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

@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
actual fun saveFolders(folders: List<Folder>) {
    val path = "${documentsDirectory()}/folders.txt"
    val content = folders.joinToString("\n") { f ->
        listOf(f.id, f.name.replace(SEP, " "), f.createdAtMillis.toString()).joinToString(SEP)
    }
    NSString.create(string = content).writeToFile(path, atomically = true, encoding = NSUTF8StringEncoding, error = null)
}

// File picker

private var pickerCallback: ((PickedDocument?) -> Unit)? = null

private val pickerDelegate: NSObject = object : NSObject(), UIDocumentPickerDelegateProtocol {
    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
        val url = didPickDocumentsAtURLs.firstOrNull() as? NSURL
        if (url == null) {
            pickerCallback?.invoke(null)
            pickerCallback = null
            return
        }
        val accessing = url.startAccessingSecurityScopedResource()
        try {
            val data = NSData.dataWithContentsOfURL(url)
            val bytes = data?.toByteArray() ?: ByteArray(0)
            val name = url.lastPathComponent ?: "document"
            val mime = mimeForName(name)
            pickerCallback?.invoke(PickedDocument(name, bytes, mime))
        } finally {
            if (accessing) url.stopAccessingSecurityScopedResource()
            pickerCallback = null
        }
    }

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
        pickerCallback?.invoke(null)
        pickerCallback = null
    }
}

@Composable
actual fun rememberDocumentPicker(onResult: (PickedDocument?) -> Unit): () -> Unit {
    return {
        pickerCallback = onResult
        val picker = UIDocumentPickerViewController(
            documentTypes = listOf("public.data", "public.content"),
            inMode = UIDocumentPickerMode.UIDocumentPickerModeOpen,
        )
        picker.delegate = pickerDelegate as UIDocumentPickerDelegateProtocol
        val root = UIApplication.sharedApplication.keyWindow?.rootViewController
        root?.presentViewController(picker, animated = true, completion = null)
    }
}

@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
actual fun formatTimestamp(millis: Long): String {
    val date = NSDate.dateWithTimeIntervalSince1970(millis / 1000.0)
    val fmt = NSDateFormatter()
    fmt.dateFormat = "dd/MM/yyyy HH:mm"
    return fmt.stringFromDate(date) ?: millis.toString()
}

// Camera capture (iOS)
private var cameraCallback: ((PickedDocument?) -> Unit)? = null

private val cameraDelegate: NSObject = object : NSObject(), UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {
    override fun imagePickerController(picker: UIImagePickerController, didFinishPickingMediaWithInfo: Map<Any?, *>) {
        val image = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
        picker.dismissViewControllerAnimated(true, completion = null)
        if (image == null) {
            cameraCallback?.invoke(null)
            cameraCallback = null
            return
        }
        // Convert UIImage to JPEG bytes
        val data = UIImageJPEGRepresentation(image, 0.9)
        val bytes = data?.toByteArray() ?: ByteArray(0)
        cameraCallback?.invoke(PickedDocument("photo_${Clock.System.now().toEpochMilliseconds()}.jpg", bytes, "image/jpeg"))
        cameraCallback = null
    }

    override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
        picker.dismissViewControllerAnimated(true, completion = null)
        cameraCallback?.invoke(null)
        cameraCallback = null
    }
}

@Composable
actual fun rememberCameraCapture(onResult: (PickedDocument?) -> Unit): () -> Unit {
    return {
        cameraCallback = onResult
        if (UIImagePickerController.isSourceTypeAvailable(UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera)) {
            val picker = UIImagePickerController()
            picker.sourceType = UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
            picker.delegate = cameraDelegate as UINavigationControllerDelegateProtocol
            val root = UIApplication.sharedApplication.keyWindow?.rootViewController
            root?.presentViewController(picker, animated = true, completion = null)
        } else {
            onResult(null)
            cameraCallback = null
        }
    }
}

actual fun openFile(path: String, mimeType: String?) {
    shareFile(path, mimeType)
}

actual fun shareFile(path: String, mimeType: String?) {
    val url = NSURL.fileURLWithPath(path)
    val vc = UIActivityViewController(activityItems = listOf(url), applicationActivities = null)
    val root = UIApplication.sharedApplication.keyWindow?.rootViewController
    root?.presentViewController(vc, animated = true, completion = null)
}

private fun mimeForName(name: String): String {
    val ext = name.substringAfterLast('.', "").lowercase()
    return when (ext) {
        "pdf" -> "application/pdf"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "gif" -> "image/gif"
        "txt" -> "text/plain"
        "html", "htm" -> "text/html"
        "json" -> "application/json"
        "csv" -> "text/csv"
        "doc" -> "application/msword"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "xls" -> "application/vnd.ms-excel"
        "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "ppt" -> "application/vnd.ms-powerpoint"
        "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        "zip" -> "application/zip"
        else -> "application/octet-stream"
    }
}