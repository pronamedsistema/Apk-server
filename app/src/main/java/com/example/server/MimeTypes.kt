package com.example.server

import java.util.Locale

object MimeTypes {
    private val map = mapOf(
        "html" to "text/html; charset=utf-8",
        "htm" to "text/html; charset=utf-8",
        "css" to "text/css; charset=utf-8",
        "js" to "application/javascript; charset=utf-8",
        "mjs" to "application/javascript; charset=utf-8",
        "json" to "application/json; charset=utf-8",
        "xml" to "application/xml; charset=utf-8",
        "txt" to "text/plain; charset=utf-8",
        "md" to "text/markdown; charset=utf-8",
        "csv" to "text/csv; charset=utf-8",
        "svg" to "image/svg+xml",
        "png" to "image/png",
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "webp" to "image/webp",
        "gif" to "image/gif",
        "ico" to "image/x-icon",
        "bmp" to "image/bmp",
        "woff" to "font/woff",
        "woff2" to "font/woff2",
        "ttf" to "font/ttf",
        "otf" to "font/otf",
        "pdf" to "application/pdf",
        "zip" to "application/zip",
        "gz" to "application/gzip",
        "mp3" to "audio/mpeg",
        "wav" to "audio/wav",
        "ogg" to "audio/ogg",
        "mp4" to "video/mp4",
        "webm" to "video/webm",
        "wasm" to "application/wasm",
        "webmanifest" to "application/manifest+json; charset=utf-8"
    )

    private val editableExtensions = setOf(
        "html", "htm", "css", "js", "mjs", "json", "xml",
        "txt", "md", "csv", "svg", "webmanifest", "yaml", "yml", "ini", "conf", "env"
    )

    fun fromFilename(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return map[ext] ?: "application/octet-stream"
    }

    fun isEditableText(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return ext in editableExtensions || !name.contains('.')
    }

    fun isCacheableStatic(mimeType: String): Boolean {
        return !mimeType.startsWith("text/html") && !mimeType.startsWith("application/json")
    }
}
