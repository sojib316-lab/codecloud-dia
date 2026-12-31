package bd.codecloud.dial

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow

data class SimCallUi(
    val active: Boolean = false,
    val incoming: Boolean = false,
    val connected: Boolean = false,
    val number: String = "",
    val startedAt: Long = 0L,
    val muted: Boolean = false,
    val speaker: Boolean = false,
    val onHold: Boolean = false
)

/** SIM calls inside this app via default-dialer role + InCallService. */
object SimCalls {
    val ui = MutableStateFlow(SimCallUi())
    var service: DialInCallService? = null
    var call: Call? = null

    fun isDefaultDialer(context: Context): Boolean {
        val tm = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
        return tm.defaultDialerPackage == context.packageName
    }

    fun requestDefaultDialer(context: Context) {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = context.getSystemService(Context.ROLE_SERVICE) as RoleManager
            if (rm.isRoleAvailable(RoleManager.ROLE_DIALER) && !rm.isRoleHeld(RoleManager.ROLE_DIALER)) {
                val intent = rm.createRequestRoleIntent(RoleManager.ROLE_DIALER)
                runCatching { context.startActivity(intent) }
                return
            }
        }
        runCatching {
            context.startActivity(
                Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER)
                    .putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, context.packageName)
            )
        }
    }

    /**
     * Place SIM call; UI stays in this app when we are the default dialer.
     * When [subscriptionId] is given (SIM1/SIM2 picked in the call sheet) the
     * matching call-capable phone account is attached so Android routes the
     * call through that SIM; if no handle matches, the system default SIM
     * is used instead of failing the call.
     */
    fun placeCall(context: Context, number: String, subscriptionId: Int? = null): Boolean {
        val clean = number.trim()
        if (clean.isEmpty()) return false
        val uri = Uri.fromParts("tel", clean, null)
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE)
            == PackageManager.PERMISSION_GRANTED
        ) {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            val extras = Bundle()
            if (subscriptionId != null) {
                val handle = runCatching {
                    tm.callCapablePhoneAccounts.firstOrNull { h ->
                        h.id == subscriptionId.toString() ||
                            h.id.endsWith("/$subscriptionId") ||
                            h.id.contains("subId=$subscriptionId")
                    }
                }.getOrNull()
                if (handle != null) {
                    extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, handle)
                    Diag.log("sim", "Routing call via subscription $subscriptionId (${handle.id})")
                } else {
                    Diag.log("sim", "No phone account matched subscription $subscriptionId; using default SIM")
                }
            }
            Diag.log("sim", "Placing SIM call to $clean")
            val placed = runCatching {
                tm.placeCall(uri, extras)
                true
            }.getOrDefault(false)
            if (placed) return true
            return runCatching {
                context.startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:$clean")))
                true
            }.getOrDefault(false)
        }
        return runCatching {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")))
            true
        }.getOrDefault(false)
    }

    fun answer() { runCatching { call?.answer(VideoProfile.STATE_AUDIO_ONLY) } }
    fun reject() { runCatching { call?.reject(false, null) } }
    fun hangup() {
        runCatching {
            val c = call ?: return
            if (c.state == Call.STATE_RINGING) c.reject(false, null) else c.disconnect()
        }
    }
    fun setMuted(muted: Boolean) { runCatching { service?.setMuted(muted) } }
    fun setSpeaker(on: Boolean) {
        runCatching {
            service?.setAudioRoute(
                if (on) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_EARPIECE
            )
        }
    }
    fun setHold(hold: Boolean) {
        runCatching { if (hold) call?.hold() else call?.unhold() }
    }
    fun dtmf(digit: Char) {
        runCatching {
            call?.playDtmfTone(digit)
            call?.stopDtmfTone()
        }
    }
}

class DialInCallService : InCallService() {

    private val callback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) = publish(call)
        override fun onDetailsChanged(call: Call, details: Call.Details) = publish(call)
    }

    override fun onCallAdded(call: Call) {
        Diag.log("sim", "Call added, state=${call.state}")
        SimCalls.service = this
        SimCalls.call = call
        call.registerCallback(callback)
        publish(call)
        // Bring our in-call UI to front
        runCatching {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }
    }

    override fun onCallRemoved(call: Call) {
        runCatching { call.unregisterCallback(callback) }
        if (SimCalls.call == call) SimCalls.call = null
        SimCalls.ui.value = SimCallUi()
    }

    override fun onCallAudioStateChanged(audioState: CallAudioState) {
        SimCalls.ui.value = SimCalls.ui.value.copy(
            muted = audioState.isMuted,
            speaker = audioState.route == CallAudioState.ROUTE_SPEAKER
        )
    }

    private fun publish(call: Call) {
        val number = call.details?.handle?.schemeSpecificPart ?: ""
        val prev = SimCalls.ui.value
        val connected = call.state == Call.STATE_ACTIVE || call.state == Call.STATE_HOLDING
        SimCalls.ui.value = SimCallUi(
            active = call.state != Call.STATE_DISCONNECTED && call.state != Call.STATE_DISCONNECTING,
            incoming = call.state == Call.STATE_RINGING,
            connected = connected,
            number = number.ifEmpty { prev.number },
            startedAt = when {
                connected && prev.startedAt == 0L -> System.currentTimeMillis()
                else -> prev.startedAt
            },
            muted = prev.muted,
            speaker = prev.speaker,
            onHold = call.state == Call.STATE_HOLDING
        )
    }
}
