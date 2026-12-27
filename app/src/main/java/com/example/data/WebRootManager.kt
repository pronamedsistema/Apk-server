package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.server.MimeTypes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

class WebRootManager(private val context: Context) {

    val rootDir: File by lazy {
        File(context.filesDir, "www").apply {
            if (!exists()) mkdirs()
        }
    }

    private val canonicalRoot: String by lazy {
        rootDir.canonicalPath
    }

    suspend fun ensureStarterSite() = withContext(Dispatchers.IO) {
        if (!rootDir.exists()) rootDir.mkdirs()
        val existing = rootDir.listFiles()
        if (existing.isNullOrEmpty()) {
            writeStarterSiteFiles()
        }
    }

    suspend fun restoreStarterSite() = withContext(Dispatchers.IO) {
        if (!rootDir.exists()) rootDir.mkdirs()
        writeStarterSiteFiles()
    }

    private fun writeStarterSiteFiles() {
        File(rootDir, "index.html").writeText(STARTER_INDEX_HTML, Charsets.UTF_8)
        File(rootDir, "styles.css").writeText(STARTER_STYLES_CSS, Charsets.UTF_8)
        File(rootDir, "app.js").writeText(STARTER_APP_JS, Charsets.UTF_8)
    }

    /**
     * Resolves a relative path strictly confined inside [rootDir].
     * Returns null if traversal or invalid characters are detected.
     */
    fun resolveSafe(relativePath: String): File? {
        if (relativePath.contains('\u0000') || relativePath.contains('\\')) return null
        val cleaned = relativePath.trimStart('/')
        val candidate = if (cleaned.isEmpty()) rootDir else File(rootDir, cleaned)
        return runCatching {
            val canonical = candidate.canonicalPath
            if (canonical == canonicalRoot || canonical.startsWith(canonicalRoot + File.separator)) {
                candidate
            } else {
                null
            }
        }.getOrNull()
    }

