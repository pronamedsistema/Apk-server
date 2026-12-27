package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BindMode
import com.example.data.ServerSettings
import com.example.data.SettingsRepository
import com.example.data.ThemeMode
import com.example.ui.components.SectionHeader
import com.example.ui.components.ServerCard
import com.example.ui.theme.LocalServerColors

@Composable
fun SettingsScreen(
    settings: ServerSettings,
    onUpdatePort: (Int) -> Unit,
    onUpdateBindMode: (BindMode) -> Unit,
    onUpdateDirectoryListing: (Boolean) -> Unit,
    onUpdateSpaFallback: (Boolean) -> Unit,
    onUpdateCorsEnabled: (Boolean) -> Unit,
    onUpdateCacheEnabled: (Boolean) -> Unit,
    onUpdateThemeMode: (ThemeMode) -> Unit,
    onRestoreStarterSite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalServerColors.current
    var portInput by remember(settings.port) { mutableStateOf(settings.port.toString()) }
    var portError by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }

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
            item {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Network & Port
            item {
                SectionHeader(title = stringResource(R.string.settings_section_network))
                Spacer(modifier = Modifier.height(6.dp))
                ServerCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = portInput,
                            onValueChange = { raw ->
                                if (raw.length <= 5 && raw.all { it.isDigit() }) {
                                    portInput = raw
                                    val parsed = raw.toIntOrNull()
                                    portError = parsed == null || parsed !in SettingsRepository.MIN_PORT..SettingsRepository.MAX_PORT
                                }
                            },
                            label = { Text(stringResource(R.string.settings_port_label)) },
                            supportingText = {
                                Text(
                                    text = if (portError) {
                                        stringResource(R.string.settings_port_invalid)
                                    } else {
                                        stringResource(R.string.settings_port_hint)
                                    }
                                )
                            },
                            isError = portError,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_port_input")
                        )
                        Button(
                            onClick = {
                                val parsed = portInput.toIntOrNull()
                                if (parsed != null && parsed in SettingsRepository.MIN_PORT..SettingsRepository.MAX_PORT) {
                                    portError = false
                                    onUpdatePort(parsed)
                                } else {
                                    portError = true
                                }
                            },
                            enabled = !portError && portInput.toIntOrNull() != settings.port,
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .height(50.dp)
                                .testTag("settings_port_apply_button")
                        ) {
                            Text("Aplicar")
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = ext.cardBorder)

                    Text(
                        text = stringResource(R.string.settings_bind_mode),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    BindOptionRow(
                        selected = settings.bindMode == BindMode.ALL_INTERFACES,
                        title = stringResource(R.string.settings_bind_all_title),
                        subtitle = stringResource(R.string.settings_bind_all_desc),
                        onClick = { onUpdateBindMode(BindMode.ALL_INTERFACES) },
                        testTag = "bind_all_option"
                    )
                    BindOptionRow(
                        selected = settings.bindMode == BindMode.LOCALHOST_ONLY,
                        title = stringResource(R.string.settings_bind_local_title),
                        subtitle = stringResource(R.string.settings_bind_local_desc),
                        onClick = { onUpdateBindMode(BindMode.LOCALHOST_ONLY) },
                        testTag = "bind_local_option"
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.settings_restart_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // HTTP Behavior
            item {
                SectionHeader(title = stringResource(R.string.settings_section_behavior))
                Spacer(modifier = Modifier.height(6.dp))
                ServerCard {
                    ToggleRow(
                        title = stringResource(R.string.settings_dir_listing),
                        subtitle = stringResource(R.string.settings_dir_listing_desc),
                        checked = settings.directoryListing,
                        onCheckedChange = onUpdateDirectoryListing,
                        testTag = "toggle_dir_listing"
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = ext.cardBorder)
                    ToggleRow(
                        title = stringResource(R.string.settings_spa_fallback),
                        subtitle = stringResource(R.string.settings_spa_fallback_desc),
                        checked = settings.spaFallback,
                        onCheckedChange = onUpdateSpaFallback,
                        testTag = "toggle_spa_fallback"
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = ext.cardBorder)
                    ToggleRow(
                        title = stringResource(R.string.settings_cors),
                        subtitle = stringResource(R.string.settings_cors_desc),
                        checked = settings.corsEnabled,
                        onCheckedChange = onUpdateCorsEnabled,
                        testTag = "toggle_cors"
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = ext.cardBorder)
                    ToggleRow(
                        title = stringResource(R.string.settings_cache),
                        subtitle = stringResource(R.string.settings_cache_desc),
                        checked = settings.cacheEnabled,
                        onCheckedChange = onUpdateCacheEnabled,
                        testTag = "toggle_cache"
                    )
                }
            }

            // Appearance
            item {
                SectionHeader(title = stringResource(R.string.settings_section_appearance))
                Spacer(modifier = Modifier.height(6.dp))
                ServerCard {
                    val modes = listOf(
                        ThemeMode.SYSTEM to stringResource(R.string.settings_theme_system),
                        ThemeMode.DARK to stringResource(R.string.settings_theme_dark),
                        ThemeMode.LIGHT to stringResource(R.string.settings_theme_light)
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        modes.forEachIndexed { index, (mode, label) ->
                            SegmentedButton(
                                selected = settings.themeMode == mode,
                                onClick = { onUpdateThemeMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                                modifier = Modifier.testTag("theme_option_${mode.name.lowercase()}")
                            ) {
                                Text(label)
                            }
                        }
                    }
                }
            }

            // Starter site reset
            item {
                SectionHeader(title = stringResource(R.string.settings_section_site))
                Spacer(modifier = Modifier.height(6.dp))
                ServerCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showRestoreDialog = true }
                            .padding(vertical = 4.dp)
                            .testTag("restore_starter_site_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier.size(40.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Restore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_restore_site),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.settings_restore_site_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Security info card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = ext.statusOnlineBg.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, ext.statusOnline.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = ext.statusOnline,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.settings_section_security),
                                style = MaterialTheme.typography.titleSmall,
                                color = ext.statusOnline
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.settings_security_summary),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = { Text(stringResource(R.string.settings_restore_dialog_title)) },
            text = { Text(stringResource(R.string.settings_restore_dialog_msg)) },
            confirmButton = {
                Button(
                    onClick = {
                        showRestoreDialog = false
                        onRestoreStarterSite()
                    }
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun BindOptionRow(
    selected: Boolean,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
