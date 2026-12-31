package bd.codecloud.dial

import android.content.Context
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import org.linphone.core.Call
import org.linphone.core.Core
import org.linphone.core.CoreListenerStub
import org.linphone.core.Factory
import org.linphone.core.RegistrationState
import org.linphone.core.TransportType

enum class RegState { OFFLINE, REGISTERING, REGISTERED, FAILED }

data class CallUi(
    val active: Boolean = false,
    val incoming: Boolean = false,
    val connected: Boolean = false,
    val number: String = "",
    val startedAt: Long = 0L
)

object Sip {
    val regState = MutableStateFlow(RegState.OFFLINE)
    val regMessage = MutableStateFlow("")
    val callUi = MutableStateFlow(CallUi())
    var onCallEnded: ((number: String, incoming: Boolean, connected: Boolean, durationSec: Long) -> Unit)? = null
    private var lastIncoming = false
    private var lastConnectedAt = 0L

    private var core: Core? = null
    private val handler = Handler(Looper.getMainLooper())
    private var iterating = false

    private val listener = object : CoreListenerStub() {
        override fun onAccountRegistrationStateChanged(
            core: Core,
            account: org.linphone.core.Account,
            state: RegistrationState,
            message: String
        ) {
            regMessage.value = message
            regState.value = when (state) {
                RegistrationState.Ok -> RegState.REGISTERED
                RegistrationState.Progress, RegistrationState.Refreshing -> RegState.REGISTERING
                RegistrationState.Failed -> RegState.FAILED
                else -> RegState.OFFLINE
            }
        }

        override fun onCallStateChanged(core: Core, call: Call, state: Call.State, message: String) {
            val number = call.remoteAddress?.username ?: call.remoteAddress?.asStringUriOnly() ?: ""
            when (state) {
                Call.State.IncomingReceived -> {
                    lastIncoming = true; lastConnectedAt = 0L
                    callUi.value = CallUi(active = true, incoming = true, number = number)
                }
                Call.State.OutgoingInit, Call.State.OutgoingProgress,
                Call.State.OutgoingRinging, Call.State.OutgoingEarlyMedia -> {
                    if (!callUi.value.active) {
                        lastIncoming = false; lastConnectedAt = 0L
                        callUi.value = CallUi(active = true, incoming = false, number = number)
                    }
                }
                Call.State.Connected, Call.State.StreamsRunning -> {
                    if (lastConnectedAt == 0L) lastConnectedAt = System.currentTimeMillis()
                    val prev = callUi.value
                    callUi.value = prev.copy(
                        active = true,
                        connected = true,
                        number = if (number.isNotEmpty()) number else prev.number,
                        startedAt = if (prev.startedAt == 0L) System.currentTimeMillis() else prev.startedAt
                    )
                }
                Call.State.End, Call.State.Released, Call.State.Error -> {
                    val prev = callUi.value
                    if (prev.active) {
                        val dur = if (lastConnectedAt > 0)
                            (System.currentTimeMillis() - lastConnectedAt) / 1000 else 0L
                        runCatching {
                            onCallEnded?.invoke(prev.number, lastIncoming, lastConnectedAt > 0, dur)
                        }
                    }
                    lastConnectedAt = 0L
                    callUi.value = CallUi()
                }
                else -> Unit
            }
        }
    }

    fun ensureCore(context: Context): Core {
        core?.let { return it }
        val factory = Factory.instance()
        factory.setLogCollectionPath(context.filesDir.absolutePath)
        val created = factory.createCore(null, null, context.applicationContext)
        created.setUserAgent("Dristy Dialer", "1.3.0")
        created.isNetworkReachable = true
        runCatching {
            val wanted = listOf("opus", "g729", "pcmu", "pcma", "gsm", "speex", "ilbc")
            created.audioPayloadTypes.forEach { pt ->
                val name = pt.mimeType.lowercase()
                pt.enable(wanted.any { name.contains(it) })
            }
        }
        created.addListener(listener)
        created.start()
        core = created
        startIterate()
        return created
    }

    private fun startIterate() {
        if (iterating) return
        iterating = true
        val runnable = object : Runnable {
            override fun run() {
                runCatching { core?.iterate() }
                handler.postDelayed(this, 20)
            }
        }
        handler.post(runnable)
    }

    /** Preferred codec from the active account; Auto keeps the full working set. */
    fun applyCodec(codec: String) {
        val c = core ?: return
        runCatching {
            val wanted = when (codec.uppercase()) {
                "G.729" -> listOf("g729")
                "OPUS" -> listOf("opus")
                "G.711" -> listOf("pcmu", "pcma")
                "GSM" -> listOf("gsm")
                "SPEEX" -> listOf("speex")
                "ILBC" -> listOf("ilbc")
                else -> listOf("opus", "g729", "pcmu", "pcma", "gsm", "speex", "ilbc")
            }
            c.audioPayloadTypes.forEach { pt ->
                val name = pt.mimeType.lowercase()
                pt.enable(name.contains("telephone-event") || wanted.any { name.contains(it) })
            }
        }
    }

    var currentRecordFile: java.io.File? = null
        private set

    fun startRecording(): Boolean = runCatching { core?.currentCall?.also { it.startRecording() } != null }.getOrDefault(false)
    fun stopRecording() { runCatching { core?.currentCall?.stopRecording() } }

