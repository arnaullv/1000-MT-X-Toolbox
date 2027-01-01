package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.protocol.ConnectionState
import com.example.protocol.EcuTarget
import com.example.ui.MainUiState
import com.example.ui.components.BannerTone
import com.example.ui.components.GroupedCard
import com.example.ui.components.HairlineDivider
import com.example.ui.components.NoticeBanner
import com.example.ui.components.SegmentedControl
import com.example.ui.components.StatusBadge
import com.example.ui.theme.CodeTextStyle
import com.example.ui.theme.LocalMtxColors

@Composable
fun FaultsScreen(
    state: MainUiState,
    onSelectEcu: (EcuTarget) -> Unit,
    onReadCodes: () -> Unit,
    onClearCodes: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmClear by remember { mutableStateOf(false) }
    val ecuTargets = remember { listOf(EcuTarget.ENGINE, EcuTarget.DASHBOARD, EcuTarget.ABS) }
    val selectedIdx = ecuTargets.indexOf(state.selectedDtcEcu).coerceAtLeast(0)
    val isConnected = state.connectionState is ConnectionState.Connected
    val mtx = LocalMtxColors.current

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.faults_clear_title)) },
            text = { Text(stringResource(R.string.faults_clear_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        onClearCodes()
                    },
                    modifier = Modifier.testTag("confirm_clear_dtc_button"),
                ) {
                    Text(
                        text = stringResource(R.string.faults_clear),
                        color = mtx.danger,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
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
                        text = stringResource(R.string.faults_title),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.faults_subtitle),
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

            item {
                SegmentedControl(
                    items = ecuTargets.map { it.shortLabel },
                    selectedIndex = selectedIdx,
                    onSelected = { idx -> onSelectEcu(ecuTargets[idx]) },
                    testTagPrefix = "dtc_ecu_tab",
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onReadCodes,
                        enabled = !state.isBusyDtc,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("read_dtcs_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        if (state.isBusyDtc) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.faults_read))
                        }
                    }

                    OutlinedButton(
                        onClick = { confirmClear = true },
                        enabled = isConnected && !state.isBusyDtc,
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("clear_dtcs_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = mtx.danger),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.faults_clear))
                    }
                }
            }

            state.dtcMessage?.let { msg ->
                item {
                    NoticeBanner(
                        text = msg,
                        tone = if (state.dtcIsError) BannerTone.DANGER else BannerTone.POSITIVE,
                    )
                }
            }

            when {
                state.dtcs.isNotEmpty() -> {
                    item {
                        GroupedCard {
                            state.dtcs.forEachIndexed { index, dtc ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = if (dtc.isPending) mtx.warning else mtx.danger,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(20.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = dtc.code,
                                                style = CodeTextStyle.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            StatusBadge(
                                                text = if (dtc.isPending) {
                                                    stringResource(R.string.faults_pending_badge)
                                                } else {
                                                    stringResource(R.string.faults_active_badge)
                                                },
                                                containerColor = if (dtc.isPending) mtx.warningContainer else mtx.dangerContainer,
                                                contentColor = if (dtc.isPending) mtx.warning else mtx.danger,
                                            )
                                            dtc.rawStatusHex?.let {
                                                Text(
                                                    text = "0x$it",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = dtc.description,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (index < state.dtcs.lastIndex) {
                                    HairlineDivider(insetStart = 48)
                                }
                            }
                        }
                    }
                }

                state.lastDtcScanMs != null -> {
                    item {
                        GroupedCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp, horizontal = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = mtx.positive,
                                    modifier = Modifier.size(44.dp),
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = stringResource(R.string.faults_empty_clean),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.faults_empty_clean_sub),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }

                else -> {
                    item {
                        GroupedCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp, horizontal = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(38.dp),
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = if (isConnected) "Ready to Scan" else "No Scan Yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (isConnected) {
                                        "Tap Read Codes to query ${state.selectedDtcEcu.label}."
                                    } else {
                                        stringResource(R.string.faults_empty_disconnected)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
