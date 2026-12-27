package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.HttpRequestLog
import com.example.server.NetworkUtils
import com.example.ui.components.EmptyStatePanel
import com.example.ui.theme.LocalServerColors
import com.example.ui.theme.MonoUrlStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LogFilter { ALL, GET, POST, ERRORS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogsScreen(
    logs: List<HttpRequestLog>,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalServerColors.current
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(LogFilter.ALL) }
    var selectedLog by remember { mutableStateOf<HttpRequestLog?>(null) }

    val filteredLogs = remember(logs, searchQuery, activeFilter) {
        logs.filter { entry ->
            val matchesFilter = when (activeFilter) {
                LogFilter.ALL -> true
                LogFilter.GET -> entry.method == "GET" || entry.method == "HEAD"
                LogFilter.POST -> entry.method == "POST"
                LogFilter.ERRORS -> entry.statusCode >= 400
            }
            val q = searchQuery.trim().lowercase(Locale.ROOT)
            val matchesQuery = q.isEmpty() ||
                entry.path.lowercase(Locale.ROOT).contains(q) ||
                entry.clientIp.lowercase(Locale.ROOT).contains(q) ||
                entry.statusCode.toString().contains(q)
            matchesFilter && matchesQuery
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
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
                        text = stringResource(R.string.logs_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${filteredLogs.size} / ${logs.size} peticiones",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onClearLogs,
                    enabled = logs.isNotEmpty(),
                    modifier = Modifier.testTag("logs_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteSweep,
                        contentDescription = stringResource(R.string.logs_clear),
                        tint = if (logs.isNotEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    )
                }
            }

            // Search
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.logs_search_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Limpiar búsqueda", modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("logs_search_input")
            )

            // Filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = activeFilter == LogFilter.ALL,
                    onClick = { activeFilter = LogFilter.ALL },
                    label = { Text(stringResource(R.string.logs_filter_all)) },
                    modifier = Modifier.testTag("logs_filter_all")
                )
                FilterChip(
                    selected = activeFilter == LogFilter.GET,
                    onClick = { activeFilter = LogFilter.GET },
                    label = { Text("GET") },
                    modifier = Modifier.testTag("logs_filter_get")
                )
                FilterChip(
                    selected = activeFilter == LogFilter.POST,
                    onClick = { activeFilter = LogFilter.POST },
                    label = { Text("POST") },
                    modifier = Modifier.testTag("logs_filter_post")
                )
                FilterChip(
                    selected = activeFilter == LogFilter.ERRORS,
                    onClick = { activeFilter = LogFilter.ERRORS },
                    label = { Text(stringResource(R.string.logs_filter_errors)) },
                    modifier = Modifier.testTag("logs_filter_errors")
                )
            }

            if (filteredLogs.isEmpty()) {
                EmptyStatePanel(
                    icon = Icons.Filled.Terminal,
                    title = stringResource(R.string.logs_empty_title),
                    description = stringResource(R.string.logs_empty_desc)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredLogs, key = { it.id }) { entry ->
                        RequestLogCard(
                            entry = entry,
                            onClick = { selectedLog = entry }
                        )
                    }
                }
            }
        }
    }

    selectedLog?.let { entry ->
        ModalBottomSheet(
            onDismissRequest = { selectedLog = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.logs_detail_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                HorizontalDivider(color = ext.cardBorder)
                DetailRow(stringResource(R.string.logs_detail_method), entry.method)
                DetailRow(stringResource(R.string.logs_detail_path), entry.path, mono = true)
                DetailRow(stringResource(R.string.logs_detail_status), "${entry.statusCode} ${entry.statusText}")
                DetailRow(stringResource(R.string.logs_detail_ip), entry.clientIp, mono = true)
                DetailRow(stringResource(R.string.logs_detail_latency), "${entry.latencyMs} ms")
                DetailRow(stringResource(R.string.logs_detail_bytes), NetworkUtils.formatBytes(entry.bytesSent))
                DetailRow(stringResource(R.string.logs_detail_time), formatTime(entry.timestampMs))
                if (entry.userAgent.isNotBlank()) {
                    DetailRow(stringResource(R.string.logs_detail_agent), entry.userAgent)
                }
            }
        }
    }
}

@Composable
private fun RequestLogCard(
    entry: HttpRequestLog,
    onClick: () -> Unit
) {
    val ext = LocalServerColors.current
    val (statusBg, statusFg) = when {
        entry.statusCode in 200..299 -> ext.statusOnlineBg to ext.statusOnline
        entry.statusCode in 300..399 -> ext.statusInfoBg to ext.statusInfo
        entry.statusCode in 400..499 -> ext.statusWarningBg to ext.statusWarning
        else -> ext.statusErrorBg to ext.statusError
    }
    val methodColor = when (entry.method) {
        "GET", "HEAD" -> ext.statusInfo
        "POST" -> ext.statusWarning
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("log_item_${entry.id}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = statusBg
            ) {
                Text(
                    text = entry.statusCode.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = statusFg,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.method,
                        style = MaterialTheme.typography.labelSmall,
                        color = methodColor
                    )
                    Text(
                        text = entry.path,
                        style = MonoUrlStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${formatTime(entry.timestampMs)} · ${entry.clientIp} · ${entry.latencyMs} ms · ${NetworkUtils.formatBytes(entry.bytesSent)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    mono: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(104.dp)
        )
        Text(
            text = value,
            style = if (mono) MonoUrlStyle else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun formatTime(timestampMs: Long): String {
    return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(timestampMs))
}
