package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BindMode
import com.example.data.HttpRequestLog
import com.example.data.NetworkAddressInfo
import com.example.data.ServerMetrics
import com.example.data.ServerSettings
import com.example.data.ServerStatus
import com.example.data.TestRequestResult
import com.example.data.ThemeMode
import com.example.data.WebFileItem
import com.example.server.WebServerManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class FileEditorState(
    val relativePath: String = "",
    val filename: String = "",
    val originalContent: String = "",
    val currentContent: String = "",
    val isLoading: Boolean = false,
    val isSaving: Boolean = false
) {
    val hasUnsavedChanges: Boolean
        get() = currentContent != originalContent
}

class WebServerViewModel(application: Application) : AndroidViewModel(application) {

    private val manager = WebServerManager.getInstance(application)
    private val webRoot = manager.webRootManager
    private val settingsRepo = manager.settingsRepository

    val status: StateFlow<ServerStatus> = manager.status
    val settings: StateFlow<ServerSettings> = manager.settings
    val metrics: StateFlow<ServerMetrics> = manager.metrics
    val logs: StateFlow<List<HttpRequestLog>> = manager.logs
    val addresses: StateFlow<List<NetworkAddressInfo>> = manager.addresses
    val testResult: StateFlow<TestRequestResult> = manager.testResult

    private val _currentDir = MutableStateFlow("")
    val currentDir: StateFlow<String> = _currentDir.asStateFlow()

    private val _files = MutableStateFlow<List<WebFileItem>>(emptyList())
    val files: StateFlow<List<WebFileItem>> = _files.asStateFlow()

    private val _editorState = MutableStateFlow(FileEditorState())
    val editorState: StateFlow<FileEditorState> = _editorState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            webRoot.ensureStarterSite()
            refreshFiles()
        }
    }

    fun toggleServer() {
        when (status.value) {
            is ServerStatus.Running, ServerStatus.Starting -> manager.requestStop()
            is ServerStatus.Stopped, is ServerStatus.Error -> manager.requestStart()
            ServerStatus.Stopping -> Unit
        }
    }

    fun refreshNetwork() {
        manager.refreshNetworkAddresses()
    }

    fun runSelfTest() {
        manager.runSelfTest()
    }

    fun clearLogs() {
        manager.clearLogs()
    }

    fun refreshFiles() {
        viewModelScope.launch {
            _files.value = webRoot.listDirectory(_currentDir.value)
        }
    }

    fun openDirectory(relativePath: String) {
        _currentDir.value = relativePath.trim('/')
        refreshFiles()
    }

    fun navigateUpDirectory(): Boolean {
        val current = _currentDir.value
        if (current.isEmpty()) return false
        _currentDir.value = current.substringBeforeLast('/', "")
        refreshFiles()
        return true
    }

    fun createFile(name: String, onCreated: (WebFileItem) -> Unit = {}) {
        viewModelScope.launch {
            webRoot.createFile(_currentDir.value, name).fold(
                onSuccess = { item ->
                    refreshFiles()
                    onCreated(item)
                },
                onFailure = { err ->
                    _messages.tryEmit(err.localizedMessage ?: "No se pudo crear el archivo")
                }
            )
        }
    }

    fun createFolder(name: String) {
        viewModelScope.launch {
            webRoot.createFolder(_currentDir.value, name).fold(
                onSuccess = { refreshFiles() },
                onFailure = { err ->
                    _messages.tryEmit(err.localizedMessage ?: "No se pudo crear la carpeta")
                }
            )
        }
    }

    fun renameItem(item: WebFileItem, newName: String) {
        viewModelScope.launch {
            webRoot.renameItem(item.relativePath, newName).fold(
                onSuccess = { refreshFiles() },
                onFailure = { err ->
                    _messages.tryEmit(err.localizedMessage ?: "No se pudo renombrar")
                }
            )
        }
    }

    fun deleteItem(item: WebFileItem) {
        viewModelScope.launch {
            webRoot.deleteItem(item.relativePath).fold(
                onSuccess = {
                    refreshFiles()
                    _messages.tryEmit("Elemento eliminado")
                },
                onFailure = { err ->
                    _messages.tryEmit(err.localizedMessage ?: "No se pudo eliminar")
                }
            )
        }
    }

    fun importDocument(uri: Uri, fallbackExt: String? = null) {
        viewModelScope.launch {
            webRoot.importFromUri(_currentDir.value, uri, fallbackExt).fold(
                onSuccess = { name ->
                    refreshFiles()
                    _messages.tryEmit("Archivo importado: $name")
                },
                onFailure = { err ->
                    _messages.tryEmit(err.localizedMessage ?: "Error al importar archivo")
                }
            )
        }
    }

    fun loadFileIntoEditor(item: WebFileItem, onReady: () -> Unit) {
        _editorState.value = FileEditorState(
            relativePath = item.relativePath,
            filename = item.name,
            isLoading = true
        )
        viewModelScope.launch {
            webRoot.readTextFile(item.relativePath).fold(
                onSuccess = { content ->
                    _editorState.value = FileEditorState(
                        relativePath = item.relativePath,
                        filename = item.name,
                        originalContent = content,
                        currentContent = content,
                        isLoading = false
                    )
                    onReady()
                },
                onFailure = { err ->
                    _editorState.value = FileEditorState()
                    _messages.tryEmit(err.localizedMessage ?: "No se pudo leer el archivo")
                }
            )
        }
    }

    fun updateEditorContent(newContent: String) {
        _editorState.value = _editorState.value.copy(currentContent = newContent)
    }

    fun saveEditorFile() {
        val state = _editorState.value
        if (state.relativePath.isBlank() || state.isSaving) return
        _editorState.value = state.copy(isSaving = true)
        viewModelScope.launch {
            webRoot.writeTextFile(state.relativePath, state.currentContent).fold(
                onSuccess = {
                    _editorState.value = _editorState.value.copy(
                        originalContent = state.currentContent,
                        isSaving = false
                    )
                    refreshFiles()
                    _messages.tryEmit("Archivo guardado")
                },
                onFailure = { err ->
                    _editorState.value = _editorState.value.copy(isSaving = false)
                    _messages.tryEmit(err.localizedMessage ?: "Error al guardar")
                }
            )
        }
    }

    fun updatePort(port: Int) {
        viewModelScope.launch {
            settingsRepo.updatePort(port)
            manager.restartIfRunning()
        }
    }

    fun updateBindMode(mode: BindMode) {
        viewModelScope.launch {
            settingsRepo.updateBindMode(mode)
            manager.restartIfRunning()
        }
    }

    fun updateDirectoryListing(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateDirectoryListing(enabled) }
    }

    fun updateSpaFallback(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateSpaFallback(enabled) }
    }

    fun updateCorsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateCorsEnabled(enabled) }
    }

    fun updateCacheEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateCacheEnabled(enabled) }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepo.updateThemeMode(mode) }
    }

    fun restoreStarterSite() {
        viewModelScope.launch {
            webRoot.restoreStarterSite()
            _currentDir.value = ""
            refreshFiles()
            _messages.tryEmit("Sitio de ejemplo restaurado")
        }
    }
}
