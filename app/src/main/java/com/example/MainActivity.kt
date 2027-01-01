package com.example

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.HomeRepairService
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.HomeRepairService
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AppTab
import com.example.ui.MainViewModel
import com.example.ui.components.AdapterPickerSheet
import com.example.ui.screens.FaultsScreen
import com.example.ui.screens.LiveScreen
import com.example.ui.screens.ServiceScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.MtxDiagTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MtxDiagTheme {
                MtxDiagApp()
            }
        }
    }
}

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
)

private val destinations = listOf(
    NavDestination(AppTab.LIVE, R.string.tab_live, Icons.Rounded.Speed, Icons.Outlined.Speed, "nav_live"),
    NavDestination(AppTab.FAULTS, R.string.tab_faults, Icons.Rounded.WarningAmber, Icons.Outlined.WarningAmber, "nav_faults"),
    NavDestination(AppTab.SERVICE, R.string.tab_service, Icons.Rounded.HomeRepairService, Icons.Outlined.HomeRepairService, "nav_service"),
    NavDestination(AppTab.TOOLS, R.string.tab_tools, Icons.Rounded.Build, Icons.Outlined.Build, "nav_tools"),
)

@Composable
private fun MtxDiagApp(viewModel: MainViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.refreshBluetoothState()
    }

    if (state.showAdapterSheet) {
        AdapterPickerSheet(
            hasPermissions = state.hasBtPermissions,
            isBtEnabled = state.isBtEnabled,
            pairedAdapters = state.pairedAdapters,
            onDismiss = { viewModel.openAdapterSheet(false) },
            onRefresh = { viewModel.refreshBluetoothState() },
            onRequestPermission = {
                val perms = viewModel.requiredBtPermissions()
                if (perms.isNotEmpty()) permissionLauncher.launch(perms)
            },
            onOpenBluetoothSettings = {
                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            },
            onSelectAdapter = { adapter -> viewModel.connectToAdapter(adapter) },
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail && !state.showSettingsScreen) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                    ) {
                        destinations.forEach { dest ->
                            val selected = state.selectedTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.tag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail && !state.showSettingsScreen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        destinations.forEach { dest ->
                            val selected = state.selectedTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.tag),
                            )
                        }
                    }
                }

                val shareLog: () -> Unit = {
                    val file = viewModel.prepareShareableLogFile()
                    val shareIntent = if (file != null) {
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            file,
                        )
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "1000 MT-X Toolbox App Log")
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                    } else {
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "1000 MT-X Toolbox App Log")
                            putExtra(Intent.EXTRA_TEXT, viewModel.buildShareableLog())
                        }
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Send App Log"))
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    if (state.showSettingsScreen) {
                        SettingsScreen(
                            appRepoUrl = state.resolvedGithubRepoUrl,
                            canEditRepoUrl = BuildConfig.GITHUB_REPO_URL.isBlank(),
                            loggingEnabled = state.loggingEnabled,
                            logSizeBytes = state.logFileSizeBytes,
                            onBack = { viewModel.openSettings(false) },
                            onSaveRepoUrl = viewModel::saveAppGithubUrl,
                            onToggleLogging = viewModel::setLoggingEnabled,
                            onShareLog = shareLog,
                            onClearLog = viewModel::clearConsoleLog,
                        )
                    } else {
                        when (state.selectedTab) {
                            AppTab.LIVE -> LiveScreen(
                                state = state,
                                onConnectClick = { viewModel.openAdapterSheet(true) },
                                onDisconnectClick = viewModel::disconnect,
                                onTogglePolling = viewModel::toggleLivePolling,
                                onOpenSettings = { viewModel.openSettings(true) },
                                onShareLog = shareLog,
                            )
                            AppTab.FAULTS -> FaultsScreen(
                                state = state,
                                onSelectEcu = viewModel::selectDtcEcu,
                                onReadCodes = viewModel::readDtcs,
                                onClearCodes = viewModel::clearDtcs,
                            )
                            AppTab.SERVICE -> ServiceScreen(
                                state = state,
                                onReadStatus = viewModel::readServiceStatus,
                                onWriteCustomKm = viewModel::writeCustomServiceKm,
                                onResetDefault5000 = viewModel::resetServiceDefault5000,
                            )
                            AppTab.TOOLS -> ToolsScreen(
                                state = state,
                                onReadTpms = viewModel::readTpmsSensorIds,
                                onRunTpmsLearn = viewModel::runTpmsLearnRoutine,
                                onIdentifyModules = viewModel::identifyModules,
                                onTestEngineUnlock = viewModel::testEngineSecurityUnlock,
                                onReadEngineShifter = viewModel::readEngineShifterReadings,
                                onStartQsLearn = viewModel::startQuickshifterLearning,
                                onPollQsStep = viewModel::pollQuickshifterStep,
                                onFinishQsLearn = viewModel::finishQuickshifterLearning,
                                onStopQsLoop = viewModel::stopQuickshifterLoop,
                                onRunGearLearn = viewModel::runGearSelfLearning,
                                onClearLearned = viewModel::clearEngineLearnedValues,
                                onOpenSettings = { viewModel.openSettings(true) },
                            )
                        }
                    }
                }
            }
        }
    }
}
