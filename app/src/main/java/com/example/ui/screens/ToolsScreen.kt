package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TireRepair
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.protocol.ConnectionState
import com.example.protocol.MtxProtocolSpec
import com.example.protocol.QuickshifterProcedure
import com.example.ui.MainUiState
import com.example.ui.components.BannerTone
import com.example.ui.components.GroupedCard
import com.example.ui.components.HairlineDivider
import com.example.ui.components.NoticeBanner
import com.example.ui.components.SectionLabel
import com.example.ui.components.StatusBadge
import com.example.ui.theme.CodeTextStyle
import com.example.ui.theme.LocalMtxColors

@Composable
fun ToolsScreen(
    state: MainUiState,
    onReadTpms: () -> Unit,
    onRunTpmsLearn: (Boolean) -> Unit,
    onIdentifyModules: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mtx = LocalMtxColors.current
    val isConnected = state.connectionState is ConnectionState.Connected
    var pendingLearnIsFront by remember { mutableStateOf<Boolean?>(null) }
    var expandedQsId by remember { mutableStateOf<String?>(MtxProtocolSpec.quickshifterProcedures.first().id) }

    pendingLearnIsFront?.let { isFront ->
        val label = if (isFront) "Front" else "Rear"
        val rid = if (isFront) state.protocolProfile.tpmsFrontLearnRid else state.protocolProfile.tpmsRearLearnRid
        AlertDialog(
            onDismissRequest = { pendingLearnIsFront = null },
            containerColor = MaterialTheme.colorScheme.surface,
            icon = {
                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = mtx.warning)
            },
            title = { Text("Run Untested $label TPMS Learn?") },
            text = {
                Text(
                    "Executes exact dealer-tool sequence on Dash (714) using TPMS security key (${state.protocolProfile.tpmsKeyConstHex}) " +
                        "and RoutineControl 31 01 $rid 00, then polls 31 03 $rid. This procedure is untested on a real CFMoto 1000 MT-X — continue only at your own risk.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingLearnIsFront = null
                        onRunTpmsLearn(isFront)
                    },
                    modifier = Modifier.testTag("confirm_tpms_learn_button"),
                ) {
                    Text("Run Anyway", color = mtx.warning)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingLearnIsFront = null }) {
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
                        text = stringResource(R.string.tools_title),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "TPMS sensors, quickshifter routines, and CF900-2H bus scan",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (state.connectionState is ConnectionState.Connecting) {
                item {
                    NoticeBanner(
                        text = "Reconnecting to ${state.connectionState.deviceName}…",
                        tone = BannerTone.INFO,
                    )
                }
            }

            // TPMS Section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel("TPMS • Dash 714 / 794 (DID 0802)")
                    NoticeBanner(
                        text = "OBDLink LX (STN chipset) is confirmed working for 22 08 02. Standard ELM327 adapters often fail on multi-frame TPMS reads/writes.",
                        tone = BannerTone.INFO,
                        icon = Icons.Rounded.TireRepair,
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TpmsSensorCard(
                            label = stringResource(R.string.tpms_front),
                            idHex = state.tpmsReading.frontIdHex,
                            modifier = Modifier.weight(1f),
                        )
                        TpmsSensorCard(
                            label = stringResource(R.string.tpms_rear),
                            idHex = state.tpmsReading.rearIdHex,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    state.tpmsReading.learnStatusRawHex?.let { hex ->
                        Text(
                            text = "Learn status (22 06 00): 0x$hex",
                            style = CodeTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }

                    state.tpmsReading.lastMessage?.let { msg ->
                        NoticeBanner(
                            text = msg,
                            tone = if (state.tpmsReading.lastIsError) BannerTone.WARNING else BannerTone.POSITIVE,
                        )
                    }

                    Button(
                        onClick = onReadTpms,
                        enabled = !state.isBusyTpms,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("read_tpms_button"),
                    ) {
                        if (state.isBusyTpms) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(Icons.Rounded.Sensors, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Read Sensor IDs (22 08 02)")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { pendingLearnIsFront = true },
                            enabled = !state.isBusyTpms,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("tpms_learn_front_button"),
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = mtx.warning, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Learn Front (5390)", color = mtx.warning)
                        }
                        OutlinedButton(
                            onClick = { pendingLearnIsFront = false },
                            enabled = !state.isBusyTpms,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("tpms_learn_rear_button"),
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = mtx.warning, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Learn Rear (5391)", color = mtx.warning)
                        }
                    }

                    Text(
                        text = stringResource(R.string.tpms_learn_warning),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }

            // ECU Module Identify Sweep (confirmed working in repo)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel("Module Discovery (22 CF 00)")
                    GroupedCard {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = onIdentifyModules,
                                enabled = isConnected && !state.isBusyIdentify,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("identify_modules_button"),
                            ) {
                                if (state.isBusyIdentify) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Identify 6 CF900-2H Modules")
                                }
                            }
                            if (state.moduleScanResults.isNotEmpty()) {
                                HairlineDivider(insetStart = 0)
                                state.moduleScanResults.forEach { res ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(if (res.present) mtx.positive else MaterialTheme.colorScheme.onSurfaceVariant),
                                            )
                                            Text(
                                                text = "${res.target.label} (${res.txId}/${res.rxId})",
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            )
                                        }
                                        Text(
                                            text = res.statusText,
                                            style = CodeTextStyle,
                                            color = if (res.present) mtx.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Quickshifter Calibration Section (3 disabled procedures with exact dealer-tool steps)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel(stringResource(R.string.qs_title))
                    NoticeBanner(
                        text = "Disabled — Exact routines are known from ActiaDiag.db XML, but Engine ECU security access (MSE8.0_ECU.dll) is not yet solved and procedures are untested on a real bike.",
                        tone = BannerTone.WARNING,
                        icon = Icons.Rounded.Lock,
                    )

                    MtxProtocolSpec.quickshifterProcedures.forEach { proc ->
                        QuickshifterCard(
                            procedure = proc,
                            expanded = expandedQsId == proc.id,
                            onToggle = {
                                expandedQsId = if (expandedQsId == proc.id) null else proc.id
                            },
                        )
                    }
                }
            }

            // About link
            item {
                Column {
                    SectionLabel("Info")
                    GroupedCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenSettings)
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("tools_open_settings_row"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "About",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "App version and GitHub source link",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun TpmsSensorCard(
    label: String,
    idHex: String?,
    modifier: Modifier = Modifier,
) {
    GroupedCard(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = idHex ?: "—",
                style = CodeTextStyle.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (idHex != null) "4-byte ID (hex)" else "Not read yet",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun QuickshifterCard(
    procedure: QuickshifterProcedure,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val mtx = LocalMtxColors.current
    GroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(16.dp)
                .testTag("qs_card_${procedure.id}"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    StatusBadge(
                        text = "Disabled • MSE8.0_ECU.dll Pending",
                        containerColor = mtx.surfaceSecondary,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = procedure.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = procedure.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HairlineDivider(insetStart = 0)
                    Text(
                        text = procedure.commandHint,
                        style = CodeTextStyle,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text("Preconditions (via 22<DID>)", style = MaterialTheme.typography.labelLarge)
                    procedure.preconditions.forEach { item ->
                        Text("• $item", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Procedure steps", style = MaterialTheme.typography.labelLarge)
                    procedure.steps.forEachIndexed { idx, step ->
                        Text("${idx + 1}. $step", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick = {},
                        enabled = false,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("qs_disabled_button_${procedure.id}"),
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Disabled — Engine Security Unsolved")
                    }
                }
            }
        }
    }
}
