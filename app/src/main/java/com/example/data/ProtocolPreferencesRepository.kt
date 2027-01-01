package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.protocol.MtxProtocolProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.mtxDataStore: DataStore<Preferences> by preferencesDataStore(name = "mtx_diag_prefs_v2")

class ProtocolPreferencesRepository(private val context: Context) {

    private object Keys {
        val LAST_ADAPTER_ADDRESS = stringPreferencesKey("last_adapter_address")
        val LAST_ADAPTER_NAME = stringPreferencesKey("last_adapter_name")
        val ENGINE_TX = stringPreferencesKey("engine_tx_id")
        val ENGINE_RX = stringPreferencesKey("engine_rx_id")
        val DASH_TX = stringPreferencesKey("dash_tx_id")
        val DASH_RX = stringPreferencesKey("dash_rx_id")
        val ABS_TX = stringPreferencesKey("abs_tx_id")
        val ABS_RX = stringPreferencesKey("abs_rx_id")
        val BCM_TX = stringPreferencesKey("bcm_tx_id")
        val BCM_RX = stringPreferencesKey("bcm_rx_id")
        val TBOX_TX = stringPreferencesKey("tbox_tx_id")
        val TBOX_RX = stringPreferencesKey("tbox_rx_id")
        val IMU_TX = stringPreferencesKey("imu_tx_id")
        val IMU_RX = stringPreferencesKey("imu_rx_id")
        val OBD_PROTO = stringPreferencesKey("obd_proto_cmd")
        val USE_EXT_SESSION = booleanPreferencesKey("use_extended_session")
        val SVC_COUNT_DID = stringPreferencesKey("svc_count_did")
        val SVC_REM_DID = stringPreferencesKey("svc_rem_did")
        val SVC_DEFAULT_DID = stringPreferencesKey("svc_default_did")
        val SVC_DEFAULT_ROUTINE = booleanPreferencesKey("svc_default_routine")
        val SVC_KM_WIDTH = intPreferencesKey("svc_km_byte_width")
        val GEAR_DID = stringPreferencesKey("gear_did")
        val SHIFTER_V_DID = stringPreferencesKey("shifter_v_did")
        val CLUTCH_DID = stringPreferencesKey("clutch_did")
        val SIDESTAND_DID = stringPreferencesKey("sidestand_did")
        val OIL_PRESSURE_DID = stringPreferencesKey("oil_pressure_did")
        val TPMS_IDS_DID = stringPreferencesKey("tpms_ids_did")
        val TPMS_STATUS_DID = stringPreferencesKey("tpms_status_did")
        val TPMS_FRONT_RID = stringPreferencesKey("tpms_front_rid")
        val TPMS_REAR_RID = stringPreferencesKey("tpms_rear_rid")
        val DASH_KEY_CONST = stringPreferencesKey("dash_key_const")
        val TPMS_KEY_CONST = stringPreferencesKey("tpms_key_const")
        val LOGGING_ENABLED = booleanPreferencesKey("logging_enabled")
        val APP_GITHUB_URL = stringPreferencesKey("app_github_url")
    }

    val protocolProfileFlow: Flow<MtxProtocolProfile> = context.mtxDataStore.data.map { p ->
        val d = MtxProtocolProfile()
        MtxProtocolProfile(
            engineTxId = p[Keys.ENGINE_TX] ?: d.engineTxId,
            engineRxId = p[Keys.ENGINE_RX] ?: d.engineRxId,
            dashboardTxId = p[Keys.DASH_TX] ?: d.dashboardTxId,
            dashboardRxId = p[Keys.DASH_RX] ?: d.dashboardRxId,
            absTxId = p[Keys.ABS_TX] ?: d.absTxId,
            absRxId = p[Keys.ABS_RX] ?: d.absRxId,
            bcmTxId = p[Keys.BCM_TX] ?: d.bcmTxId,
            bcmRxId = p[Keys.BCM_RX] ?: d.bcmRxId,
            tboxTxId = p[Keys.TBOX_TX] ?: d.tboxTxId,
            tboxRxId = p[Keys.TBOX_RX] ?: d.tboxRxId,
            imuTxId = p[Keys.IMU_TX] ?: d.imuTxId,
            imuRxId = p[Keys.IMU_RX] ?: d.imuRxId,
            obdProtocolCommand = p[Keys.OBD_PROTO] ?: d.obdProtocolCommand,
            useExtendedSession = p[Keys.USE_EXT_SESSION] ?: d.useExtendedSession,
            serviceCountDid = p[Keys.SVC_COUNT_DID] ?: d.serviceCountDid,
            serviceRemainingDid = p[Keys.SVC_REM_DID] ?: d.serviceRemainingDid,
            serviceDefaultResetDid = p[Keys.SVC_DEFAULT_DID] ?: d.serviceDefaultResetDid,
            serviceDefaultUsesRoutine = p[Keys.SVC_DEFAULT_ROUTINE] ?: d.serviceDefaultUsesRoutine,
            serviceKmByteWidth = p[Keys.SVC_KM_WIDTH] ?: d.serviceKmByteWidth,
            gearDid = p[Keys.GEAR_DID] ?: d.gearDid,
            shifterVoltageDid = p[Keys.SHIFTER_V_DID] ?: d.shifterVoltageDid,
            clutchSwitchDid = p[Keys.CLUTCH_DID] ?: d.clutchSwitchDid,
            sidestandSwitchDid = p[Keys.SIDESTAND_DID] ?: d.sidestandSwitchDid,
            oilPressureDid = p[Keys.OIL_PRESSURE_DID] ?: d.oilPressureDid,
            tpmsIdsDid = p[Keys.TPMS_IDS_DID] ?: d.tpmsIdsDid,
            tpmsStatusDid = p[Keys.TPMS_STATUS_DID] ?: d.tpmsStatusDid,
            tpmsFrontLearnRid = p[Keys.TPMS_FRONT_RID] ?: d.tpmsFrontLearnRid,
            tpmsRearLearnRid = p[Keys.TPMS_REAR_RID] ?: d.tpmsRearLearnRid,
            dashKeyConstHex = p[Keys.DASH_KEY_CONST] ?: d.dashKeyConstHex,
            tpmsKeyConstHex = p[Keys.TPMS_KEY_CONST] ?: d.tpmsKeyConstHex,
        )
    }