    fun isValidSegmentName(name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed == "." || trimmed == "..") return false
        if (trimmed.contains('/') || trimmed.contains('\\') || trimmed.contains('\u0000')) return false
        if (trimmed.length > 120) return false
        return true
    }

    suspend fun listDirectory(relativeDir: String): List<WebFileItem> = withContext(Dispatchers.IO) {
        val dir = resolveSafe(relativeDir) ?: return@withContext emptyList()
        if (!dir.exists() || !dir.isDirectory) return@withContext emptyList()
        val files = dir.listFiles() ?: return@withContext emptyList()
        files.map { file ->
            val rel = file.canonicalPath
                .removePrefix(canonicalRoot)
                .trimStart(File.separatorChar)
                .replace(File.separatorChar, '/')
            val mime = if (file.isDirectory) "" else MimeTypes.fromFilename(file.name)
            WebFileItem(
                name = file.name,
                relativePath = rel,
                isDirectory = file.isDirectory,
                sizeBytes = if (file.isDirectory) 0L else file.length(),
                lastModifiedMs = file.lastModified(),
                childCount = if (file.isDirectory) (file.listFiles()?.size ?: 0) else 0,
                mimeType = mime,
                isEditableText = !file.isDirectory && MimeTypes.isEditableText(file.name) && file.length() <= MAX_EDITABLE_BYTES
            )
        }.sortedWith(compareByDescending<WebFileItem> { it.isDirectory }.thenBy { it.name.lowercase() })
    }

    suspend fun createFile(relativeDir: String, name: String): Result<WebFileItem> = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        if (!isValidSegmentName(trimmed)) {
            return@withContext Result.failure(IllegalArgumentException("Nombre no válido"))
        }
        val parent = resolveSafe(relativeDir)
            ?: return@withContext Result.failure(SecurityException("Ruta fuera del directorio permitido"))
        val target = resolveSafe(if (relativeDir.isBlank()) trimmed else "$relativeDir/$trimmed")
            ?: return@withContext Result.failure(SecurityException("Ruta fuera del directorio permitido"))
        if (!parent.exists() || !parent.isDirectory) {
            return@withContext Result.failure(IOException("La carpeta destino no existe"))
        }
        if (target.exists()) {
            return@withContext Result.failure(IOException("Ya existe un archivo con ese nombre"))
        }
        target.writeText(defaultTemplateFor(trimmed), Charsets.UTF_8)
        val rel = target.canonicalPath.removePrefix(canonicalRoot).trimStart(File.separatorChar).replace(File.separatorChar, '/')
        Result.success(
            WebFileItem(
                name = target.name,
                relativePath = rel,
                isDirectory = false,
                sizeBytes = target.length(),
                lastModifiedMs = target.lastModified(),
                mimeType = MimeTypes.fromFilename(target.name),
                isEditableText = MimeTypes.isEditableText(target.name)
            )
        )
    }

    suspend fun createFolder(relativeDir: String, name: String): Result<Unit> = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        if (!isValidSegmentName(trimmed)) {
            return@withContext Result.failure(IllegalArgumentException("Nombre no válido"))
        }
        val target = resolveSafe(if (relativeDir.isBlank()) trimmed else "$relativeDir/$trimmed")
            ?: return@withContext Result.failure(SecurityException("Ruta no permitida"))
        if (target.exists()) {
            return@withContext Result.failure(IOException("Ya existe una carpeta con ese nombre"))
        }
        if (target.mkdirs()) Result.success(Unit)
        else Result.failure(IOException("No se pudo crear la carpeta"))
    }

    suspend fun renameItem(relativePath: String, newName: String): Result<Unit> = withContext(Dispatchers.IO) {
        val trimmed = newName.trim()
        if (!isValidSegmentName(trimmed)) {
            return@withContext Result.failure(IllegalArgumentException("Nombre no válido"))
        }
        val target = resolveSafe(relativePath)
            ?: return@withContext Result.failure(SecurityException("Ruta no permitida"))
        if (!target.exists() || target.canonicalPath == canonicalRoot) {
            return@withContext Result.failure(IOException("Elemento no encontrado"))
        }
        val parentRel = relativePath.substringBeforeLast('/', "")
        val destination = resolveSafe(if (parentRel.isBlank()) trimmed else "$parentRel/$trimmed")
            ?: return@withContext Result.failure(SecurityException("Destino no permitido"))
        if (destination.exists()) {
            return@withContext Result.failure(IOException("Ya existe un elemento con ese nombre"))
        }
        if (target.renameTo(destination)) Result.success(Unit)
        else Result.failure(IOException("No se pudo renombrar el elemento"))
    }

    suspend fun deleteItem(relativePath: String): Result<Unit> = withContext(Dispatchers.IO) {
        val target = resolveSafe(relativePath)
            ?: return@withContext Result.failure(SecurityException("Ruta no permitida"))
        if (!target.exists() || target.canonicalPath == canonicalRoot) {
            return@withContext Result.failure(IOException("No se puede eliminar la carpeta raíz"))
        }
        val deleted = if (target.isDirectory) target.deleteRecursively() else target.delete()
        if (deleted) Result.success(Unit)
        else Result.failure(IOException("No se pudo eliminar"))
    }

    suspend fun readTextFile(relativePath: String): Result<String> = withContext(Dispatchers.IO) {
        val target = resolveSafe(relativePath)
            ?: return@withContext Result.failure(SecurityException("Ruta no permitida"))
        if (!target.exists() || target.isDirectory) {
            return@withContext Result.failure(IOException("Archivo no encontrado"))
        }
        if (target.length() > MAX_EDITABLE_BYTES) {
            return@withContext Result.failure(IOException("El archivo es demasiado grande para editarlo aquí (>512 KB)"))
        }
        runCatching { target.readText(Charsets.UTF_8) }
    }

    suspend fun writeTextFile(relativePath: String, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        val target = resolveSafe(relativePath)
            ?: return@withContext Result.failure(SecurityException("Ruta no permitida"))
        if (target.isDirectory || target.canonicalPath == canonicalRoot) {
            return@withContext Result.failure(IOException("Ruta no válida"))
        }
        runCatching { target.writeText(content, Charsets.UTF_8) }
    }

    suspend fun importFromUri(relativeDir: String, uri: Uri, fallbackExtension: String? = null): Result<String> =
        withContext(Dispatchers.IO) {
            val parent = resolveSafe(relativeDir)
                ?: return@withContext Result.failure(SecurityException("Carpeta no válida"))
            if (!parent.exists() || !parent.isDirectory) {
                return@withContext Result.failure(IOException("Carpeta destino inexistente"))
            }
            val rawName = queryDisplayName(uri) ?: "archivo_${System.currentTimeMillis()}${fallbackExtension.orEmpty()}"
            val sanitized = sanitizeFilename(rawName)
            var candidateName = sanitized
            var counter = 1
            while (File(parent, candidateName).exists()) {
                val base = sanitized.substringBeforeLast('.', sanitized)
                val ext = sanitized.substringAfterLast('.', "")
                candidateName = if (ext.isNotEmpty() && base != sanitized) {
                    "${base}_${counter}.$ext"
                } else {
                    "${sanitized}_$counter"
                }
                counter++
            }
            val target = resolveSafe(if (relativeDir.isBlank()) candidateName else "$relativeDir/$candidateName")
                ?: return@withContext Result.failure(SecurityException("Nombre de archivo no permitido"))

            runCatching {
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IOException("No se pudo leer el archivo seleccionado")
                input.use { inStream ->
                    target.outputStream().use { outStream ->
                        inStream.copyTo(outStream)
                    }
                }
                candidateName
            }
        }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }

    private fun sanitizeFilename(raw: String): String {
        val base = raw.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[\\u0000-\\u001F<>:\"/\\\\|?*]"), "_")
            .trim()
            .trimStart('.')
        return when {
            base.isEmpty() -> "archivo_${System.currentTimeMillis()}"
            base.length > 100 -> base.take(100)
            else -> base
        }
    }

    private fun defaultTemplateFor(filename: String): String {
        return when (filename.substringAfterLast('.', "").lowercase()) {
            "html", "htm" -> """<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>${filename.substringBeforeLast('.')}</title>
  <style>
    body { font-family: system-ui, sans-serif; background: #0b1220; color: #e2e8f0; padding: 2rem; }
    h1 { color: #00d68f; }
  </style>
</head>
<body>
  <h1>Hola desde Servidor Web</h1>
  <p>Edita este archivo desde la app para ver los cambios al instante.</p>
</body>
</html>
"""
            "css" -> "/* Estilos personalizados */\nbody {\n  margin: 0;\n  font-family: system-ui, sans-serif;\n}\n"
            "js", "mjs" -> "// Script cargado desde tu servidor Android\nconsole.log('Servidor Web activo');\n"
            "json" -> "{\n  \"mensaje\": \"Hola mundo\",\n  \"activo\": true\n}\n"
            else -> ""
        }
    }

    companion object {
        private const val MAX_EDITABLE_BYTES = 512L * 1024L

        private val STARTER_INDEX_HTML = """<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>Servidor Web en Android</title>
  <link rel="stylesheet" href="styles.css">
</head>
<body>
  <main class="container">
    <div class="badge"><span class="dot"></span> En línea desde Android</div>
    <h1>Tu servidor HTTP<br>está funcionando</h1>
    <p class="subtitle">
      Esta página se sirve directamente desde la carpeta <code>www/</code> en tu dispositivo.
      Puedes editar <code>index.html</code>, subir tus propios sitios o consultar el estado del servidor.
    </p>
    <section class="actions">
      <button id="pingBtn" class="btn-primary">Consultar /api/status</button>
      <a href="/api/status" class="btn-secondary">Ver JSON</a>
    </section>
    <pre id="output" class="console hidden"></pre>
    <footer>
      <span>Puerto activo: <strong id="portLabel">--</strong></span>
      <span>•</span>
      <span>HTTP/1.1 Estático</span>
    </footer>
  </main>
  <script src="app.js"></script>
</body>
</html>
"""

        private val STARTER_STYLES_CSS = """:root {
  --bg: #0b1220;
  --surface: #131e33;
  --border: #22324f;
  --text: #f1f5f9;
  --muted: #94a3b8;
  --accent: #00d68f;
  --cyan: #38bdf8;
}
* { box-sizing: border-box; margin: 0; padding: 0; }
body {
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: 24px;
  font-family: system-ui, -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif;
  background: radial-gradient(circle at 20% 20%, #102a3c 0%, var(--bg) 55%);
  color: var(--text);
}
.container {
  width: 100%;
  max-width: 560px;
  background: rgba(19, 30, 51, 0.88);
  border: 1px solid var(--border);
  border-radius: 24px;
  padding: 36px 28px;
  box-shadow: 0 24px 60px rgba(0, 0, 0, 0.45);
}
.badge {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 6px 12px;
  border-radius: 999px;
  background: rgba(0, 214, 143, 0.14);
  color: var(--accent);
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 20px;
}
.dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--accent);
  box-shadow: 0 0 12px var(--accent);
}
h1 {
  font-size: clamp(28px, 6vw, 40px);
  line-height: 1.12;
  letter-spacing: -0.02em;
  margin-bottom: 14px;
}
.subtitle {
  color: var(--muted);
  line-height: 1.6;
  font-size: 15px;
  margin-bottom: 28px;
}
code {
  background: rgba(56, 189, 248, 0.12);
  color: var(--cyan);
  padding: 2px 6px;
  border-radius: 6px;
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 0.92em;
}
.actions {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 20px;
}
button, a {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 12px 18px;
  border-radius: 12px;
  font-size: 14px;
  font-weight: 600;
  text-decoration: none;
  cursor: pointer;
  border: none;
  transition: transform 0.15s ease, opacity 0.15s ease;
}
button:active, a:active { transform: scale(0.97); }
.btn-primary {
  background: var(--accent);
  color: #062118;
}
.btn-secondary {
  background: transparent;
  color: var(--text);
  border: 1px solid var(--border);
}
.console {
  background: #070d18;
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 14px;
  color: #7dd3fc;
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
  overflow-x: auto;
  margin-bottom: 20px;
  line-height: 1.5;
}
.hidden { display: none; }
footer {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  color: var(--muted);
  font-size: 12px;
  border-top: 1px solid var(--border);
  padding-top: 16px;
}
footer strong { color: var(--text); }
"""

        private val STARTER_APP_JS = """const portLabel = document.getElementById('portLabel');
portLabel.textContent = window.location.port || '80';

const pingBtn = document.getElementById('pingBtn');
const output = document.getElementById('output');

pingBtn.addEventListener('click', async () => {
  output.classList.remove('hidden');
  output.textContent = 'Consultando /api/status...';
  const start = performance.now();
  try {
    const res = await fetch('/api/status');
    const data = await res.json();
    const elapsed = Math.round(performance.now() - start);
    output.textContent = JSON.stringify({ ...data, clientLatencyMs: elapsed }, null, 2);
  } catch (err) {
    output.textContent = 'Error al conectar: ' + err.message;
  }
});
"""
    }
}
