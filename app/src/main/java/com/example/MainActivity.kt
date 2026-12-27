package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ServerStatus
import com.example.ui.WebServerViewModel
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FileEditorScreen
import com.example.ui.screens.FilesScreen
import com.example.ui.screens.LogsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WebPreviewScreen
import com.example.ui.theme.ServidorWebTheme
import kotlinx.coroutines.launch

private enum class AppTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("dashboard", R.string.nav_dashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    FILES("files", R.string.nav_files, Icons.Filled.Folder, Icons.Outlined.Folder),
    LOGS("logs", R.string.nav_logs, Icons.Filled.Terminal, Icons.Outlined.Terminal),
    SETTINGS("settings", R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: WebServerViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()

            ServidorWebTheme(themeMode = settings.themeMode) {
                ServidorWebApp(viewModel = vm)
            }
        }
    }
}

@Composable
private fun ServidorWebApp(viewModel: WebServerViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val status by viewModel.status.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val metrics by viewModel.metrics.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val addresses by viewModel.addresses.collectAsStateWithLifecycle()
    val testResult by viewModel.testResult.collectAsStateWithLifecycle()
    val files by viewModel.files.collectAsStateWithLifecycle()
    val currentDir by viewModel.currentDir.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var previewUrl by remember { mutableStateOf<String?>(null) }
    var isEditingFile by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        // Start server regardless of notification permission grant
        viewModel.toggleServer()
    }

    val handleToggleServer: () -> Unit = {
        val isStopped = status is ServerStatus.Stopped || status is ServerStatus.Error
        if (isStopped && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.toggleServer()
            }
        } else {
            viewModel.toggleServer()
        }
    }

    val showMessage: (String) -> Unit = { message ->
        scope.launch {
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BackHandler(enabled = previewUrl == null && !isEditingFile && currentTab != AppTab.DASHBOARD && (currentTab != AppTab.FILES || currentDir.isEmpty())) {
        currentTab = AppTab.DASHBOARD
    }

    when {
        previewUrl != null -> {
            WebPreviewScreen(
                url = previewUrl.orEmpty(),
                isServerRunning = status is ServerStatus.Running,
                onBack = { previewUrl = null }
            )
        }
        isEditingFile -> {
            FileEditorScreen(
                editorState = editorState,
                onContentChange = viewModel::updateEditorContent,
                onSave = viewModel::saveEditorFile,
                onBack = { isEditingFile = false }
            )
        }
        else -> {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (!useNavRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer
                            ) {
                                AppTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            NavTabIcon(
                                                tab = tab,
                                                selected = selected,
                                                errorCount = metrics.clientErrorCount + metrics.serverErrorCount
                                            )
                                        },
                                        label = { Text(stringResource(tab.labelRes)) },
                                        modifier = Modifier.testTag("nav_${tab.route}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer
                            ) {
                                AppTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            NavTabIcon(
                                                tab = tab,
                                                selected = selected,
                                                errorCount = metrics.clientErrorCount + metrics.serverErrorCount
                                            )
                                        },
                                        label = { Text(stringResource(tab.labelRes)) },
                                        modifier = Modifier.testTag("rail_${tab.route}")
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            when (currentTab) {
                                AppTab.DASHBOARD -> DashboardScreen(
                                    status = status,
                                    settings = settings,
                                    metrics = metrics,
                                    addresses = addresses,
                                    testResult = testResult,
                                    onToggleServer = handleToggleServer,
                                    onRefreshNetwork = viewModel::refreshNetwork,
                                    onOpenPreview = { url -> previewUrl = url },
                                    onRunSelfTest = viewModel::runSelfTest,
                                    onShowMessage = showMessage
                                )
                                AppTab.FILES -> FilesScreen(
                                    currentDir = currentDir,
                                    files = files,
                                    serverPort = (status as? ServerStatus.Running)?.port ?: settings.port,
                                    isServerRunning = status is ServerStatus.Running,
                                    onOpenDirectory = viewModel::openDirectory,
                                    onNavigateUp = viewModel::navigateUpDirectory,
                                    onRefresh = viewModel::refreshFiles,
                                    onCreateFile = { name ->
                                        viewModel.createFile(name) { created ->
                                            viewModel.loadFileIntoEditor(created) {
                                                isEditingFile = true
                                            }
                                        }
                                    },
                                    onCreateFolder = viewModel::createFolder,
                                    onRenameItem = viewModel::renameItem,
                                    onDeleteItem = viewModel::deleteItem,
                                    onImportUri = viewModel::importDocument,
                                    onOpenFile = { item ->
                                        viewModel.loadFileIntoEditor(item) {
                                            isEditingFile = true
                                        }
                                    },
                                    onShowMessage = showMessage
                                )
                                AppTab.LOGS -> LogsScreen(
                                    logs = logs,
                                    onClearLogs = viewModel::clearLogs
                                )
                                AppTab.SETTINGS -> SettingsScreen(
                                    settings = settings,
                                    onUpdatePort = viewModel::updatePort,
                                    onUpdateBindMode = viewModel::updateBindMode,
                                    onUpdateDirectoryListing = viewModel::updateDirectoryListing,
                                    onUpdateSpaFallback = viewModel::updateSpaFallback,
                                    onUpdateCorsEnabled = viewModel::updateCorsEnabled,
                                    onUpdateCacheEnabled = viewModel::updateCacheEnabled,
                                    onUpdateThemeMode = viewModel::updateThemeMode,
                                    onRestoreStarterSite = viewModel::restoreStarterSite
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NavTabIcon(
    tab: AppTab,
    selected: Boolean,
    errorCount: Long
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (tab == AppTab.LOGS && errorCount > 0L) {
        BadgedBox(
            badge = {
                Badge {
                    Text(if (errorCount > 99) "99+" else errorCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = stringResource(tab.labelRes))
        }
    } else {
        Icon(imageVector = icon, contentDescription = stringResource(tab.labelRes))
    }
}
