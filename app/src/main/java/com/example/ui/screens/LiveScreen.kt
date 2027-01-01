package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OilBarrel
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.protocol.ConnectionState
import com.example.protocol.SwitchPosition
import com.example.ui.MainUiState
import com.example.ui.components.BannerTone
import com.example.ui.components.GroupedCard
import com.example.ui.components.NoticeBanner
import com.example.ui.components.SectionLabel
import com.example.ui.theme.HeroAccentCyan
import com.example.ui.theme.HeroBackdrop
import com.example.ui.theme.HeroTextPrimary
import com.example.ui.theme.HeroTextSecondary
import com.example.ui.theme.LocalMtxColors
import com.example.ui.theme.TelemetryValueStyle
import java.util.Locale

@Composable
fun LiveScreen(
    state: MainUiState,
    onConnectClick: () -> Unit,
    onDisconnectClick: () -> Unit,
    onTogglePolling: () -> Unit,
    onOpenSettings: () -> Unit,
    onShareLog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showExtraPids by remember { mutableStateOf(false) }
    val telemetry = state.telemetry
    val isConnected = state.connectionState is ConnectionState.Connected

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 700.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Apple-style clean header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = stringResource(R.string.vin_label, state.vin ?: "-"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("header_vin_text"),
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("open_settings_button"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.settings_title),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            // Studio Hero Vehicle Card
            item {
                HeroVehicleCard(
                    connectionState = state.connectionState,
                    isPolling = state.isLivePolling,
                    batteryVoltage = telemetry.batteryVoltage,
                    onConnectClick = onConnectClick,
                    onDisconnectClick = onDisconnectClick,
                    onTogglePolling = onTogglePolling,
                )
            }

            if (state.connectionState is ConnectionState.Error) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        NoticeBanner(
                            text = state.connectionState.message,
                            tone = BannerTone.DANGER,
                        )
                        OutlinedButton(
                            onClick = onShareLog,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("share_bt_log_button"),
                        ) {
                            Text(stringResource(R.string.send_app_log))
                        }
                    }
                }
            } else if (!isConnected) {
                item {
                    NoticeBanner(
                        text = stringResource(R.string.live_status_hint),
                        tone = BannerTone.INFO,
                        icon = Icons.Rounded.Bluetooth,
                    )
                }
            }

            // Core Engine & Drivetrain Grid
            item {
                Column {
                    SectionLabel(stringResource(R.string.live_section_core))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TelemetryCard(
                                title = stringResource(R.string.metric_rpm),
                                value = telemetry.rpm?.let { "%,d".format(Locale.US, it) } ?: "—",
                                unit = "rpm",
                                icon = Icons.Rounded.Speed,
                                accent = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            TelemetryCard(
                                title = stringResource(R.string.metric_speed),
                                value = telemetry.speedKmh?.toString() ?: "—",
                                unit = "km/h",
                                icon = Icons.Rounded.TwoWheeler,
                                accent = Color(0xFF5856D6),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TelemetryCard(
                                title = stringResource(R.string.metric_gear),
                                value = telemetry.gear ?: "—",
                                unit = "DID 0132",
                                icon = Icons.Rounded.Bolt,
                                accent = Color(0xFF0A84FF),
                                modifier = Modifier.weight(1f),
                            )
                            TelemetryCard(
                                title = stringResource(R.string.metric_battery),
                                value = telemetry.batteryVoltage?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                                unit = "V",
                                icon = Icons.Rounded.BatteryChargingFull,
                                accent = LocalMtxColors.current.positive,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TelemetryCard(
                                title = stringResource(R.string.metric_throttle),
                                value = telemetry.throttlePercent?.let { String.format(Locale.US, "%.0f", it) } ?: "—",
                                unit = "%",
                                icon = Icons.Rounded.Speed,
                                accent = LocalMtxColors.current.warning,
                                modifier = Modifier.weight(1f),
                            )
                            TelemetryCard(
                                title = stringResource(R.string.metric_oil_pressure),
                                value = telemetry.oilPressureBar?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                                unit = if (state.protocolProfile.oilPressureDid.isBlank()) "DID unset" else "bar",
                                icon = Icons.Rounded.OilBarrel,
                                accent = Color(0xFFAF52DE),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Switches
            item {
                Column {
                    SectionLabel(stringResource(R.string.live_section_switches))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SwitchStatusCard(
                            title = stringResource(R.string.metric_clutch_lever),
                            position = telemetry.clutchSwitch,
                            activeLabel = stringResource(R.string.metric_clutch_active),
                            inactiveLabel = stringResource(R.string.metric_clutch_inactive),
                            isConfigured = state.protocolProfile.clutchSwitchDid.isNotBlank(),
                            modifier = Modifier.weight(1f),
                        )
                        SwitchStatusCard(
                            title = stringResource(R.string.metric_sidestand),
                            position = telemetry.sidestandSwitch,
                            activeLabel = stringResource(R.string.metric_sidestand_active),
                            inactiveLabel = stringResource(R.string.metric_sidestand_inactive),
                            isConfigured = state.protocolProfile.sidestandSwitchDid.isNotBlank(),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Temperatures & O2 Sensors
            item {
                Column {
                    SectionLabel(stringResource(R.string.live_section_sensors))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TelemetryCard(
                                title = stringResource(R.string.metric_coolant),
                                value = telemetry.coolantTempC?.toString() ?: "—",
                                unit = "°C",
                                icon = Icons.Rounded.DeviceThermostat,
                                accent = Color(0xFFFF3B30),
                                modifier = Modifier.weight(1f),
                            )
                            TelemetryCard(
                                title = stringResource(R.string.metric_intake),
                                value = telemetry.intakeAirTempC?.toString() ?: "—",
                                unit = "°C",
                                icon = Icons.Rounded.DeviceThermostat,
                                accent = Color(0xFF32ADE6),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TelemetryCard(
                                title = stringResource(R.string.metric_o2_1),
                                value = telemetry.o2Sensor1V?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                                unit = "V",
                                icon = Icons.Rounded.Bolt,
                                accent = Color(0xFF00C7BE),
                                modifier = Modifier.weight(1f),
                            )
                            TelemetryCard(
                                title = stringResource(R.string.metric_o2_2),
                                value = telemetry.o2Sensor2V?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                                unit = "V",
                                icon = Icons.Rounded.Bolt,
                                accent = Color(0xFF00C7BE),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Expandable Additional PIDs
            item {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showExtraPids = !showExtraPids }
                            .padding(horizontal = 4.dp, vertical = 12.dp)
                            .testTag("toggle_extra_pids_row"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.live_section_extra).uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                        Icon(
                            imageVector = if (showExtraPids) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (showExtraPids) stringResource(R.string.show_less) else stringResource(R.string.show_more),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    }
                    AnimatedVisibility(visible = showExtraPids) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                TelemetryCard(
                                    title = stringResource(R.string.metric_engine_load),
                                    value = telemetry.engineLoadPercent?.let { String.format(Locale.US, "%.0f", it) } ?: "—",
                                    unit = "%",
                                    icon = Icons.Rounded.Speed,
                                    accent = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f),
                                )
                                TelemetryCard(
                                    title = stringResource(R.string.metric_map_pressure),
                                    value = telemetry.mapKpa?.toString() ?: "—",
                                    unit = "kPa",
                                    icon = Icons.Rounded.OilBarrel,
                                    accent = Color(0xFF5856D6),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                TelemetryCard(
                                    title = stringResource(R.string.metric_timing_adv),
                                    value = telemetry.timingAdvanceDeg?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                                    unit = "°",
                                    icon = Icons.Rounded.Bolt,
                                    accent = LocalMtxColors.current.warning,
                                    modifier = Modifier.weight(1f),
                                )
                                TelemetryCard(
                                    title = stringResource(R.string.metric_ambient_temp),
                                    value = telemetry.ambientTempC?.toString() ?: "—",
                                    unit = "°C",
                                    icon = Icons.Rounded.DeviceThermostat,
                                    accent = Color(0xFF32ADE6),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                TelemetryCard(
                                    title = stringResource(R.string.metric_shifter_sensor),
                                    value = telemetry.shifterVoltageV?.let { String.format(Locale.US, "%.3f", it) } ?: "—",
                                    unit = "V (0321)",
                                    icon = Icons.Rounded.Bolt,
                                    accent = Color(0xFF00C7BE),
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun HeroVehicleCard(
    connectionState: ConnectionState,
    isPolling: Boolean,
    batteryVoltage: Double?,
    onConnectClick: () -> Unit,
    onDisconnectClick: () -> Unit,
    onTogglePolling: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_mtx_hero)
    } else {
        null
    }

    val isConnected = connectionState is ConnectionState.Connected
    val isConnecting = connectionState is ConnectionState.Connecting
    val dotColor = when (connectionState) {
        is ConnectionState.Connected -> Color(0xFF30D158)
        is ConnectionState.Connecting -> Color(0xFFFFD60A)
        is ConnectionState.Error -> Color(0xFFFF453A)
        ConnectionState.Disconnected -> Color(0xFF64748B)
    }
    val statusLine = when (connectionState) {
        is ConnectionState.Connected -> connectionState.deviceName
        is ConnectionState.Connecting -> "Connecting to ${connectionState.deviceName}…"
        is ConnectionState.Error -> "Connection Error"
        ConnectionState.Disconnected -> "Not Connected"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = HeroBackdrop,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9.8f)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF1A2942), HeroBackdrop),
                            radius = 650f,
                        )
                    ),
            ) {
                // Top-left status chip
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                    Text(
                        text = statusLine,
                        style = MaterialTheme.typography.labelMedium,
                        color = HeroTextPrimary,
                    )
                }

                AsyncImage(
                    model = R.drawable.img_mtx_hero,
                    contentDescription = stringResource(R.string.hero_image_desc),
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 14.dp, end = 14.dp, top = 34.dp, bottom = 6.dp),
                )
            }

            // Bottom action strip inside obsidian hero card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 14.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isConnected) {
                            connectionState.protocolName.take(28)
                        } else {
                            "OBDLink LX / ELM327"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = HeroTextSecondary,
                    )
                    Text(
                        text = batteryVoltage?.let { String.format(Locale.US, "%.1f V • CAN Bus", it) } ?: "Bluetooth SPP Ready",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = HeroTextPrimary,
                    )
                }

                when {
                    isConnecting -> {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .size(24.dp),
                            strokeWidth = 2.5.dp,
                            color = HeroAccentCyan,
                        )
                    }

                    isConnected -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onTogglePolling,
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("toggle_live_polling_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = HeroAccentCyan,
                                    contentColor = HeroBackdrop,
                                ),
                            ) {
                                Icon(
                                    imageVector = if (isPolling) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isPolling) {
                                        stringResource(R.string.live_polling_stop)
                                    } else {
                                        stringResource(R.string.live_polling_start)
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                            Surface(
                                onClick = onDisconnectClick,
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("disconnect_button"),
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.disconnect_short),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = HeroTextPrimary,
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        Button(
                            onClick = onConnectClick,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("connect_adapter_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HeroAccentCyan,
                                contentColor = HeroBackdrop,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bluetooth,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.connect),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryCard(
    title: String,
    value: String,
    unit: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val mtx = LocalMtxColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, mtx.hairline),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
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
private fun SwitchStatusCard(
    title: String,
    position: SwitchPosition,
    activeLabel: String,
    inactiveLabel: String,
    isConfigured: Boolean,
    modifier: Modifier = Modifier,
) {
    val mtx = LocalMtxColors.current
    val (label, dotColor, bgColor) = when (position) {
        SwitchPosition.ACTIVE -> Triple(activeLabel, mtx.warning, mtx.warningContainer)
        SwitchPosition.INACTIVE -> Triple(inactiveLabel, mtx.positive, mtx.positiveContainer)
        SwitchPosition.UNKNOWN -> Triple(
            if (isConfigured) "Waiting…" else "DID unset",
            MaterialTheme.colorScheme.onSurfaceVariant,
            mtx.surfaceSecondary,
        )
    }

    GroupedCard(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(bgColor)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (position == SwitchPosition.UNKNOWN) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        dotColor
                    },
                )
            }
        }
    }
}
