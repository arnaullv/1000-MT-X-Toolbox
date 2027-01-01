package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.protocol.LogDirection
import com.example.protocol.MtxProtocolProfile
import com.example.protocol.MtxProtocolSpec
import com.example.ui.MainUiState
import com.example.ui.components.BannerTone
import com.example.ui.components.GroupedCard
import com.example.ui.components.NoticeBanner
import com.example.ui.components.SectionLabel
import com.example.ui.components.SegmentedControl
import com.example.ui.theme.CodeTextStyle
import com.example.ui.theme.LocalMtxColors

@Composable
fun SettingsScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onSaveProfile: (MtxProtocolProfile) -> Unit,
    onResetProfile: () -> Unit,
    onSendRawCommand: (String) -> Unit,
    onClearConsole: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    var subTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Protocol", "Console", "About")

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 700.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_back_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            SegmentedControl(
                items = tabs,
                selectedIndex = subTab,
                onSelected = { subTab = it },
                testTagPrefix = "settings_tab",
            )

            when (subTab) {
                0 -> ProtocolEditorPane(
                    initial = state.protocolProfile,
                    onSave = onSaveProfile,
                    onReset = onResetProfile,
                )
                1 -> RawConsolePane(
                    state = state,
                    onSend = onSendRawCommand,
                    onClear = onClearConsole,
                )
                else -> AboutTransparencyPane()
            }
        }
    }
}