    /** Register every account; [activeId] becomes the default for outgoing calls. */
    fun registerAll(context: Context, accounts: List<SipAccount>, activeId: String) {
        val c = ensureCore(context)
        if (accounts.isEmpty()) { regState.value = RegState.OFFLINE; return }
        regState.value = RegState.REGISTERING
        runCatching {
            c.accountList.toList().forEach { c.removeAccount(it) }
            c.clearAllAuthInfo()
            var active: org.linphone.core.Account? = null
            for (acc in accounts) {
                if (acc.host.isEmpty() || acc.username.isBlank()) continue
                c.addAuthInfo(Factory.instance().createAuthInfo(
                    acc.username.trim(), null, acc.password, null, null, acc.host))
                val params = c.createAccountParams()
                params.identityAddress = c.interpretUrl("sip:${acc.username.trim()}@${acc.host}")
                val serverRaw = acc.server.trim().removePrefix("sip:").removePrefix("sips:").substringBefore("/")
                val serverHostPort = if (serverRaw.contains(":")) serverRaw else "$serverRaw:${acc.port}"
                val serverAddress = c.interpretUrl("sip:$serverHostPort")
                if (serverAddress != null) {
                    serverAddress.transport = when (acc.transport.uppercase()) {
                        "TCP" -> TransportType.Tcp
                        "TLS" -> TransportType.Tls
                        else -> TransportType.Udp
                    }
                    params.serverAddress = serverAddress
                }
                params.isRegisterEnabled = true
                params.expires = 3600
                val account = c.createAccount(params)
                c.addAccount(account)
                if (acc.id == activeId || active == null) active = account
            }
            if (active != null) c.defaultAccount = active
            applyCodec(accounts.firstOrNull { it.id == activeId }?.codec ?: accounts.firstOrNull()?.codec ?: "Auto")
        }.onFailure {
            regState.value = RegState.FAILED
            regMessage.value = it.message ?: "Registration failed"
        }
    }

    fun register(context: Context, server: String, username: String, password: String, transport: String) {
        val c = ensureCore(context)
        val host = server.trim().removePrefix("sip:").removePrefix("sips:").substringBefore("/")
        val domain = host.substringBefore(":")
        if (domain.isEmpty() || username.isBlank()) {
            regState.value = RegState.FAILED
            regMessage.value = "Server / username missing"
            return
        }
        regState.value = RegState.REGISTERING
        runCatching {
            // clear old accounts/auth
            c.accountList.toList().forEach { c.removeAccount(it) }
            c.clearAllAuthInfo()

            val authInfo = Factory.instance().createAuthInfo(
                username.trim(), null, password, null, null, domain
            )
            c.addAuthInfo(authInfo)

            val params = c.createAccountParams()
            val identity = c.interpretUrl("sip:${username.trim()}@$domain")
            params.identityAddress = identity
            val serverAddress = c.interpretUrl("sip:$host")
            if (serverAddress != null) {
                serverAddress.transport = when (transport.uppercase()) {
                    "TCP" -> TransportType.Tcp
                    "TLS" -> TransportType.Tls
                    else -> TransportType.Udp
                }
                params.serverAddress = serverAddress
            }
            params.isRegisterEnabled = true
            params.expires = 3600

            val account = c.createAccount(params)
            c.addAccount(account)
            c.defaultAccount = account
        }.onFailure {
            regState.value = RegState.FAILED
            regMessage.value = it.message ?: "Registration failed"
        }
    }

    fun unregister(context: Context) {
        val c = core ?: return
        runCatching {
            c.accountList.toList().forEach { acc ->
                val params = acc.params.clone()
                params.isRegisterEnabled = false
                acc.params = params
            }
        }
        regState.value = RegState.OFFLINE
    }

    fun call(context: Context, number: String, server: String): Boolean {
        val c = ensureCore(context)
        val domain = server.trim().removePrefix("sip:").removePrefix("sips:")
            .substringBefore("/").substringBefore(":")
        val clean = number.trim().replace(" ", "").replace("-", "")
        val uri = if (clean.startsWith("sip:")) clean else "sip:$clean@$domain"
        val address = c.interpretUrl(uri) ?: return false
        callUi.value = CallUi(active = true, incoming = false, number = clean)
        val recordFile = Recordings.newFile(context, "SIP", clean, "wav")
        currentRecordFile = recordFile
        val params = c.createCallParams(null)
        runCatching { params?.recordFile = recordFile.absolutePath }
        val call = if (params != null) c.inviteAddressWithParams(address, params)
            else c.inviteAddress(address)
        if (call == null) {
            callUi.value = CallUi()
            return false
        }
        return true
    }

    fun answer(context: Context? = null) {
        runCatching {
            val c = core ?: return
            val call = c.currentCall ?: return
            val params = c.createCallParams(call)
            if (context != null && params != null) {
                val recordFile = Recordings.newFile(context, "SIP", callUi.value.number, "wav")
                currentRecordFile = recordFile
                runCatching { params.recordFile = recordFile.absolutePath }
                call.acceptWithParams(params)
            } else call.accept()
        }
    }

    fun hangup() {
        runCatching {
            val c = core ?: return
            val call = c.currentCall
            if (call != null) call.terminate() else c.terminateAllCalls()
        }
    }

    fun setMic(enabled: Boolean) {
        runCatching { core?.isMicEnabled = enabled }
    }

    fun setHold(hold: Boolean) {
        runCatching { if (hold) core?.currentCall?.pause() else core?.currentCall?.resume() }
    }

    fun codecLabel(): String = "G.729 / Opus / G.711"

    fun sendDtmf(digit: Char) {
        runCatching { core?.currentCall?.sendDtmf(digit) }
    }
}
