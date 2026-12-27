package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Html
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Javascript
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.WebFileItem
import com.example.server.NetworkUtils
import com.example.ui.components.EmptyStatePanel
import com.example.ui.theme.LocalServerColors
import com.example.ui.theme.MonoUrlStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesScreen(
    currentDir: String,
    files: List<WebFileItem>,
    serverPort: Int,
    isServerRunning: Boolean,
    onOpenDirectory: (String) -> Unit,
    onNavigateUp: () -> Boolean,
    onRefresh: () -> Unit,
    onCreateFile: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameItem: (WebFileItem, String) -> Unit,
    onDeleteItem: (WebFileItem) -> Unit,
    onImportUri: (Uri, String?) -> Unit,
    onOpenFile: (WebFileItem) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalServerColors.current
    val msgBinary = stringResource(R.string.files_msg_binary)

    var showAddSheet by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<WebFileItem?>(null) }
    var deleteTarget by remember { mutableStateOf<WebFileItem?>(null) }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportUri(uri, null)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onImportUri(uri, ".jpg")
    }

    BackHandler(enabled = currentDir.isNotEmpty()) {
        onNavigateUp()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("files_add_fab")
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.files_fab_add)
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.files_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${files.size} ${if (files.size == 1) "elemento" else "elementos"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("files_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Actualizar archivos",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Breadcrumbs
                BreadcrumbRow(
                    currentDir = currentDir,
                    onSelectDir = onOpenDirectory
                )

                if (files.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Filled.FolderOpen,
                        title = stringResource(R.string.files_empty_title),
                        description = stringResource(R.string.files_empty_desc)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(files, key = { it.relativePath }) { item ->
                            FileItemCard(
                                item = item,
                                isServerRunning = isServerRunning,
                                onClick = {
                                    when {
                                        item.isDirectory -> onOpenDirectory(item.relativePath)
                                        item.isEditableText -> onOpenFile(item)
                                        else -> onShowMessage(msgBinary)
                                    }
                                },
                                onRename = { renameTarget = item },
                                onOpenInBrowser = {
                                    val url = "http://127.0.0.1:$serverPort/${item.relativePath}"
                                    openExternalBrowser(context, url)
                                },
                                onDelete = { deleteTarget = item },
                                borderColor = ext.cardBorder
                            )
                        }
                    }
                }
            }
        }
    }

    // Add Actions Bottom Sheet
    if (showAddSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = stringResource(R.string.files_fab_add),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.files_action_new_file)) },
                    supportingContent = { Text("HTML, CSS, JS, JSON o texto", style = MaterialTheme.typography.bodySmall) },
                    leadingContent = {
                        Icon(Icons.Filled.NoteAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    },
                    modifier = Modifier
                        .clickable {
                            showAddSheet = false
                            showNewFileDialog = true
                        }
                        .testTag("sheet_new_file")
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.files_action_new_folder)) },
                    leadingContent = {
                        Icon(Icons.Filled.CreateNewFolder, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                    },
                    modifier = Modifier
                        .clickable {
                            showAddSheet = false
                            showNewFolderDialog = true
                        }
                        .testTag("sheet_new_folder")
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.files_action_import_file)) },
                    supportingContent = { Text("Cualquier archivo vía selector del sistema", style = MaterialTheme.typography.bodySmall) },
                    leadingContent = {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    },
                    modifier = Modifier
                        .clickable {
                            showAddSheet = false
                            documentPicker.launch(arrayOf("*/*"))
                        }
                        .testTag("sheet_import_file")
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.files_action_import_image)) },
                    leadingContent = {
                        Icon(Icons.Filled.Image, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    },
                    modifier = Modifier
                        .clickable {
                            showAddSheet = false
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("sheet_import_image")
                )
            }
        }
    }

    if (showNewFileDialog) {
        NameInputDialog(
            title = stringResource(R.string.files_dialog_new_file_title),
            label = stringResource(R.string.files_field_name),
            initialValue = "",
            confirmLabel = stringResource(R.string.action_create),
            onDismiss = { showNewFileDialog = false },
            onConfirm = { name ->
                showNewFileDialog = false
                onCreateFile(name)
            }
        )
    }

    if (showNewFolderDialog) {
        NameInputDialog(
            title = stringResource(R.string.files_dialog_new_folder_title),
            label = stringResource(R.string.files_field_folder),
            initialValue = "",
            confirmLabel = stringResource(R.string.action_create),
            onDismiss = { showNewFolderDialog = false },
            onConfirm = { name ->
                showNewFolderDialog = false
                onCreateFolder(name)
            }
        )
    }

    renameTarget?.let { target ->
        NameInputDialog(
            title = stringResource(R.string.files_dialog_rename_title),
            label = stringResource(R.string.files_field_name),
            initialValue = target.name,
            confirmLabel = stringResource(R.string.action_confirm),
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                renameTarget = null
                onRenameItem(target, newName)
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.files_dialog_delete_title)) },
            text = { Text(stringResource(R.string.files_dialog_delete_msg, target.name)) },
            confirmButton = {
                Button(
                    onClick = {
                        deleteTarget = null
                        onDeleteItem(target)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.statusError,
                        contentColor = Color.White
                    )
                ) {
                    Text(stringResource(R.string.files_action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun BreadcrumbRow(
    currentDir: String,
    onSelectDir: (String) -> Unit
) {
    val segments = remember(currentDir) {
        if (currentDir.isBlank()) emptyList() else currentDir.split('/').filter { it.isNotEmpty() }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .clickable { onSelectDir("") }
                .testTag("breadcrumb_root")
        ) {
            Text(
                text = stringResource(R.string.files_root_label),
                style = MonoUrlStyle,
                color = if (segments.isEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
        segments.forEachIndexed { idx, segment ->
            Icon(
                imageVector = Icons.AutoMirrored.Filled.NavigateNext,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            val pathSoFar = segments.take(idx + 1).joinToString("/")
            val isLast = idx == segments.lastIndex
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isLast) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.clickable { onSelectDir(pathSoFar) }
            ) {
                Text(
                    text = segment,
                    style = MonoUrlStyle,
                    color = if (isLast) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun FileItemCard(
    item: WebFileItem,
    isServerRunning: Boolean,
    borderColor: Color,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val (icon, tint) = iconAndColorFor(item)
    val subtitle = remember(item) {
        if (item.isDirectory) {
            "${item.childCount} ${if (item.childCount == 1) "elemento" else "elementos"}"
        } else {
            val date = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(item.lastModifiedMs))
            "${NetworkUtils.formatBytes(item.sizeBytes)} · $date"
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("file_card_${item.name}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(42.dp),
                shape = RoundedCornerShape(12.dp),
                color = tint.copy(alpha = 0.14f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("file_menu_${item.name}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Más opciones",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    if (isServerRunning) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.files_action_open_url)) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onOpenInBrowser()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.files_action_rename)) },
                        leadingIcon = { Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.files_action_delete)) },
                        leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun iconAndColorFor(item: WebFileItem): Pair<ImageVector, Color> {
    val ext = LocalServerColors.current
    if (item.isDirectory) return Icons.Filled.Folder to ext.statusWarning
    return when (item.name.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
        "html", "htm" -> Icons.Filled.Html to ext.statusError
        "css" -> Icons.Filled.Style to ext.statusInfo
        "js", "mjs" -> Icons.Filled.Javascript to ext.statusWarning
        "json" -> Icons.Filled.DataObject to ext.statusOnline
        "png", "jpg", "jpeg", "webp", "gif", "svg", "ico" -> Icons.Filled.Image to MaterialTheme.colorScheme.secondary
        "xml", "md", "txt", "csv" -> Icons.Filled.Code to MaterialTheme.colorScheme.onSurfaceVariant
        else -> Icons.AutoMirrored.Filled.InsertDriveFile to MaterialTheme.colorScheme.onSurfaceVariant
    }
}

@Composable
private fun NameInputDialog(
    title: String,
    label: String,
    initialValue: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember(initialValue) { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("name_input_field")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text.trim()) },
                enabled = text.isNotBlank(),
                modifier = Modifier.testTag("dialog_confirm_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
