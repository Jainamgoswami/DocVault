package com.bookvoice.documentreader.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bookvoice.documentreader.model.Document
import com.bookvoice.documentreader.ui.PlatformBackHandler
import com.bookvoice.documentreader.model.Folder
import com.bookvoice.documentreader.storage.deleteFile
import com.bookvoice.documentreader.storage.openFile
import com.bookvoice.documentreader.storage.documentsDirectory
import com.bookvoice.documentreader.storage.rememberCameraCapture
import com.bookvoice.documentreader.storage.rememberDocumentPicker
import com.bookvoice.documentreader.storage.shareFile
import com.bookvoice.documentreader.storage.writeFile
import kotlin.time.Clock

private enum class SortBy { NEWEST, OLDEST, NAME, SIZE }
private enum class FilterType { ALL, PDF, IMAGE, OTHER }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    email: String,
    documents: List<Document>,
    folders: List<Folder>,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onDocumentsChange: (List<Document>) -> Unit,
    onFoldersChange: (List<Folder>) -> Unit,
    onOpen: (Document) -> Unit,
    onLogout: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var currentFolderId by remember { mutableStateOf<String?>(null) }
    var showDelete by remember { mutableStateOf<Document?>(null) }
    var showLogout by remember { mutableStateOf(false) }
    var showNewFolder by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var moveDoc by remember { mutableStateOf<Document?>(null) }
    var renameDoc by remember { mutableStateOf<Document?>(null) }
    var renameText by remember { mutableStateOf("") }
    var sortBy by remember { mutableStateOf(SortBy.NEWEST) }
    var filterType by remember { mutableStateOf(FilterType.ALL) }
    var showSortMenu by remember { mutableStateOf(false) }

    val currentFolder = folders.find { it.id == currentFolderId }

    PlatformBackHandler(enabled = currentFolderId != null) { currentFolderId = null }

    val picker = rememberDocumentPicker { picked ->
        if (picked != null) {
            val baseDir = documentsDirectory()
            val safeName = picked.name.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val id = (Clock.System.now().toEpochMilliseconds()).toString()
            val relPath = "doc_${id}_$safeName"
            val fullPath = "$baseDir/$relPath"
            if (writeFile(fullPath, picked.bytes)) {
                val newDoc = Document(
                    id = id,
                    name = picked.name,
                    mimeType = picked.mimeType ?: "application/octet-stream",
                    sizeBytes = picked.bytes.size.toLong(),
                    addedAtMillis = Clock.System.now().toEpochMilliseconds(),
                    relativePath = relPath,
                    folderId = currentFolderId,
                )
                onDocumentsChange(documents + newDoc)
            }
        }
    }

    val camera = rememberCameraCapture { picked ->
        if (picked != null) {
            val baseDir = documentsDirectory()
            val safeName = picked.name.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val id = (Clock.System.now().toEpochMilliseconds()).toString()
            val relPath = "doc_${id}_$safeName"
            val fullPath = "$baseDir/$relPath"
            if (writeFile(fullPath, picked.bytes)) {
                val newDoc = Document(
                    id = id,
                    name = picked.name,
                    mimeType = picked.mimeType ?: "image/jpeg",
                    sizeBytes = picked.bytes.size.toLong(),
                    addedAtMillis = Clock.System.now().toEpochMilliseconds(),
                    relativePath = relPath,
                    folderId = currentFolderId,
                )
                onDocumentsChange(documents + newDoc)
            }
        }
    }

    val filteredDocs = documents.filter { it.folderId == currentFolderId }
        .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
        .filter {
            when (filterType) {
                FilterType.ALL -> true
                FilterType.PDF -> it.mimeType.contains("pdf", ignoreCase = true)
                FilterType.IMAGE -> it.mimeType.startsWith("image", ignoreCase = true)
                FilterType.OTHER -> !it.mimeType.contains("pdf", ignoreCase = true) && !it.mimeType.startsWith("image", ignoreCase = true)
            }
        }
        .let { list ->
            when (sortBy) {
                SortBy.NEWEST -> list.sortedByDescending { it.addedAtMillis }
                SortBy.OLDEST -> list.sortedBy { it.addedAtMillis }
                SortBy.NAME -> list.sortedBy { it.name.lowercase() }
                SortBy.SIZE -> list.sortedByDescending { it.sizeBytes }
            }
        }
    val rootFolders = if (currentFolderId == null) folders else emptyList()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (currentFolder == null) "My Documents" else currentFolder.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Signed in as $email",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    if (currentFolderId != null) {
                        IconButton(onClick = { currentFolderId = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            if (darkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = "Toggle theme",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    TextButton(onClick = { showLogout = true }) {
                        Text("Logout", color = MaterialTheme.colorScheme.primary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FloatingActionButton(
                    onClick = { camera() },
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.size(52.dp),
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = "Camera")
                }
                FloatingActionButton(
                    onClick = { picker() },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add document", modifier = Modifier.size(28.dp))
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(8.dp))
            if (currentFolderId == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search...") },
                        leadingIcon = { Icon(Icons.Filled.Search, null, tint = MaterialTheme.colorScheme.primary) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true,
                    )
                    FloatingActionButton(
                        onClick = { showNewFolder = true },
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.size(56.dp),
                        elevation = FloatingActionButtonDefaults.elevation(0.dp),
                    ) {
                        Icon(Icons.Filled.Folder, contentDescription = "New folder")
                    }
                }
            } else {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search in folder...") },
                    leadingIcon = { Icon(Icons.Filled.Search, null, tint = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = filterType == FilterType.ALL,
                    onClick = { filterType = FilterType.ALL },
                    label = { Text("All") },
                )
                FilterChip(
                    selected = filterType == FilterType.PDF,
                    onClick = { filterType = FilterType.PDF },
                    label = { Text("PDF") },
                )
                FilterChip(
                    selected = filterType == FilterType.IMAGE,
                    onClick = { filterType = FilterType.IMAGE },
                    label = { Text("Images") },
                )
                FilterChip(
                    selected = filterType == FilterType.OTHER,
                    onClick = { filterType = FilterType.OTHER },
                    label = { Text("Other") },
                )
                Spacer(Modifier.weight(1f))
                Box {
                    IconButton(onClick = { showSortMenu = true }) {
                        Icon(Icons.Filled.Sort, contentDescription = "Sort", tint = MaterialTheme.colorScheme.primary)
                    }
                    DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                        DropdownMenuItem(text = { Text("Newest first") }, onClick = { sortBy = SortBy.NEWEST; showSortMenu = false })
                        DropdownMenuItem(text = { Text("Oldest first") }, onClick = { sortBy = SortBy.OLDEST; showSortMenu = false })
                        DropdownMenuItem(text = { Text("By name") }, onClick = { sortBy = SortBy.NAME; showSortMenu = false })
                        DropdownMenuItem(text = { Text("By size") }, onClick = { sortBy = SortBy.SIZE; showSortMenu = false })
                    }
                }
            }
            Spacer(Modifier.height(8.dp))

            if (rootFolders.isEmpty() && filteredDocs.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = if (currentFolderId == null) Icons.Filled.Description else Icons.Filled.Folder,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (currentFolderId == null) "No documents or folders yet" else "Folder is empty",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (currentFolderId == null) "Tap + to add a document, or folder icon to create a folder."
                            else "Tap + to add a document to this folder.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (currentFolderId == null) {
                        items(rootFolders, key = { "f_${it.id}" }) { folder ->
                            FolderCard(
                                folder = folder,
                                docCount = documents.count { it.folderId == folder.id },
                                onClick = { currentFolderId = folder.id },
                                onDelete = {
                                    // move docs out to root, delete folder
                                    onDocumentsChange(documents.map { if (it.folderId == folder.id) it.copy(folderId = null) else it })
                                    onFoldersChange(folders.filter { it.id != folder.id })
                                },
                            )
                        }
                    }
                    items(filteredDocs, key = { it.id }) { doc ->
                        DocumentCard(
                            doc = doc,
                            onClick = {
                                if (doc.mimeType.startsWith("image") || doc.mimeType.startsWith("text")) onOpen(doc)
                                else openFile("${documentsDirectory()}/${doc.relativePath}", doc.mimeType)
                            },
                            onShare = { shareFile("${documentsDirectory()}/${doc.relativePath}", doc.mimeType) },
                            onDelete = { showDelete = doc },
                            onMove = { moveDoc = doc },
                            onRename = { renameDoc = doc; renameText = doc.name },
                        )
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }

    showDelete?.let { doc ->
        AlertDialog(
            onDismissRequest = { showDelete = null },
            title = { Text("Delete document?") },
            text = { Text("\"${doc.name}\" will be removed from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    deleteFile("${documentsDirectory()}/${doc.relativePath}")
                    onDocumentsChange(documents.filter { it.id != doc.id })
                    showDelete = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDelete = null }) { Text("Cancel") } },
        )
    }

    if (showLogout) {
        AlertDialog(
            onDismissRequest = { showLogout = false },
            title = { Text("Log out?") },
            text = { Text("You will need to enter your email again. Documents stay on device.") },
            confirmButton = {
                TextButton(onClick = { showLogout = false; onLogout() }) { Text("Log out") }
            },
            dismissButton = { TextButton(onClick = { showLogout = false }) { Text("Cancel") } },
        )
    }

    if (showNewFolder) {
        AlertDialog(
            onDismissRequest = { showNewFolder = false; newFolderName = "" },
            title = { Text("New folder") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = newFolderName.trim()
                    if (name.isNotBlank()) {
                        val f = Folder(
                            id = (Clock.System.now().toEpochMilliseconds()).toString(),
                            name = name,
                            createdAtMillis = Clock.System.now().toEpochMilliseconds(),
                        )
                        onFoldersChange(folders + f)
                    }
                    newFolderName = ""
                    showNewFolder = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolder = false; newFolderName = "" }) { Text("Cancel") }
            },
        )
    }

    moveDoc?.let { doc ->
        AlertDialog(
            onDismissRequest = { moveDoc = null },
            title = { Text("Move \"${doc.name}\"") },
            text = {
                Column {
                    TextButton(onClick = {
                        onDocumentsChange(documents.map { if (it.id == doc.id) it.copy(folderId = null) else it })
                        moveDoc = null
                    }) { Text(if (doc.folderId == null) "✓ Root (no folder)" else "Root (no folder)") }
                    folders.forEach { f ->
                        TextButton(onClick = {
                            onDocumentsChange(documents.map { if (it.id == doc.id) it.copy(folderId = f.id) else it })
                            moveDoc = null
                        }) { Text(if (doc.folderId == f.id) "✓ ${f.name}" else f.name) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { moveDoc = null }) { Text("Cancel") } },
        )
    }

    renameDoc?.let { doc ->
        AlertDialog(
            onDismissRequest = { renameDoc = null },
            title = { Text("Rename document") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("New name (extension cannot change)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val originalExt = doc.name.substringAfterLast('.', "").trim()
                    var newName = renameText.trim()
                    // Preserve original file extension; user can only change the base name.
                    if (originalExt.isNotBlank()) {
                        val typedExt = newName.substringAfterLast('.', "").trim()
                        if (typedExt.equals(originalExt, ignoreCase = true)) {
                            // keep as is
                        } else {
                            // strip any typed extension and append original
                            newName = newName.substringBeforeLast('.', newName) + "." + originalExt
                        }
                    }
                    if (newName.isNotBlank()) {
                        onDocumentsChange(documents.map { if (it.id == doc.id) it.copy(name = newName) else it })
                    }
                    renameDoc = null
                }) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameDoc = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun FolderCard(
    folder: Folder,
    docCount: Int,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Folder,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp),
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp),
            ) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "$docCount document${if (docCount == 1) "" else "s"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete folder", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun DocumentCard(
    doc: Document,
    onClick: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onMove: () -> Unit,
    onRename: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = iconForMime(doc.mimeType),
                        contentDescription = null,
                        modifier = Modifier.size(26.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp),
            ) {
                Text(
                    text = doc.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${doc.sizeLabel()}  •  ${doc.dateLabel()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onRename) {
                Icon(Icons.Filled.Edit, contentDescription = "Rename", tint = MaterialTheme.colorScheme.tertiary)
            }
            IconButton(onClick = onMove) {
                Icon(Icons.Filled.Folder, contentDescription = "Move to folder", tint = MaterialTheme.colorScheme.secondary)
            }
            IconButton(onClick = onShare) {
                Icon(Icons.Filled.Share, contentDescription = "Share", tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

private fun iconForMime(mime: String): ImageVector = when {
    mime.contains("pdf") -> Icons.Filled.PictureAsPdf
    mime.startsWith("image") -> Icons.Filled.Image
    else -> Icons.Filled.Description
}