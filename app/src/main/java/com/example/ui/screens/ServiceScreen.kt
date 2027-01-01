package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.protocol.ConnectionState
import com.example.ui.MainUiState
import com.example.ui.components.BannerTone
import com.example.ui.components.GroupedCard
import com.example.ui.components.HairlineDivider
import com.example.ui.components.NoticeBanner
import com.example.ui.components.SectionLabel
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalMtxColors
import com.example.ui.theme.TelemetryValueStyle
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ServiceScreen(
    state: MainUiState,
    onReadStatus: () -> Unit,
    onWriteCustomKm: (Int) -> Unit,
    onResetDefault5000: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isConnected = state.connectionState is ConnectionState.Connected
    val profile = state.protocolProfile
    val status = state.serviceStatus
    val mtx = LocalMtxColors.current

    var showCustomDialog by remember { mutableStateOf(false) }
    var showDefaultDialog by remember { mutableStateOf(false) }
    var kmInput by remember { mutableStateOf("5000") }
    var kmError by remember { mutableStateOf<String?>(null) }

    if (showCustomDialog) {
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.service_custom_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.service_custom_dialog_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = kmInput,
                        onValueChange = { raw ->
                            kmInput = raw.filter { it.isDigit() }.take(5)
                            kmError = null
                        },
                        singleLine = true,
                        label = { Text(stringResource(R.string.service_km_label)) },
                        suffix = { Text("km") },
                        isError = kmError != null,
                        supportingText = kmError?.let { { Text(it) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_service_km_input"),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        listOf(1000, 5000, 7500, 10000, 15000).forEach { preset ->
                            FilterChip(
                                selected = kmInput == preset.toString(),
                                onClick = {
                                    kmInput = preset.toString()
                                    kmError = null
                                },
                                label = { Text("%,d".format(Locale.US, preset)) },
                                modifier = Modifier.testTag("km_preset_$preset"),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val parsed = kmInput.toIntOrNull()
                        if (parsed == null || parsed !in 500..30000) {
                            kmError = "Enter a distance between 500 and 30,000 km."
                        } else {
                            showCustomDialog = false
                            onWriteCustomKm(parsed)
                        }
                    },
                    modifier = Modifier.testTag("confirm_custom_service_button"),
                ) {
                    Text(stringResource(R.string.service_write_did, profile.serviceRemainingDid))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showDefaultDialog) {
        AlertDialog(
            onDismissRequest = { showDefaultDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.service_default_dialog_title)) },
            text = { Text(stringResource(R.string.service_default_dialog_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDefaultDialog = false
                        onResetDefault5000()
                    },
                    modifier = Modifier.testTag("confirm_default_service_button"),
                ) {
                    Text(stringResource(R.string.service_reset_did, profile.serviceDefaultResetDid))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDefaultDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 700.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column {
                    Text(
                        text = stringResource(R.string.service_title),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.service_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (state.connectionState is ConnectionState.Connecting) {
                item {
                    NoticeBanner(
                        text = stringResource(R.string.reconnecting_to, state.connectionState.deviceName),
                        tone = BannerTone.INFO,
                    )
                }
            }

            // Status Cards (F205 & F206)
            item {
                Column {
                    SectionLabel(stringResource(R.string.service_status_section))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ServiceMetricCard(
                            title = stringResource(R.string.service_count_title),
                            did = profile.serviceCountDid,
                            value = status.serviceCount?.toString() ?: "—",
                            unit = "resets",
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        ServiceMetricCard(
                            title = stringResource(R.string.service_remaining_title),
                            did = profile.serviceRemainingDid,
                            value = status.kmRemaining?.let { "%,d".format(Locale.US, it) } ?: "—",
                            unit = "km",
                            accent = mtx.positive,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onReadStatus,
                        enabled = !state.isBusyService,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("read_service_status_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        if (state.isBusyService) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.service_read_all))
                        }
                    }
                }
            }

            status.lastActionMessage?.let { msg ->
                item {
                    NoticeBanner(
                        text = msg,
                        tone = if (status.lastActionIsError) BannerTone.DANGER else BannerTone.POSITIVE,
                    )
                }
            }

            // Reset Functions Grouped Card
            item {
                Column {
                    SectionLabel(stringResource(R.string.service_reset_section))
                    GroupedCard {
                        ServiceActionRow(
                            icon = Icons.Rounded.Tune,
                            iconTint = MaterialTheme.colorScheme.primary,
                            title = stringResource(R.string.service_reset_custom_title),
                            subtitle = stringResource(R.string.service_reset_custom_sub),
                            badge = profile.serviceRemainingDid,
                            enabled = isConnected && !state.isBusyService,
                            testTag = "custom_service_reset_row",
                            onClick = { showCustomDialog = true },
                        )
                        HairlineDivider(insetStart = 62)
                        ServiceActionRow(
                            icon = Icons.Rounded.RestartAlt,
                            iconTint = mtx.positive,
                            title = stringResource(R.string.service_reset_default_title),
                            subtitle = stringResource(R.string.service_reset_default_sub),
                            badge = profile.serviceDefaultResetDid,
                            enabled = isConnected && !state.isBusyService,
                            testTag = "default_service_reset_row",
                            onClick = { showDefaultDialog = true },
                        )
                    }
                }
            }

            item {
                NoticeBanner(
                    text = if (isConnected) {
                        "Dash (714/794) security access (SID 27, DASH.dll key) runs automatically before F206 writes and F200 (2E F2 00 01) resets. F205 is read-only and increments by +1 after F200."
                    } else {
                        "Connect your OBDLink LX (or ELM327) to read F205/F206 and run confirmed F200/F206 resets with automatic Dash security unlock."
                    },
                    tone = BannerTone.POSITIVE,
                    icon = Icons.Rounded.Build,
                )
            }
        }
    }
}

@Composable
private fun ServiceMetricCard(
    title: String,
    did: String,
    value: String,
    unit: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    GroupedCard(modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                StatusBadge(
                    text = did,
                    containerColor = accent.copy(alpha = 0.14f),
                    contentColor = accent,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = value,
                    style = TelemetryValueStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun ServiceActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    badge: String,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconTint.copy(alpha = if (enabled) 0.14f else 0.08f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) iconTint else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = if (enabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                StatusBadge(
                    text = badge,
                    containerColor = LocalMtxColors.current.surfaceSecondary,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.45f),
        )
    }
}
