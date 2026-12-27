package com.example.server

import com.example.data.HttpRequestLog
import com.example.data.ServerMetrics
import com.example.data.ServerSettings
import com.example.data.WebRootManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

class LocalHttpServer(
    private val webRootManager: WebRootManager
) {
    private val serverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private val concurrencyLimit = Semaphore(MAX_CONCURRENT_CLIENTS)

    @Volatile
    private var activeSettings: ServerSettings = ServerSettings()

    @Volatile
    private var startedAtMs: Long = 0L

    private val requestIdCounter = AtomicLong(0L)
    private val activeConnections = AtomicInteger(0)

    private val _logs = MutableStateFlow<List<HttpRequestLog>>(emptyList())
    val logs: StateFlow<List<HttpRequestLog>> = _logs.asStateFlow()

    private val _metrics = MutableStateFlow(ServerMetrics())
    val metrics: StateFlow<ServerMetrics> = _metrics.asStateFlow()

    val isRunning: Boolean
        get() = serverSocket?.let { !it.isClosed } == true

    fun updateDynamicSettings(settings: ServerSettings) {
        activeSettings = settings
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun start(settings: ServerSettings): Result<Long> {
        stop()
        activeSettings = settings
        return runCatching {
            val socket = ServerSocket()
            socket.reuseAddress = true
            val bindAddress = InetAddress.getByName(settings.bindMode.host)
            socket.bind(InetSocketAddress(bindAddress, settings.port), 50)
            serverSocket = socket
            startedAtMs = System.currentTimeMillis()
            _metrics.value = ServerMetrics()

            acceptJob = serverScope.launch {
                while (isActive && !socket.isClosed) {
                    val client = try {
                        socket.accept()
                    } catch (_: Exception) {
                        break
                    }
                    launch {
                        handleClientWithLimit(client)
                    }
                }
            }
            startedAtMs
        }
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        startedAtMs = 0L
        activeConnections.set(0)
        _metrics.update { it.copy(activeConnections = 0) }
    }

    fun refreshUptimeTick() {
        val started = startedAtMs
        if (started > 0L && isRunning) {
            val elapsed = ((System.currentTimeMillis() - started) / 1000L).coerceAtLeast(0L)
            _metrics.update { it.copy(uptimeSeconds = elapsed) }
        }
    }

    private suspend fun handleClientWithLimit(socket: Socket) {
        val acquired = concurrencyLimit.tryAcquire()
        if (!acquired) {
            runCatching {
                socket.soTimeout = 2000
                val out = BufferedOutputStream(socket.getOutputStream())
                writeSimpleResponse(out, 503, "Service Unavailable", "Servidor ocupado. Intenta de nuevo.", "text/plain; charset=utf-8", false, activeSettings)
                out.flush()
            }
            runCatching { socket.close() }
            return
        }

        activeConnections.incrementAndGet()
        _metrics.update { it.copy(activeConnections = activeConnections.get()) }
        try {
            socket.soTimeout = SOCKET_TIMEOUT_MS
            handleClient(socket)
        } catch (_: CancellationException) {
            // Normal shutdown
        } catch (_: Exception) {
            // Ignore malformed client disconnects
        } finally {
            activeConnections.decrementAndGet()
            _metrics.update { it.copy(activeConnections = activeConnections.get().coerceAtLeast(0)) }
            concurrencyLimit.release()
            runCatching { socket.close() }
        }
    }

    private fun handleClient(socket: Socket) {
        val startNs = System.nanoTime()
        val clientIp = socket.inetAddress?.hostAddress ?: "desconocida"
        val input = BufferedInputStream(socket.getInputStream())
        val output = BufferedOutputStream(socket.getOutputStream())
        val settings = activeSettings

        val requestLine = readAsciiLine(input, MAX_REQUEST_LINE_BYTES) ?: return
        if (requestLine.isBlank()) return

        val parts = requestLine.split(' ')
        if (parts.size < 3) {
            val sent = writeSimpleResponse(output, 400, "Bad Request", "Solicitud HTTP inválida.", "text/plain; charset=utf-8", false, settings)
            output.flush()
            recordRequest("INVALID", requestLine.take(64), 400, "Bad Request", clientIp, startNs, sent, "")
            return
        }

        val method = parts[0].uppercase(Locale.ROOT)
        val rawTarget = parts[1]
        val headers = readHeaders(input) ?: run {
            val sent = writeSimpleResponse(output, 431, "Request Header Fields Too Large", "Encabezados demasiado grandes.", "text/plain; charset=utf-8", false, settings)
            output.flush()
            recordRequest(method, rawTarget.take(80), 431, "Request Header Fields Too Large", clientIp, startNs, sent, "")
            return
        }

        val userAgent = headers["user-agent"] ?: ""
        val isHead = method == "HEAD"
        val rawPathOnly = rawTarget.substringBefore('?').substringBefore('#')
        val decodedPath = decodePathSafely(rawPathOnly)

        if (decodedPath == null) {
            val sent = writeSimpleResponse(output, 400, "Bad Request", "Ruta malformada.", "text/plain; charset=utf-8", isHead, settings)
            output.flush()
            recordRequest(method, rawPathOnly.take(80), 400, "Bad Request", clientIp, startNs, sent, userAgent)
            return
        }

        if (method == "OPTIONS") {
            val sent = writeHeadersOnly(
                output = output,
                statusCode = 204,
                statusText = "No Content",
                contentType = null,
                contentLength = 0,
                settings = settings,
                allowMethods = "GET, HEAD, POST, OPTIONS"
            )
            output.flush()
            recordRequest(method, decodedPath, 204, "No Content", clientIp, startNs, sent, userAgent)
            return
        }

        // Built-in lightweight JSON endpoints
        if (decodedPath == "/api/status" && (method == "GET" || method == "HEAD")) {
            val uptime = if (startedAtMs > 0) (System.currentTimeMillis() - startedAtMs) / 1000L else 0L
            val m = _metrics.value
            val body = """{"estado":"en_linea","puerto":${settings.port},"interfaz":"${settings.bindMode.host}","tiempoActivoSeg":$uptime,"peticiones":${m.totalRequests + 1},"bytesEnviados":${m.totalBytesSent}}"""
            val sent = writeSimpleResponse(output, 200, "OK", body, "application/json; charset=utf-8", isHead, settings)
            output.flush()
            recordRequest(method, decodedPath, 200, "OK", clientIp, startNs, sent, userAgent)
            return
        }

        if (decodedPath == "/api/echo" && method == "POST") {
            val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
            if (contentLength < 0 || contentLength > MAX_BODY_BYTES) {
                val sent = writeSimpleResponse(output, 413, "Payload Too Large", "El cuerpo supera el límite de 1 MB.", "text/plain; charset=utf-8", false, settings)
                output.flush()
                recordRequest(method, decodedPath, 413, "Payload Too Large", clientIp, startNs, sent, userAgent)
                return
            }
            val bodyBytes = readFixedBytes(input, contentLength)
            val escaped = escapeJsonString(String(bodyBytes, Charsets.UTF_8))
            val json = """{"recibido":true,"bytes":${bodyBytes.size},"eco":"$escaped"}"""
            val sent = writeSimpleResponse(output, 200, "OK", json, "application/json; charset=utf-8", false, settings)
            output.flush()
            recordRequest(method, decodedPath, 200, "OK", clientIp, startNs, sent, userAgent)
            return
        }

        if (method != "GET" && method != "HEAD") {
            val sent = writeSimpleResponse(output, 405, "Method Not Allowed", "Método no permitido.", "text/plain; charset=utf-8", isHead, settings)
            output.flush()
            recordRequest(method, decodedPath, 405, "Method Not Allowed", clientIp, startNs, sent, userAgent)
            return
        }

        // Strict canonical path confinement
        if (decodedPath.contains('\u0000') || decodedPath.contains('\\') || containsTraversalSegment(decodedPath)) {
            val sent = writeSimpleResponse(output, 403, "Forbidden", "Acceso denegado.", "text/plain; charset=utf-8", isHead, settings)
            output.flush()
            recordRequest(method, decodedPath, 403, "Forbidden", clientIp, startNs, sent, userAgent)
            return
        }

        val target = webRootManager.resolveSafe(decodedPath)
        if (target == null) {
            val sent = writeSimpleResponse(output, 403, "Forbidden", "Acceso denegado.", "text/plain; charset=utf-8", isHead, settings)
            output.flush()
            recordRequest(method, decodedPath, 403, "Forbidden", clientIp, startNs, sent, userAgent)
            return
        }

        val (statusCode, statusText, bytesSent) = when {
            target.exists() && target.isFile -> {
                serveFile(output, target, isHead, settings)
            }
            target.exists() && target.isDirectory -> {
                val indexFile = File(target, "index.html")
                val indexHtm = File(target, "index.htm")
                when {
                    indexFile.exists() && indexFile.isFile -> serveFile(output, indexFile, isHead, settings)
                    indexHtm.exists() && indexHtm.isFile -> serveFile(output, indexHtm, isHead, settings)
                    settings.directoryListing -> {
                        val html = buildDirectoryListingHtml(decodedPath, target)
                        val sent = writeSimpleResponse(output, 200, "OK", html, "text/html; charset=utf-8", isHead, settings)
                        Triple(200, "OK", sent)
                    }
                    else -> {
                        val sent = writeSimpleResponse(output, 403, "Forbidden", "Listado de directorios desactivado.", "text/plain; charset=utf-8", isHead, settings)
                        Triple(403, "Forbidden", sent)
                    }
                }
            }
            settings.spaFallback && !decodedPath.contains('.') -> {
                val spaIndex = webRootManager.resolveSafe("index.html")
                if (spaIndex != null && spaIndex.exists() && spaIndex.isFile) {
                    serveFile(output, spaIndex, isHead, settings)
                } else {
                    val html = buildErrorPageHtml(404, "Página no encontrada", decodedPath)
                    val sent = writeSimpleResponse(output, 404, "Not Found", html, "text/html; charset=utf-8", isHead, settings)
                    Triple(404, "Not Found", sent)
                }
            }
            else -> {
                val html = buildErrorPageHtml(404, "Página no encontrada", decodedPath)
                val sent = writeSimpleResponse(output, 404, "Not Found", html, "text/html; charset=utf-8", isHead, settings)
                Triple(404, "Not Found", sent)
            }
        }

        output.flush()
        recordRequest(method, decodedPath, statusCode, statusText, clientIp, startNs, bytesSent, userAgent)
    }

    private fun serveFile(
        output: OutputStream,
        file: File,
        isHead: Boolean,
        settings: ServerSettings
    ): Triple<Int, String, Long> {
        val mime = MimeTypes.fromFilename(file.name)
        val length = file.length()
        val cacheHeader = if (settings.cacheEnabled && MimeTypes.isCacheableStatic(mime)) {
            "public, max-age=300"
        } else {
            "no-cache"
        }
        writeHeadersOnly(
            output = output,
            statusCode = 200,
            statusText = "OK",
            contentType = mime,
            contentLength = length,
            settings = settings,
            cacheControl = cacheHeader
        )
        var bodySent = 0L
        if (!isHead) {
            file.inputStream().use { inStream ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = inStream.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                    bodySent += read
                }
            }
        }
        return Triple(200, "OK", bodySent)
    }

    private fun writeSimpleResponse(
        output: OutputStream,
        statusCode: Int,
        statusText: String,
        body: String,
        contentType: String,
        isHead: Boolean,
        settings: ServerSettings
    ): Long {
        val bytes = body.toByteArray(Charsets.UTF_8)
        writeHeadersOnly(
            output = output,
            statusCode = statusCode,
            statusText = statusText,
            contentType = contentType,
            contentLength = bytes.size.toLong(),
            settings = settings
        )
        if (!isHead) {
            output.write(bytes)
            return bytes.size.toLong()
        }
        return 0L
    }

    private fun writeHeadersOnly(
        output: OutputStream,
        statusCode: Int,
        statusText: String,
        contentType: String?,
        contentLength: Long,
        settings: ServerSettings,
        cacheControl: String = "no-cache",
        allowMethods: String? = null
    ): Long {
        val sb = StringBuilder()
        sb.append("HTTP/1.1 ").append(statusCode).append(' ').append(statusText).append("\r\n")
        sb.append("Date: ").append(httpDateNow()).append("\r\n")
        sb.append("Server: ServidorWeb-Android/1.0\r\n")
        sb.append("X-Content-Type-Options: nosniff\r\n")
        sb.append("X-Frame-Options: SAMEORIGIN\r\n")
        sb.append("Referrer-Policy: no-referrer\r\n")
        sb.append("Cache-Control: ").append(cacheControl).append("\r\n")
        if (settings.corsEnabled) {
            sb.append("Access-Control-Allow-Origin: *\r\n")
            sb.append("Access-Control-Allow-Methods: GET, HEAD, POST, OPTIONS\r\n")
            sb.append("Access-Control-Allow-Headers: Content-Type\r\n")
        }
        if (allowMethods != null) {
            sb.append("Allow: ").append(allowMethods).append("\r\n")
        }
        if (contentType != null) {
            sb.append("Content-Type: ").append(contentType).append("\r\n")
        }
        sb.append("Content-Length: ").append(contentLength).append("\r\n")
        sb.append("Connection: close\r\n\r\n")
        output.write(sb.toString().toByteArray(Charsets.ISO_8859_1))
        return 0L
    }

    private fun recordRequest(
        method: String,
        path: String,
        statusCode: Int,
        statusText: String,
        clientIp: String,
        startNs: Long,
        bytesSent: Long,
        userAgent: String
    ) {
        val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
        val entry = HttpRequestLog(
            id = requestIdCounter.incrementAndGet(),
            timestampMs = System.currentTimeMillis(),
            method = method,
            path = path,
            statusCode = statusCode,
            statusText = statusText,
            clientIp = clientIp,
            latencyMs = latencyMs,
            bytesSent = bytesSent,
            userAgent = userAgent.take(180)
        )
        _logs.update { current ->
            val next = ArrayList<HttpRequestLog>(minOf(current.size + 1, MAX_LOGS))
            next.add(entry)
            val remaining = MAX_LOGS - 1
            if (current.size > remaining) {
                next.addAll(current.subList(0, remaining))
            } else {
                next.addAll(current)
            }
            next
        }
        _metrics.update { m ->
            m.copy(
                totalRequests = m.totalRequests + 1,
                totalBytesSent = m.totalBytesSent + bytesSent,
                okCount = if (statusCode in 200..399) m.okCount + 1 else m.okCount,
                clientErrorCount = if (statusCode in 400..499) m.clientErrorCount + 1 else m.clientErrorCount,
                serverErrorCount = if (statusCode >= 500) m.serverErrorCount + 1 else m.serverErrorCount
            )
        }
    }

    private fun buildDirectoryListingHtml(requestPath: String, dir: File): String {
        val normalizedPath = if (requestPath.endsWith('/')) requestPath else "$requestPath/"
        val escapedTitle = escapeHtml(normalizedPath)
        val entries = dir.listFiles()
            ?.sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() })
            .orEmpty()

        val rows = StringBuilder()
        if (normalizedPath != "/") {
            val parentHref = escapeHtml(normalizedPath.trimEnd('/').substringBeforeLast('/', "") + "/")
            rows.append("""<tr><td><a href="$parentHref">../</a></td><td>Carpeta</td></tr>""")
        }
        for (file in entries) {
            val displayName = if (file.isDirectory) "${file.name}/" else file.name
            val safeDisplay = escapeHtml(displayName)
            val safeHref = escapeHtml(normalizedPath + encodePathSegment(file.name) + if (file.isDirectory) "/" else "")
            val sizeLabel = if (file.isDirectory) "Carpeta" else NetworkUtils.formatBytes(file.length())
            rows.append("""<tr><td><a href="$safeHref">$safeDisplay</a></td><td>$sizeLabel</td></tr>""")
        }
        return """<!DOCTYPE html>
<html lang="es"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Índice de $escapedTitle</title>
<style>
body{font-family:system-ui,sans-serif;background:#0b1220;color:#e2e8f0;padding:24px;max-width:720px;margin:auto}
h1{color:#00d68f;font-size:20px;margin-bottom:16px}
table{width:100%;border-collapse:collapse;background:#131e33;border-radius:12px;overflow:hidden}
td{padding:12px 16px;border-bottom:1px solid #22324f;font-size:14px}
td:last-child{text-align:right;color:#94a3b8;white-space:nowrap}
a{color:#38bdf8;text-decoration:none}
</style></head><body><h1>Índice de $escapedTitle</h1><table>$rows</table></body></html>"""
    }

    private fun buildErrorPageHtml(code: Int, title: String, path: String): String {
        val safeTitle = escapeHtml(title)
        val safePath = escapeHtml(path)
        return """<!DOCTYPE html>
<html lang="es"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>$code — $safeTitle</title>
<style>
body{font-family:system-ui,sans-serif;background:#0b1220;color:#e2e8f0;display:grid;place-items:center;min-height:100vh;padding:24px;margin:0}
.card{max-width:440px;width:100%;background:#131e33;border:1px solid #22324f;border-radius:18px;padding:28px;text-align:center}
.code{font-size:52px;font-weight:800;color:#f87171;margin-bottom:8px}
p{color:#94a3b8;line-height:1.5;word-break:break-word}
a{display:inline-block;margin-top:16px;color:#00d68f;text-decoration:none;font-weight:600}
</style></head><body><div class="card"><div class="code">$code</div><h1>$safeTitle</h1><p>No se encontró <code>$safePath</code> en este servidor.</p><a href="/">Volver al inicio</a></div></body></html>"""
    }

    private fun readAsciiLine(input: BufferedInputStream, maxBytes: Int): String? {
        val buffer = ByteArrayOutputStream()
        while (buffer.size() < maxBytes) {
            val b = input.read()
            if (b == -1) return if (buffer.size() == 0) null else buffer.toString("ISO-8859-1")
            if (b == '\n'.code) break
            if (b != '\r'.code) buffer.write(b)
        }
        return buffer.toString("ISO-8859-1")
    }

    private fun readHeaders(input: BufferedInputStream): Map<String, String>? {
        val headers = HashMap<String, String>()
        var totalBytes = 0
        for (i in 0 until MAX_HEADER_COUNT) {
            val line = readAsciiLine(input, MAX_HEADER_LINE_BYTES) ?: return headers
            if (line.isEmpty()) return headers
            totalBytes += line.length
            if (totalBytes > MAX_TOTAL_HEADERS_BYTES) return null
            val colon = line.indexOf(':')
            if (colon > 0) {
                val key = line.substring(0, colon).trim().lowercase(Locale.ROOT)
                val value = line.substring(colon + 1).trim()
                headers[key] = value
            }
        }
        return null
    }

    private fun readFixedBytes(input: BufferedInputStream, count: Int): ByteArray {
        if (count <= 0) return ByteArray(0)
        val result = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(result, offset, count - offset)
            if (read <= 0) break
            offset += read
        }
        return if (offset == count) result else result.copyOf(offset)
    }

    private fun decodePathSafely(rawPath: String): String? {
        return runCatching {
            val decoded = URLDecoder.decode(rawPath.replace("+", "%2B"), "UTF-8")
            if (decoded.startsWith("/")) decoded else "/$decoded"
        }.getOrNull()
    }

    private fun containsTraversalSegment(path: String): Boolean {
        return path.split('/').any { it == ".." }
    }

    private fun encodePathSegment(segment: String): String {
        return java.net.URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
    }

    private fun escapeHtml(input: String): String {
        val sb = StringBuilder(input.length)
        for (c in input) {
            when (c) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&#39;")
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }

    private fun escapeJsonString(input: String): String {
        val sb = StringBuilder(input.length)
        for (c in input) {
            when (c) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (c.code < 0x20) sb.append(String.format("\\u%04x", c.code)) else sb.append(c)
            }
        }
        return sb.toString()
    }

    private fun httpDateNow(): String {
        val fmt = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("GMT")
        return fmt.format(Date())
    }

    companion object {
        private const val SOCKET_TIMEOUT_MS = 10_000
        private const val MAX_CONCURRENT_CLIENTS = 32
        private const val MAX_REQUEST_LINE_BYTES = 4096
        private const val MAX_HEADER_LINE_BYTES = 4096
        private const val MAX_HEADER_COUNT = 64
        private const val MAX_TOTAL_HEADERS_BYTES = 16_384
        private const val MAX_BODY_BYTES = 1024 * 1024 // 1 MB for /api/echo
        private const val MAX_LOGS = 250
    }
}
