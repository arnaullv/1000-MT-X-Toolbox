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
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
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
import com.example.protocol.EngineShifterState
import com.example.protocol.MtxProtocolSpec
import com.example.protocol.QuickshifterProcedure
import com.example.protocol.SwitchPosition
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
    onTestEngineUnlock: () -> Unit,
    onReadEngineShifter: () -> Unit,
    onStartQsLearn: () -> Unit,
    onPollQsStep: () -> Unit,
    onFinishQsLearn: () -> Unit,
    onStopQsLoop: () -> Unit,
    onRunGearLearn: () -> Unit,
    onClearLearned: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mtx = LocalMtxColors.current
    val isConnected = state.connectionState is ConnectionState.Connected
    var pendingLearnIsFront by remember { mutableStateOf<Boolean?>(null) }
    var pendingEngineAction by remember { mutableStateOf<String?>(null) }
    var expandedQsId by remember { mutableStateOf<String?>(MtxProtocolSpec.quickshifterProcedures.first().id) }

    pendingLearnIsFront?.let { isFront ->
        val label = if (isFront) stringResource(R.string.tpms_front) else stringResource(R.string.tpms_rear)
        val rid = if (isFront) state.protocolProfile.tpmsFrontLearnRid else state.protocolProfile.tpmsRearLearnRid
        AlertDialog(
            onDismissRequest = { pendingLearnIsFront = null },
            containerColor = MaterialTheme.colorScheme.surface,
            icon = {
                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = mtx.warning)
            },
            title = { Text(stringResource(R.string.tpms_learn_confirm_title_wheel, label)) },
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
                    Text(stringResource(R.string.tpms_run_anyway), color = mtx.warning)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingLearnIsFront = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    pendingEngineAction?.let { action ->
        val (titleText, bodyText, confirmLambda) = when (action) {
            "qs_start" -> Triple(
                stringResource(R.string.qs_confirm_start_title),
                stringResource(R.string.qs_confirm_start_body, state.protocolProfile.engineKeyConstHex),
                onStartQsLearn,
            )
            "gear_learn" -> Triple(
                stringResource(R.string.qs_confirm_gear_title),
                stringResource(R.string.qs_confirm_gear_body, state.protocolProfile.engineKeyConstHex),
                onRunGearLearn,
            )
            "clear_qs" -> Triple(
                stringResource(R.string.qs_confirm_clear_qs_title),
                stringResource(R.string.qs_confirm_clear_qs_body),
                { onClearLearned(true) },
            )
            else -> Triple(
                stringResource(R.string.qs_confirm_clear_gear_title),
                stringResource(R.string.qs_confirm_clear_gear_body),
                { onClearLearned(false) },
            )
        }
        AlertDialog(
            onDismissRequest = { pendingEngineAction = null },
            containerColor = MaterialTheme.colorScheme.surface,
            icon = {
                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = mtx.warning)
            },
            title = { Text(titleText) },
            text = { Text(bodyText) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingEngineAction = null
                        confirmLambda()
                    },
                    modifier = Modifier.testTag("confirm_engine_action_button"),
                ) {
                    Text(stringResource(R.string.tpms_run_anyway), color = mtx.warning)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingEngineAction = null }) {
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
                        text = stringResource(R.string.tools_subtitle),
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

            // TPMS Section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel("TPMS • Dash 714 / 794 (DID 0802)")
                    NoticeBanner(
                        text = stringResource(R.string.tpms_obdlink_note),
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
                            text = stringResource(R.string.tpms_learn_status_fmt, hex),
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
                            Text(stringResource(R.string.tpms_read_ids_cmd))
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
                            Text(stringResource(R.string.tpms_learn_front_cmd), color = mtx.warning)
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
                            Text(stringResource(R.string.tpms_learn_rear_cmd), color = mtx.warning)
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
                                    Text(stringResource(R.string.modules_identify_btn))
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

            // Engine ECU Shifter Readings & Unlocked Quickshifter Routines
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel(stringResource(R.string.qs_title))
                    NoticeBanner(
                        text = stringResource(R.string.qs_unlocked_banner, state.protocolProfile.engineKeyConstHex),
                        tone = BannerTone.POSITIVE,
                        icon = Icons.Rounded.LockOpen,
                    )

                    EngineShifterReadingsCard(
                        shifter = state.engineShifter,
                        isConnected = isConnected,
                        onReadShifter = onReadEngineShifter,
                        onTestUnlock = onTestEngineUnlock,
                    )

                    if (state.engineShifter.isQsLoopActive) {
                        GuidedQsSequenceCard(
                            shifter = state.engineShifter,
                            onPollStep = onPollQsStep,
                            onFinish = onFinishQsLearn,
                            onStop = onStopQsLoop,
                        )
                    }

                    MtxProtocolSpec.quickshifterProcedures.forEach { proc ->
                        QuickshifterCard(
                            procedure = proc,
                            isBusy = state.engineShifter.isBusy,
                            isConnected = isConnected,
                            expanded = expandedQsId == proc.id,
                            onToggle = {
                                expandedQsId = if (expandedQsId == proc.id) null else proc.id
                            },
                            onRunAction = { actionKey -> pendingEngineAction = actionKey },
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
                                    text = stringResource(R.string.settings_title),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.about_row_subtitle),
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
private fun EngineShifterReadingsCard(
    shifter: EngineShifterState,
    isConnected: Boolean,
    onReadShifter: () -> Unit,
    onTestUnlock: () -> Unit,
) {
    val mtx = LocalMtxColors.current
    fun switchText(pos: SwitchPosition): String = when (pos) {
        SwitchPosition.ACTIVE -> "ON (1)"
        SwitchPosition.INACTIVE -> "OFF (0)"
        SwitchPosition.UNKNOWN -> "—"
    }

    GroupedCard {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.qs_readings_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val badge = when (shifter.unlockConfirmed) {
                    true -> Triple(stringResource(R.string.qs_unlock_ok_badge), mtx.positiveContainer, mtx.positive)
                    false -> Triple(stringResource(R.string.qs_unlock_fail_badge), mtx.warningContainer, mtx.warning)
                    null -> Triple(stringResource(R.string.qs_unlock_ready_badge), mtx.surfaceSecondary, MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusBadge(text = badge.first, containerColor = badge.second, contentColor = badge.third)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CompactReadingItem("Shifter V (0321)", shifter.shifterVoltageV?.let { String.format("%.3f V", it) } ?: "—", Modifier.weight(1f))
                CompactReadingItem("Gear (0132)", shifter.engagedGear ?: "—", Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CompactReadingItem("Battery (010A)", shifter.batteryVoltageV?.let { String.format("%.1f V", it) } ?: "—", Modifier.weight(1f))
                CompactReadingItem("RPM (0104)", shifter.rpm?.toString() ?: "—", Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CompactReadingItem("Clutch (0190)", switchText(shifter.clutchSwitch0190), Modifier.weight(1f))
                CompactReadingItem("Clutch Alt (0238)", switchText(shifter.clutchSwitch0238), Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CompactReadingItem("Sidestand (0237)", switchText(shifter.sidestandSwitch), Modifier.weight(1f))
                CompactReadingItem("Dev Angle (0231)", shifter.gearDevAngleDeg?.let { String.format("%.2f°", it) } ?: "—", Modifier.weight(1f))
            }

            HairlineDivider(insetStart = 0)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactReadingItem("0253", shifter.qsStep0253Hex?.let { "0x$it" } ?: "—", Modifier.weight(1f))
                CompactReadingItem("0254", shifter.qsStep0254Hex?.let { "0x$it" } ?: "—", Modifier.weight(1f))
                CompactReadingItem("0240", shifter.qsResult0240Hex?.let { "0x$it" } ?: "—", Modifier.weight(1f))
                CompactReadingItem("0256", shifter.qsClear0256Hex?.let { "0x$it" } ?: "—", Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactReadingItem("Gear 0230", shifter.gearResult0230Hex?.let { "0x$it" } ?: "—", Modifier.weight(1f))
                CompactReadingItem("Clear 0232", shifter.gearClear0232Hex?.let { "0x$it" } ?: "—", Modifier.weight(1f))
            }

            shifter.lastMessage?.let { msg ->
                NoticeBanner(
                    text = msg,
                    tone = if (shifter.lastIsError) BannerTone.WARNING else BannerTone.POSITIVE,
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onReadShifter,
                    enabled = !shifter.isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("read_shifter_dids_button"),
                ) {
                    if (shifter.isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.qs_read_shifter_btn))
                    }
                }
                OutlinedButton(
                    onClick = onTestUnlock,
                    enabled = isConnected && !shifter.isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("test_engine_unlock_button"),
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.qs_test_unlock_btn))
                }
            }
        }
    }
}

@Composable
private fun CompactReadingItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = CodeTextStyle.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun GuidedQsSequenceCard(
    shifter: EngineShifterState,
    onPollStep: () -> Unit,
    onFinish: () -> Unit,
    onStop: () -> Unit,
) {
    val mtx = LocalMtxColors.current
    val seq = MtxProtocolSpec.QS_SHIFT_SEQUENCE
    val targetGear = seq.getOrElse(shifter.qsStepIndex) { "N" }

    GroupedCard {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.qs_loop_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                StatusBadge(
                    text = "Step ${shifter.qsStepIndex + 1}/${seq.size} • $targetGear",
                    containerColor = mtx.warningContainer,
                    contentColor = mtx.warning,
                )
            }
            Text(
                text = seq.joinToString(" → "),
                style = CodeTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(
                    R.string.qs_loop_live_fmt,
                    shifter.engagedGear ?: "—",
                    shifter.qsStep0253Hex ?: "—",
                    shifter.qsStep0254Hex ?: "—",
                ),
                style = CodeTextStyle,
                color = MaterialTheme.colorScheme.primary,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onPollStep,
                    enabled = !shifter.isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("qs_poll_step_button"),
                ) {
                    Text(stringResource(R.string.qs_poll_step_btn))
                }
                OutlinedButton(
                    onClick = onFinish,
                    enabled = !shifter.isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("qs_finish_check_button"),
                ) {
                    Text(stringResource(R.string.qs_check_0240_btn))
                }
            }
            TextButton(
                onClick = onStop,
                modifier = Modifier
                    .align(Alignment.End)
                    .testTag("qs_stop_loop_button"),
            ) {
                Text(stringResource(R.string.qs_close_loop))
            }
        }
    }
}

