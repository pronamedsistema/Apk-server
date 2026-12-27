package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BindMode
import com.example.data.NetworkAddressInfo
import com.example.data.ServerMetrics
import com.example.data.ServerSettings
import com.example.data.ServerStatus
import com.example.data.TestRequestResult
import com.example.server.NetworkUtils
import com.example.ui.components.SectionHeader
import com.example.ui.components.ServerCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalServerColors
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.MonoUrlStyle

@Composable
fun DashboardScreen(
    status: ServerStatus,
    settings: ServerSettings,
    metrics: ServerMetrics,
    addresses: List<NetworkAddressInfo>,
    testResult: TestRequestResult,
    onToggleServer: () -> Unit,
    onRefreshNetwork: () -> Unit,
    onOpenPreview: (String) -> Unit,
    onRunSelfTest: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalServerColors.current
    val isRunning = status is ServerStatus.Running
    val activePort = (status as? ServerStatus.Running)?.port ?: settings.port
    val activeHost = (status as? ServerStatus.Running)?.host ?: settings.bindMode.host
    val lanAddresses = addresses.filter { !it.isLoopback }
    val localUrl = "http://127.0.0.1:$activePort"
    val primaryLanUrl = lanAddresses.firstOrNull()?.let { "http://${it.ip}:$activePort" }
    val msgUrlCopied = stringResource(R.string.msg_url_copied)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.app_tagline),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, ext.cardBorder)
                    ) {
                        Text(
                            text = ":$activePort",
                            style = MonoUrlStyle,
                            color = if (isRunning) ext.statusOnline else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Hero Power Console Card
            item {
                HeroControlCard(
                    status = status,
                    host = activeHost,
                    port = activePort,
                    onToggleServer = onToggleServer
                )
            }

            // Error Banner (if bind failed)
            if (status is ServerStatus.Error) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = ext.statusErrorBg,
                        border = BorderStroke(1.dp, ext.statusError.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = ext.statusError,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = status.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.statusError
                            )
                        }
                    }
                }
            }

            // Access URLs
            item {
                SectionHeader(
                    title = stringResource(R.string.label_addresses_title),
                    trailing = {
                        IconButton(
                            onClick = onRefreshNetwork,
                            modifier = Modifier.testTag("refresh_network_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Actualizar red",
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
                ServerCard {
                    AddressRow(
                        icon = Icons.Filled.PhoneAndroid,
                        label = stringResource(R.string.label_local_url),
                        url = localUrl,
                        enabled = isRunning,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        onCopy = {
                            copyToClipboard(context, localUrl)
                            onShowMessage(msgUrlCopied)
                        },
                        onShare = { shareUrl(context, localUrl) },
                        onOpenExternal = { openExternalBrowser(context, localUrl) },
                        testTagPrefix = "local"
                    )

                    if (settings.bindMode == BindMode.ALL_INTERFACES) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = ext.cardBorder
                        )
                        if (primaryLanUrl != null) {
                            AddressRow(
                                icon = Icons.Filled.Wifi,
                                label = stringResource(R.string.label_lan_url),
                                url = primaryLanUrl,
                                enabled = isRunning,
                                accentColor = ext.statusOnline,
                                onCopy = {
                                    copyToClipboard(context, primaryLanUrl)
                                    onShowMessage(msgUrlCopied)
                                },
                                onShare = { shareUrl(context, primaryLanUrl) },
                                onOpenExternal = { openExternalBrowser(context, primaryLanUrl) },
                                testTagPrefix = "lan"
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Public,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = stringResource(R.string.label_no_lan),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { onOpenPreview(localUrl) },
                            enabled = isRunning,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_preview_button"),
                            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Language,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_preview),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = onRunSelfTest,
                            enabled = isRunning && testResult !is TestRequestResult.Testing,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("self_test_button"),
                            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 12.dp)
                        ) {
                            if (testResult is TestRequestResult.Testing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Bolt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_test_request),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    AnimatedVisibility(visible = testResult is TestRequestResult.Success || testResult is TestRequestResult.Failure) {
                        Column(modifier = Modifier.padding(top = 12.dp)) {
                            when (testResult) {
                                is TestRequestResult.Success -> {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        color = ext.codeBackground,
                                        border = BorderStroke(1.dp, ext.statusOnline.copy(alpha = 0.35f))
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.CheckCircle,
                                                    contentDescription = null,
                                                    tint = ext.statusOnline,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = stringResource(
                                                        R.string.msg_test_ok,
                                                        testResult.statusCode,
                                                        testResult.latencyMs
                                                    ),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = ext.statusOnline
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = testResult.previewBody,
                                                style = MonoCodeStyle,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                }
                                is TestRequestResult.Failure -> {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        color = ext.statusErrorBg
                                    ) {
                                        Text(
                                            text = stringResource(R.string.msg_test_failed, testResult.errorMessage),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ext.statusError,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }
                                else -> Unit
                            }
                        }
                    }
                }
            }

            // Live Telemetry 2x2 Grid
            item {
                SectionHeader(title = stringResource(R.string.label_metrics_title))
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            icon = Icons.Filled.SwapVert,
                            label = stringResource(R.string.metric_requests),
                            value = metrics.totalRequests.toString(),
                            subtitle = "${metrics.okCount} OK · ${metrics.clientErrorCount + metrics.serverErrorCount} err",
                            accent = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            icon = Icons.Filled.Speed,
                            label = stringResource(R.string.metric_active),
                            value = metrics.activeConnections.toString(),
                            subtitle = if (isRunning) "Escuchando" else "En reposo",
                            accent = ext.statusOnline,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            icon = Icons.Filled.Storage,
                            label = stringResource(R.string.metric_sent),
                            value = NetworkUtils.formatBytes(metrics.totalBytesSent),
                            subtitle = "HTTP/1.1",
                            accent = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            icon = Icons.Filled.Timer,
                            label = stringResource(R.string.metric_uptime),
                            value = NetworkUtils.formatUptime(metrics.uptimeSeconds),
                            subtitle = if (settings.bindMode == BindMode.ALL_INTERFACES) "Red local" else "Solo local",
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun HeroControlCard(
    status: ServerStatus,
    host: String,
    port: Int,
    onToggleServer: () -> Unit
) {
    val ext = LocalServerColors.current
    val isRunning = status is ServerStatus.Running
    val isBusy = status is ServerStatus.Starting || status is ServerStatus.Stopping

    val infinite = rememberInfiniteTransition(label = "server_pulse")
    val pulseProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_progress"
    )

    val orbScale by animateFloatAsState(
        targetValue = if (isRunning) 1.04f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "orb_scale"
    )

    val orbColor by animateColorAsState(
        targetValue = when (status) {
            is ServerStatus.Running -> ext.statusOnline
            is ServerStatus.Error -> ext.statusError
            else -> MaterialTheme.colorScheme.surfaceContainerHighest
        },
        label = "orb_color"
    )

    val iconTint by animateColorAsState(
        targetValue = when (status) {
            is ServerStatus.Running -> MaterialTheme.colorScheme.onPrimary
            is ServerStatus.Error -> Color.White
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "icon_tint"
    )

    val (pillLabel, pillDot, pillBg, pillFg) = when (status) {
        is ServerStatus.Running -> Quad(
            stringResource(R.string.status_running),
            ext.statusOnline,
            ext.statusOnlineBg,
            ext.statusOnline
        )
        ServerStatus.Starting -> Quad(
            stringResource(R.string.status_starting),
            ext.statusWarning,
            ext.statusWarningBg,
            ext.statusWarning
        )
        ServerStatus.Stopping -> Quad(
            stringResource(R.string.status_stopping),
            ext.statusWarning,
            ext.statusWarningBg,
            ext.statusWarning
        )
        is ServerStatus.Error -> Quad(
            stringResource(R.string.status_error),
            ext.statusError,
            ext.statusErrorBg,
            ext.statusError
        )
        ServerStatus.Stopped -> Quad(
            stringResource(R.string.status_stopped),
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    val cdToggle = stringResource(R.string.cd_power_toggle)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (isRunning) ext.statusOnline.copy(alpha = 0.4f) else ext.cardBorder
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (isRunning) {
                        Brush.radialGradient(
                            colors = listOf(ext.glowAccent, Color.Transparent),
                            radius = 520f
                        )
                    } else {
                        Brush.radialGradient(
                            colors = listOf(Color.Transparent, Color.Transparent)
                        )
                    }
                )
                .padding(horizontal = 20.dp, vertical = 26.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                StatusPill(
                    label = pillLabel,
                    dotColor = pillDot,
                    containerColor = pillBg,
                    contentColor = pillFg
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Glowing Power Orb
                Box(
                    modifier = Modifier.size(156.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = this.center
                        val baseRadius = size.minDimension * 0.37f
                        if (isRunning) {
                            drawCircle(
                                color = ext.statusOnline.copy(alpha = (1f - pulseProgress) * 0.35f),
                                radius = baseRadius + (size.minDimension * 0.13f * pulseProgress),
                                center = center,
                                style = Stroke(width = 3.dp.toPx())
                            )
                            val second = (pulseProgress + 0.5f) % 1f
                            drawCircle(
                                color = ext.statusOnline.copy(alpha = (1f - second) * 0.22f),
                                radius = baseRadius + (size.minDimension * 0.13f * second),
                                center = center,
                                style = Stroke(width = 2.dp.toPx())
                            )
                        } else {
                            drawCircle(
                                color = ext.cardBorder,
                                radius = baseRadius + 10.dp.toPx(),
                                center = center,
                                style = Stroke(width = 1.5.dp.toPx())
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(106.dp)
                            .scale(orbScale)
                            .clip(CircleShape)
                            .background(orbColor)
                            .semantics { contentDescription = cdToggle }
                            .clickable(
                                enabled = !isBusy,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true),
                                onClick = onToggleServer
                            )
                            .testTag("power_toggle_orb"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(34.dp),
                                color = MaterialTheme.colorScheme.onSurface,
                                strokeWidth = 3.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.PowerSettingsNew,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "$host:$port",
                    style = MonoUrlStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = onToggleServer,
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .height(50.dp)
                        .testTag("primary_server_toggle_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = if (isRunning) {
                        ButtonDefaults.buttonColors(
                            containerColor = ext.statusErrorBg,
                            contentColor = ext.statusError
                        )
                    } else {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.PowerSettingsNew,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (isRunning) R.string.action_stop_server else R.string.action_start_server
                        ),
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
        }
    }
}

@Composable
private fun AddressRow(
    icon: ImageVector,
    label: String,
    url: String,
    enabled: Boolean,
    accentColor: Color,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit,
    testTagPrefix: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = url,
                style = MonoUrlStyle,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onCopy,
                modifier = Modifier.testTag("${testTagPrefix}_copy_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = stringResource(R.string.cd_copy_address),
                    modifier = Modifier.size(19.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onShare,
                modifier = Modifier.testTag("${testTagPrefix}_share_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = stringResource(R.string.cd_share_address),
                    modifier = Modifier.size(19.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onOpenExternal,
                enabled = enabled,
                modifier = Modifier.testTag("${testTagPrefix}_open_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = stringResource(R.string.cd_open_browser),
                    modifier = Modifier.size(19.dp),
                    tint = if (enabled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                )
            }
        }
    }
}

@Composable
private fun MetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val ext = LocalServerColors.current
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MonoMetricStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("URL del servidor", text))
}

private fun shareUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Compartir URL"))
    }
}

fun openExternalBrowser(context: Context, url: String) {
    val parsed = Uri.parse(url)
    if (parsed.scheme != "http" && parsed.scheme != "https") return
    val intent = Intent(Intent.ACTION_VIEW, parsed)
    runCatching {
        context.startActivity(intent)
    }
}