    val lastAdapterFlow: Flow<Pair<String, String>?> = context.mtxDataStore.data.map { p ->
        val addr = p[Keys.LAST_ADAPTER_ADDRESS]
        val name = p[Keys.LAST_ADAPTER_NAME]
        if (!addr.isNullOrBlank() && !name.isNullOrBlank()) name to addr else null
    }

    val loggingEnabledFlow: Flow<Boolean> = context.mtxDataStore.data.map { p ->
        p[Keys.LOGGING_ENABLED] ?: true
    }

    val appGithubUrlFlow: Flow<String> = context.mtxDataStore.data.map { p ->
        p[Keys.APP_GITHUB_URL].orEmpty()
    }

    suspend fun saveLastAdapter(name: String, address: String) {
        context.mtxDataStore.edit { p ->
            p[Keys.LAST_ADAPTER_NAME] = name
            p[Keys.LAST_ADAPTER_ADDRESS] = address
        }
    }

    suspend fun setLoggingEnabled(enabled: Boolean) {
        context.mtxDataStore.edit { p ->
            p[Keys.LOGGING_ENABLED] = enabled
        }
    }

    suspend fun saveAppGithubUrl(url: String) {
        context.mtxDataStore.edit { p ->
            p[Keys.APP_GITHUB_URL] = url.trim()
        }
    }

    suspend fun saveProfile(profile: MtxProtocolProfile) {
        context.mtxDataStore.edit { p ->
            p[Keys.ENGINE_TX] = profile.engineTxId.trim().uppercase()
            p[Keys.ENGINE_RX] = profile.engineRxId.trim().uppercase()
            p[Keys.DASH_TX] = profile.dashboardTxId.trim().uppercase()
            p[Keys.DASH_RX] = profile.dashboardRxId.trim().uppercase()
            p[Keys.ABS_TX] = profile.absTxId.trim().uppercase()
            p[Keys.ABS_RX] = profile.absRxId.trim().uppercase()
            p[Keys.BCM_TX] = profile.bcmTxId.trim().uppercase()
            p[Keys.BCM_RX] = profile.bcmRxId.trim().uppercase()
            p[Keys.TBOX_TX] = profile.tboxTxId.trim().uppercase()
            p[Keys.TBOX_RX] = profile.tboxRxId.trim().uppercase()
            p[Keys.IMU_TX] = profile.imuTxId.trim().uppercase()
            p[Keys.IMU_RX] = profile.imuRxId.trim().uppercase()
            p[Keys.OBD_PROTO] = profile.obdProtocolCommand.trim().uppercase()
            p[Keys.USE_EXT_SESSION] = profile.useExtendedSession
            p[Keys.SVC_COUNT_DID] = profile.serviceCountDid.trim().uppercase()
            p[Keys.SVC_REM_DID] = profile.serviceRemainingDid.trim().uppercase()
            p[Keys.SVC_DEFAULT_DID] = profile.serviceDefaultResetDid.trim().uppercase()
            p[Keys.SVC_DEFAULT_ROUTINE] = profile.serviceDefaultUsesRoutine
            p[Keys.SVC_KM_WIDTH] = if (profile.serviceKmByteWidth == 4) 4 else 2
            p[Keys.GEAR_DID] = profile.gearDid.trim().uppercase()
            p[Keys.SHIFTER_V_DID] = profile.shifterVoltageDid.trim().uppercase()
            p[Keys.CLUTCH_DID] = profile.clutchSwitchDid.trim().uppercase()
            p[Keys.SIDESTAND_DID] = profile.sidestandSwitchDid.trim().uppercase()
            p[Keys.OIL_PRESSURE_DID] = profile.oilPressureDid.trim().uppercase()
            p[Keys.TPMS_IDS_DID] = profile.tpmsIdsDid.trim().uppercase()
            p[Keys.TPMS_STATUS_DID] = profile.tpmsStatusDid.trim().uppercase()
            p[Keys.TPMS_FRONT_RID] = profile.tpmsFrontLearnRid.trim().uppercase()
            p[Keys.TPMS_REAR_RID] = profile.tpmsRearLearnRid.trim().uppercase()
            p[Keys.DASH_KEY_CONST] = profile.dashKeyConstHex.trim().uppercase()
            p[Keys.TPMS_KEY_CONST] = profile.tpmsKeyConstHex.trim().uppercase()
        }
    }
}