@Composable
private fun QuickshifterCard(
    procedure: QuickshifterProcedure,
    isBusy: Boolean,
    isConnected: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onRunAction: (String) -> Unit,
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
                        text = stringResource(R.string.qs_badge_ready_untested),
                        containerColor = mtx.warningContainer,
                        contentColor = mtx.warning,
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
                    Text(stringResource(R.string.qs_preconditions), style = MaterialTheme.typography.labelLarge)
                    procedure.preconditions.forEach { item ->
                        Text("• $item", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(stringResource(R.string.qs_steps), style = MaterialTheme.typography.labelLarge)
                    procedure.steps.forEachIndexed { idx, step ->
                        Text("${idx + 1}. $step", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    when (procedure.id) {
                        "qs_self_learning" -> {
                            OutlinedButton(
                                onClick = { onRunAction("qs_start") },
                                enabled = isConnected && !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("qs_run_self_learning_button"),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = mtx.warning, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.qs_start_ff04_btn), color = mtx.warning)
                            }
                        }
                        "gear_self_learning" -> {
                            OutlinedButton(
                                onClick = { onRunAction("gear_learn") },
                                enabled = isConnected && !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("qs_run_gear_learning_button"),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = mtx.warning, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.qs_start_ff02_btn), color = mtx.warning)
                            }
                        }
                        else -> {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = { onRunAction("clear_qs") },
                                    enabled = isConnected && !isBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("qs_clear_ff05_button"),
                                ) {
                                    Text(stringResource(R.string.qs_clear_ff05_btn), color = mtx.warning)
                                }
                                OutlinedButton(
                                    onClick = { onRunAction("clear_gear") },
                                    enabled = isConnected && !isBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("qs_clear_ff03_button"),
                                ) {
                                    Text(stringResource(R.string.qs_clear_ff03_btn), color = mtx.warning)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

