package com.example.telecom

import android.content.Context
import android.net.Uri
import android.telecom.DisconnectCause
import android.util.Log
import androidx.core.telecom.CallAttributesCompat
import androidx.core.telecom.CallControlScope
import androidx.core.telecom.CallEndpointCompat
import androidx.core.telecom.CallsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * Integrates VoIP calls with Android's Telecom subsystem via Jetpack Core-Telecom
 * so Bluetooth headsets, Android Auto, wearables, and system call audio routes
 * stay synchronized with the active SIP session.
 */
class TelecomCallBridge(context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val callsManager = CallsManager(context.applicationContext)

    private var registered = false
    private var activeCallControl: CallControlScope? = null
    private var activeCallJob: Job? = null

    fun ensureRegistered() {
        if (registered) return
        runCatching {
            callsManager.registerAppWithTelecom(CallsManager.CAPABILITY_BASELINE)
            registered = true
        }.onFailure { err ->
            Log.w(TAG, "Telecom app registration deferred: ${err.message}")
        }
    }

    fun startTelecomCall(
        displayName: String,
        sipAddress: String,
        isIncoming: Boolean,
        onAnswerFromSystem: suspend () -> Unit,
        onDisconnectFromSystem: suspend () -> Unit,
        onSetActiveFromSystem: suspend () -> Unit,
        onSetInactiveFromSystem: suspend () -> Unit,
        onEndpointsUpdated: (current: CallEndpointCompat?, available: List<CallEndpointCompat>) -> Unit = { _, _ -> }
    ) {
        ensureRegistered()
        activeCallJob?.cancel()
        activeCallControl = null

        val uri = runCatching { Uri.parse(sipAddress.ifBlank { "sip:unknown" }) }
            .getOrElse { Uri.parse("sip:unknown") }

        val attributes = CallAttributesCompat(
            displayName = displayName.ifBlank { "SIP Caller" },
            address = uri,
            direction = if (isIncoming) {
                CallAttributesCompat.DIRECTION_INCOMING
            } else {
                CallAttributesCompat.DIRECTION_OUTGOING
            },
            callType = CallAttributesCompat.CALL_TYPE_AUDIO_CALL,
            callCapabilities = CallAttributesCompat.SUPPORTS_SET_INACTIVE
        )

        activeCallJob = scope.launch {
            runCatching {
                callsManager.addCall(
                    callAttributes = attributes,
                    onAnswer = { _: Int -> onAnswerFromSystem() },
                    onDisconnect = { _: DisconnectCause -> onDisconnectFromSystem() },
                    onSetActive = { onSetActiveFromSystem() },
                    onSetInactive = { onSetInactiveFromSystem() }
                ) {
                    activeCallControl = this
                    var latestEndpoints: List<CallEndpointCompat> = emptyList()
                    var latestCurrent: CallEndpointCompat? = null

                    availableEndpoints.onEach { list ->
                        latestEndpoints = list
                        onEndpointsUpdated(latestCurrent, latestEndpoints)
                    }.launchIn(this)

                    currentCallEndpoint.onEach { current ->
                        latestCurrent = current
                        onEndpointsUpdated(latestCurrent, latestEndpoints)
                    }.launchIn(this)
                }
            }.onFailure { err ->
                Log.w(TAG, "Core-Telecom addCall fallback to direct audio: ${err.message}")
            }
        }
    }

    fun notifyAnswered() {
        val control = activeCallControl ?: return
        scope.launch {
            runCatching { control.answer(CallAttributesCompat.CALL_TYPE_AUDIO_CALL) }
        }
    }

    fun notifyActive() {
        val control = activeCallControl ?: return
        scope.launch {
            runCatching { control.setActive() }
        }
    }

    fun notifyInactive() {
        val control = activeCallControl ?: return
        scope.launch {
            runCatching { control.setInactive() }
        }
    }

    fun notifyDisconnected(reasonCode: Int = DisconnectCause.LOCAL) {
        val control = activeCallControl
        activeCallControl = null
        if (control != null) {
            scope.launch {
                runCatching { control.disconnect(DisconnectCause(reasonCode)) }
                activeCallJob?.cancel()
                activeCallJob = null
            }
        } else {
            activeCallJob?.cancel()
            activeCallJob = null
        }
    }

    companion object {
        private const val TAG = "TelecomCallBridge"
    }
}
