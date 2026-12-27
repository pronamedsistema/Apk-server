package com.example.server

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.data.HttpRequestLog
import com.example.data.NetworkAddressInfo
import com.example.data.ServerMetrics
import com.example.data.ServerSettings
import com.example.data.ServerStatus
import com.example.data.SettingsRepository
import com.example.data.TestRequestResult
import com.example.data.WebRootManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class WebServerManager private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val settingsRepository = SettingsRepository(appContext)
    val webRootManager = WebRootManager(appContext)
    private val httpServer = LocalHttpServer(webRootManager)

    val settings: StateFlow<ServerSettings> = settingsRepository.settingsFlow
        .stateIn(scope, SharingStarted.Eagerly, ServerSettings())

    private val _status = MutableStateFlow<ServerStatus>(ServerStatus.Stopped)
    val status: StateFlow<ServerStatus> = _status.asStateFlow()

    val logs: StateFlow<List<HttpRequestLog>> = httpServer.logs
    val metrics: StateFlow<ServerMetrics> = httpServer.metrics

    private val _addresses = MutableStateFlow<List<NetworkAddressInfo>>(emptyList())
    val addresses: StateFlow<List<NetworkAddressInfo>> = _addresses.asStateFlow()

    private val _testResult = MutableStateFlow<TestRequestResult>(TestRequestResult.Idle)
    val testResult: StateFlow<TestRequestResult> = _testResult.asStateFlow()

    private var uptimeJob: Job? = null

    private val testHttpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()

    init {
        scope.launch {
            webRootManager.ensureStarterSite()
            refreshNetworkAddresses()
        }
        scope.launch {
            settings.collect { latest ->
                httpServer.updateDynamicSettings(latest)
            }
        }
    }

    fun refreshNetworkAddresses() {
        _addresses.value = NetworkUtils.getLocalIpv4Addresses()
    }

    fun requestStart() {
        refreshNetworkAddresses()
        val intent = Intent(appContext, WebServerService::class.java).apply {
            action = WebServerService.ACTION_START
        }
        runCatching {
            ContextCompat.startForegroundService(appContext, intent)
        }.onFailure {
            // Fallback in-process start if foreground service launch is restricted
            scope.launch { startServerInternal() }
        }
    }

    fun requestStop() {
        val intent = Intent(appContext, WebServerService::class.java).apply {
            action = WebServerService.ACTION_STOP
        }
        appContext.startService(intent)
        scope.launch { stopServerInternal() }
    }

    suspend fun startServerInternal(): Result<ServerStatus.Running> = withContext(Dispatchers.IO) {
        _status.value = ServerStatus.Starting
        webRootManager.ensureStarterSite()
        refreshNetworkAddresses()
        val currentSettings = settingsRepository.settingsFlow.first()
        httpServer.start(currentSettings).fold(
            onSuccess = { startedAt ->
                val running = ServerStatus.Running(
                    startedAtEpochMs = startedAt,
                    port = currentSettings.port,
                    host = currentSettings.bindMode.host
                )
                _status.value = running
                _testResult.value = TestRequestResult.Idle
                startUptimeTicker()
                Result.success(running)
            },
            onFailure = { error ->
                val friendly = error.localizedMessage ?: "No se pudo iniciar el puerto ${currentSettings.port}"
                _status.value = ServerStatus.Error(friendly)
                Result.failure(error)
            }
        )
    }

    suspend fun stopServerInternal() = withContext(Dispatchers.IO) {
        if (_status.value is ServerStatus.Stopped) return@withContext
        _status.value = ServerStatus.Stopping
        uptimeJob?.cancel()
        uptimeJob = null
        httpServer.stop()
        _status.value = ServerStatus.Stopped
        _testResult.value = TestRequestResult.Idle
    }

    suspend fun restartIfRunning() {
        if (_status.value is ServerStatus.Running) {
            stopServerInternal()
            delay(150)
            startServerInternal()
        }
    }

    fun clearLogs() {
        httpServer.clearLogs()
    }

    fun runSelfTest() {
        val running = _status.value as? ServerStatus.Running ?: return
        _testResult.value = TestRequestResult.Testing
        scope.launch {
            val url = "http://127.0.0.1:${running.port}/api/status"
            val startMs = System.currentTimeMillis()
            val result = runCatching {
                val request = Request.Builder().url(url).get().build()
                testHttpClient.newCall(request).execute().use { response ->
                    val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                    val body = response.body?.string().orEmpty().take(300)
                    TestRequestResult.Success(response.code, elapsed, body)
                }
            }.getOrElse { err ->
                TestRequestResult.Failure(err.localizedMessage ?: "Error de red")
            }
            _testResult.value = result
        }
    }

    private fun startUptimeTicker() {
        uptimeJob?.cancel()
        uptimeJob = scope.launch {
            while (isActive && httpServer.isRunning) {
                httpServer.refreshUptimeTick()
                delay(1000)
            }
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: WebServerManager? = null

        fun getInstance(context: Context): WebServerManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: WebServerManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
