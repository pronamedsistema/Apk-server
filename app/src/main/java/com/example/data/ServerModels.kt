package com.example.data

enum class BindMode(val host: String) {
    ALL_INTERFACES("0.0.0.0"),
    LOCALHOST_ONLY("127.0.0.1")
}

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT
}

data class ServerSettings(
    val port: Int = 8080,
    val bindMode: BindMode = BindMode.ALL_INTERFACES,
    val directoryListing: Boolean = true,
    val spaFallback: Boolean = false,
    val corsEnabled: Boolean = false,
    val cacheEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.DARK
)

sealed interface ServerStatus {
    data object Stopped : ServerStatus
    data object Starting : ServerStatus
    data class Running(val startedAtEpochMs: Long, val port: Int, val host: String) : ServerStatus
    data object Stopping : ServerStatus
    data class Error(val message: String) : ServerStatus
}

data class HttpRequestLog(
    val id: Long,
    val timestampMs: Long,
    val method: String,
    val path: String,
    val statusCode: Int,
    val statusText: String,
    val clientIp: String,
    val latencyMs: Long,
    val bytesSent: Long,
    val userAgent: String
)

data class ServerMetrics(
    val totalRequests: Long = 0L,
    val activeConnections: Int = 0,
    val totalBytesSent: Long = 0L,
    val okCount: Long = 0L,
    val clientErrorCount: Long = 0L,
    val serverErrorCount: Long = 0L,
    val uptimeSeconds: Long = 0L
)

data class WebFileItem(
    val name: String,
    val relativePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val childCount: Int = 0,
    val mimeType: String = "",
    val isEditableText: Boolean = false
)

data class NetworkAddressInfo(
    val interfaceName: String,
    val ip: String,
    val isLoopback: Boolean
)

sealed interface TestRequestResult {
    data object Idle : TestRequestResult
    data object Testing : TestRequestResult
    data class Success(val statusCode: Int, val latencyMs: Long, val previewBody: String) : TestRequestResult
    data class Failure(val errorMessage: String) : TestRequestResult
}