@Composable
private fun ProtocolEditorPane(
    initial: MtxProtocolProfile,
    onSave: (MtxProtocolProfile) -> Unit,
    onReset: () -> Unit,
) {
    var draft by remember(initial) { mutableStateOf(initial) }
    var savedToast by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            NoticeBanner(
                text = "Preloaded with exact verified CFMoto 1000 MT-X (CF900-2H / CF9002) CAN IDs, DIDs, and DASH/TPMS security constants from arnaullv/Cfmoto-MTX-1000-OBD.",
                tone = BannerTone.POSITIVE,
            )
        }

        if (savedToast) {
            item {
                NoticeBanner(text = "Protocol profile saved.", tone = BannerTone.INFO)
            }
        }

        item {
            SectionLabel("CF900-2H Module CAN IDs")
            GroupedCard {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PairHexField("Dash TX", draft.dashboardTxId, { draft = draft.copy(dashboardTxId = it) }, "Dash RX", draft.dashboardRxId, { draft = draft.copy(dashboardRxId = it) })
                    PairHexField("Engine TX", draft.engineTxId, { draft = draft.copy(engineTxId = it) }, "Engine RX", draft.engineRxId, { draft = draft.copy(engineRxId = it) })
                    PairHexField("ABS TX", draft.absTxId, { draft = draft.copy(absTxId = it) }, "ABS RX", draft.absRxId, { draft = draft.copy(absRxId = it) })
                    PairHexField("BCM TX", draft.bcmTxId, { draft = draft.copy(bcmTxId = it) }, "BCM RX", draft.bcmRxId, { draft = draft.copy(bcmRxId = it) })
                    PairHexField("T-Box TX", draft.tboxTxId, { draft = draft.copy(tboxTxId = it) }, "T-Box RX", draft.tboxRxId, { draft = draft.copy(tboxRxId = it) })
                    PairHexField("IMU TX", draft.imuTxId, { draft = draft.copy(imuTxId = it) }, "IMU RX", draft.imuRxId, { draft = draft.copy(imuRxId = it) })
                }
            }
        }

        item {
            SectionLabel("Security Access Constants (SID 27 Level 1)")
            GroupedCard {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PairHexField("DASH.dll Key", draft.dashKeyConstHex, { draft = draft.copy(dashKeyConstHex = it) }, "TPMS.dll Key", draft.tpmsKeyConstHex, { draft = draft.copy(tpmsKeyConstHex = it) })
                    Text(
                        text = "Engine ECU (MSE8.0_ECU.dll) and CAN ABS security algorithms are not solved yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            SectionLabel("Service & TPMS DIDs / RIDs")
            GroupedCard {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PairHexField("Count (F205)", draft.serviceCountDid, { draft = draft.copy(serviceCountDid = it) }, "Next km (F206)", draft.serviceRemainingDid, { draft = draft.copy(serviceRemainingDid = it) })
                    PairHexField("Reset (F200)", draft.serviceDefaultResetDid, { draft = draft.copy(serviceDefaultResetDid = it) }, "TPMS IDs", draft.tpmsIdsDid, { draft = draft.copy(tpmsIdsDid = it) })
                    PairHexField("TPMS Front RID", draft.tpmsFrontLearnRid, { draft = draft.copy(tpmsFrontLearnRid = it) }, "TPMS Rear RID", draft.tpmsRearLearnRid, { draft = draft.copy(tpmsRearLearnRid = it) })
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("F200 Uses RoutineControl (31 01)", style = MaterialTheme.typography.titleMedium)
                            Text("Keep OFF for confirmed 2E F2 00 01 write", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = draft.serviceDefaultUsesRoutine,
                            onCheckedChange = { draft = draft.copy(serviceDefaultUsesRoutine = it) },
                        )
                    }
                }
            }
        }

        item {
            SectionLabel("Engine Live DIDs")
            GroupedCard {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PairHexField("Gear DID", draft.gearDid, { draft = draft.copy(gearDid = it) }, "Shifter V DID", draft.shifterVoltageDid, { draft = draft.copy(shifterVoltageDid = it) })
                    PairHexField("Clutch DID", draft.clutchSwitchDid, { draft = draft.copy(clutchSwitchDid = it) }, "Sidestand DID", draft.sidestandSwitchDid, { draft = draft.copy(sidestandSwitchDid = it) })
                    OutlinedTextField(
                        value = draft.oilPressureDid,
                        onValueChange = { draft = draft.copy(oilPressureDid = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(6)) },
                        label = { Text("Oil Pressure DID (optional — not in repo)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        onSave(draft)
                        savedToast = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_protocol_button"),
                ) {
                    Text(stringResource(R.string.save))
                }
                OutlinedButton(
                    onClick = {
                        onReset()
                        savedToast = false
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("reset_protocol_button"),
                ) {
                    Text(stringResource(R.string.reset_defaults))
                }
            }
        }
    }
}

@Composable
private fun PairHexField(
    labelA: String,
    valueA: String,
    onValueA: (String) -> Unit,
    labelB: String,
    valueB: String,
    onValueB: (String) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = valueA,
            onValueChange = { onValueA(it.uppercase().filter { c -> c.isLetterOrDigit() }.take(8)) },
            label = { Text(labelA) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = valueB,
            onValueChange = { onValueB(it.uppercase().filter { c -> c.isLetterOrDigit() }.take(8)) },
            label = { Text(labelB) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun RawConsolePane(
    state: MainUiState,
    onSend: (String) -> Unit,
    onClear: () -> Unit,
) {
    var cmd by remember { mutableStateOf("") }
    val mtx = LocalMtxColors.current

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("ATI", "ATRV", "220802", "22F205", "22F206", "220132", "220321", "22CF00", "1003").forEach { quick ->
                FilterChip(
                    selected = false,
                    onClick = { onSend(quick) },
                    label = { Text(quick, style = CodeTextStyle) },
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = cmd,
                onValueChange = { cmd = it.uppercase() },
                placeholder = { Text("e.g. 220802") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("raw_console_input"),
            )
            Button(
                onClick = {
                    if (cmd.isNotBlank()) {
                        onSend(cmd)
                        cmd = ""
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("raw_console_send_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = stringResource(R.string.send), modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = onClear,
                modifier = Modifier.testTag("raw_console_clear_button"),
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.clear_log))
            }
        }

        GroupedCard(modifier = Modifier.weight(1f)) {
            if (state.consoleLogs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Adapter TX/RX frames will appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    reverseLayout = true,
                ) {
                    items(state.consoleLogs.reversed(), key = { it.id }) { entry ->
                        val color = when (entry.direction) {
                            LogDirection.TX -> MaterialTheme.colorScheme.primary
                            LogDirection.RX -> mtx.positive
                            LogDirection.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
                            LogDirection.ERROR -> mtx.danger
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(mtx.surfaceSecondary.copy(alpha = 0.6f))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = entry.direction.name,
                                style = CodeTextStyle.copy(fontWeight = FontWeight.SemiBold),
                                color = color,
                            )
                            Text(
                                text = entry.text,
                                style = CodeTextStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = entry.timestamp,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutTransparencyPane() {
    val context = LocalContext.current
    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            GroupedCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Open Source & Protocol Data", style = MaterialTheme.typography.titleLarge)
                    }
                    Text(
                        text = "Integrated directly with confirmed CFMoto 1000 MT-X (CF900-2H / CF9002) data from arnaullv/Cfmoto-MTX-1000-OBD:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "• Modules: Dash 714/794, Engine 7E0/7E8, ABS 7E1/7E9, BCM 715/795, T-Box 717/797, IMU 7D4/7DC\n" +
                            "• Security Access (SID 27): DASH (34662E8D), TPMS (593E8824), MCU (5A1C3368), T-Box (2E4863B9)\n" +
                            "• Service: F205 (count, RO), F206 (km, RW), F200 (2E F2 00 01 → 5000 km)\n" +
                            "• TPMS: 22 08 02 / 22 06 00, Learn RIDs 5390 (front) / 5391 (rear)\n" +
                            "• Live DIDs: Gear 0132, Shifter V 0321, Battery 010A, RPM 0104, Clutch 0190, Stand 0237",
                        style = CodeTextStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    OutlinedButton(
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(MtxProtocolSpec.SOURCE_REPO_URL)))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open arnaullv/Cfmoto-MTX-1000-OBD")
                    }
                }
            }
        }
        item {
            NoticeBanner(
                text = "Engine ECU security (MSE8.0_ECU.dll) and CAN ABS security remain unsolved, so quickshifter & gear calibration routines stay safely disabled.",
                tone = BannerTone.WARNING,
            )
        }
    }
}
