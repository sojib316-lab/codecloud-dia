package com.example.sip

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.telecom.DisconnectCause
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.data.repository.CallHistoryRepository
import com.example.data.repository.ContactsRepository
import com.example.data.repository.SettingsRepository
import com.example.data.repository.SipAccountRepository
import com.example.domain.model.ActiveCallUiState
import com.example.domain.model.AppSettings
import com.example.domain.model.AudioRoute
import com.example.domain.model.CallPhase
import com.example.domain.model.CallType
import com.example.domain.model.MediaEncryptionMode
import com.example.domain.model.RegistrationState
import com.example.domain.model.SipAccount
import com.example.domain.model.SipUriFormatter
import com.example.service.CallAudioHelper
import com.example.service.CallNotificationHelper
import com.example.telecom.TelecomCallBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.linphone.core.Account
import org.linphone.core.AudioDevice
import org.linphone.core.Call
import org.linphone.core.Core
import org.linphone.core.CoreListenerStub
import org.linphone.core.Factory
import org.linphone.core.MediaEncryption
import org.linphone.core.Reason
import org.linphone.core.RegistrationState as LinphoneRegistrationState

class SipEngineManager(
    private val context: Context,
    private val accountRepository: SipAccountRepository,
    private val callHistoryRepository: CallHistoryRepository,
    private val contactsRepository: ContactsRepository,
    private val settingsRepository: SettingsRepository,
    private val notificationHelper: CallNotificationHelper,
    private val audioHelper: CallAudioHelper,
    private val telecomBridge: TelecomCallBridge
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var core: Core? = null
    private var isStarted = false
    private var pendingAccountSync = false

    private val accountMap = mutableMapOf<Long, Account>()
    private val linphoneAccountToId = mutableMapOf<Account, Long>()
    private var cachedAccounts: List<SipAccount> = emptyList()
    private var cachedSettings: AppSettings = AppSettings()

    private val _registrationStates = MutableStateFlow<Map<Long, RegistrationState>>(emptyMap())
    val registrationStates: StateFlow<Map<Long, RegistrationState>> = _registrationStates.asStateFlow()

    private val _activeCallState = MutableStateFlow(ActiveCallUiState())
    val activeCallState: StateFlow<ActiveCallUiState> = _activeCallState.asStateFlow()

    private val _networkStatus = MutableStateFlow(NetworkStatus())
    val networkStatus: StateFlow<NetworkStatus> = _networkStatus.asStateFlow()

    private val _uiMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val uiMessages: SharedFlow<String> = _uiMessages.asSharedFlow()

    private val networkMonitor = NetworkMonitor(context) { status ->
        _networkStatus.value = status
        scope.launch {
            handleNetworkChanged(status)
        }
    }

    // Active call tracking metadata
    private var durationTickerJob: Job? = null
    private var currentCallStartMillis: Long = 0L
    private var currentCallConnected: Boolean = false
    private var currentCallDeclinedByLocal: Boolean = false
    private var currentCallLogged: Boolean = false
    private var currentCallAccountId: Long? = null
    private var currentCallAccountLabel: String = ""
    private var currentCallIsIncoming: Boolean = false
    private var currentCallRemoteNumber: String = ""
    private var currentCallContactName: String? = null

    private val coreListener = object : CoreListenerStub() {

        override fun onAccountRegistrationStateChanged(
            core: Core,
            account: Account,
            state: LinphoneRegistrationState,
            message: String
        ) {
            val accountId = linphoneAccountToId[account] ?: return
            val mappedState = when (state) {
                LinphoneRegistrationState.None,
                LinphoneRegistrationState.Cleared -> RegistrationState.Offline
                LinphoneRegistrationState.Progress -> RegistrationState.Registering
                LinphoneRegistrationState.Refreshing ->
                    _registrationStates.value[accountId] ?: RegistrationState.Registering
                LinphoneRegistrationState.Ok -> {
                    val expires = account.params.expires
                    RegistrationState.Registered(expiresSeconds = expires)
                }
                LinphoneRegistrationState.Failed -> {
                    val friendly = friendlyRegistrationError(message)
                    RegistrationState.Failed(friendly)
                }
            }
            val updated = _registrationStates.value.toMutableMap()
            updated[accountId] = mappedState
            _registrationStates.value = updated
        }

        override fun onAudioDevicesListUpdated(core: Core) {
            refreshAvailableAudioRoutes(core)
        }

        override fun onAudioDeviceChanged(core: Core, audioDevice: AudioDevice) {
            val route = mapAudioDeviceToRoute(audioDevice)
            _activeCallState.value = _activeCallState.value.copy(activeAudioRoute = route)
        }

        override fun onCallStateChanged(
            core: Core,
            call: Call,
            state: Call.State,
            message: String
        ) {
            handleCallStateChanged(core, call, state, message)
        }
    }

    fun startEngine() {
        scope.launch {
            if (isStarted) return@launch
            notificationHelper.createChannels()
            telecomBridge.ensureRegistered()
            networkMonitor.start()
            _networkStatus.value = networkMonitor.networkStatus.value

            val factory = Factory.instance()
            val createdCore = factory.createCore(null, null, context.applicationContext)
            createdCore.setUserAgent("CodeCloudBDDial", BuildConfig.VERSION_NAME)
            // Enforce strict TLS server certificate & CN verification
            createdCore.verifyServerCertificates(true)
            createdCore.verifyServerCn(true)
            createdCore.isNetworkReachable = _networkStatus.value.isConnected
            createdCore.addListener(coreListener)
            // Enable wide codec set where the SDK build includes them
            // (Opus, G.729, G.711 PCMU/PCMA, GSM, Speex, iLBC).
            runCatching {
                val wanted = listOf("opus", "g729", "pcmu", "pcma", "gsm", "speex", "ilbc")
                createdCore.audioPayloadTypes.forEach { pt ->
                    val name = pt.mimeType.lowercase()
                    pt.enable(wanted.any { name.contains(it) })
                }
            }
            createdCore.start()

            core = createdCore
            isStarted = true

            val settings = settingsRepository.getSettingsOnce()
            applyCoreSettings(settings)
            if (settings.autoRegisterOnStart) {
                syncAccountsNow()
            }
        }
    }

    fun stopEngine() {
        scope.launch {
            networkMonitor.stop()
            durationTickerJob?.cancel()
            audioHelper.releaseCallAudioResources()
            notificationHelper.cancelCallNotification()
            core?.let { c ->
                runCatching {
                    c.terminateAllCalls()
                    c.removeListener(coreListener)
                    c.stop()
                }
            }
            core = null
            isStarted = false
            accountMap.clear()
            linphoneAccountToId.clear()
            _registrationStates.value = emptyMap()
        }
    }

    suspend fun syncAccountsNow() {
        withContext(Dispatchers.Main.immediate) {
            if (!isStarted) startEngine()
            val c = core ?: return@withContext
            if (c.callsNb > 0) {
                pendingAccountSync = true
                return@withContext
            }

            val accounts = accountRepository.getAllAccountsWithCredentials()
            val settings = settingsRepository.getSettingsOnce()
            cachedAccounts = accounts
            cachedSettings = settings
            applyCoreSettings(settings)

            c.clearAccounts()
            c.clearAllAuthInfo()
            accountMap.clear()
            linphoneAccountToId.clear()

            val factory = Factory.instance()
            val newStates = mutableMapOf<Long, RegistrationState>()

            for (acc in accounts) {
                if (!acc.isEnabled) {
                    newStates[acc.id] = RegistrationState.Offline
                    continue
                }
                val identity = factory.createAddress(acc.sipIdentityUri)
                if (identity == null) {
                    newStates[acc.id] = RegistrationState.Failed("Invalid SIP identity address")
                    continue
                }
                if (acc.displayName.isNotBlank()) {
                    identity.displayName = acc.displayName
                }

                val targetHost = acc.proxy.ifBlank { acc.domain }
                val serverUri = SipUriFormatter.buildServerUri(targetHost, acc.port, acc.transport)
                val serverAddr = factory.createAddress(serverUri)
                if (serverAddr == null) {
                    newStates[acc.id] = RegistrationState.Failed("Invalid SIP server address")
                    continue
                }

                val params = c.createAccountParams().apply {
                    identityAddress = identity
                    serverAddress = serverAddr
                    isRegisterEnabled = true
                    expires = acc.registrationExpiresSeconds.coerceIn(60, 86400)
                    if (acc.outboundProxy.isNotBlank()) {
                        val routeUri = SipUriFormatter.buildServerUri(
                            acc.outboundProxy,
                            acc.port,
                            acc.transport
                        )
                        val routeAddr = factory.createAddress(routeUri)
                        if (routeAddr != null) {
                            setRoutesAddresses(arrayOf(routeAddr))
                            isOutboundProxyEnabled = true
                        }
                    }
                }

                val authInfo = factory.createAuthInfo(
                    acc.username,
                    null,
                    acc.password,
                    null,
                    null,
                    acc.domain,
                    null
                )
                c.addAuthInfo(authInfo)

                val linphoneAccount = c.createAccount(params)
                c.addAccount(linphoneAccount)
                accountMap[acc.id] = linphoneAccount
                linphoneAccountToId[linphoneAccount] = acc.id

                if (acc.isDefault) {
                    c.defaultAccount = linphoneAccount
                }
                newStates[acc.id] = if (_networkStatus.value.isConnected) {
                    RegistrationState.Registering
                } else {
                    RegistrationState.Offline
                }
            }

            _registrationStates.value = newStates
            if (_networkStatus.value.isConnected && accounts.any { it.isEnabled }) {
                c.refreshRegisters()
            }
        }
    }

    fun applySettingsAndRefresh(settings: AppSettings) {
        scope.launch {
            cachedSettings = settings
            applyCoreSettings(settings)
            core?.refreshRegisters()
        }
    }

    fun refreshRegistration() {
        scope.launch {
            val c = core
            if (c == null || !isStarted) {
                startEngine()
                return@launch
            }
            if (!_networkStatus.value.isConnected) {
                _uiMessages.tryEmit("No internet connection. Registration will resume automatically.")
                return@launch
            }
            c.isNetworkReachable = true
            c.refreshRegisters()
        }
    }

    fun placeCall(rawInput: String, preferredAccountId: Long? = null): Result<Unit> {
        if (!hasRecordAudioPermission()) {
            return Result.failure(IllegalStateException("Microphone permission is required to place SIP calls."))
        }
        val c = core
        if (c == null || !isStarted) {
            return Result.failure(IllegalStateException("SIP engine is still initializing."))
        }
        if (c.callsNb > 0) {
            return Result.failure(IllegalStateException("A call is already in progress."))
        }
        if (!_networkStatus.value.isConnected) {
            return Result.failure(IllegalStateException("Device is offline. Connect to Wi-Fi or mobile data."))
        }

        val selectedAccount = cachedAccounts.firstOrNull { it.id == preferredAccountId && it.isEnabled }
            ?: cachedAccounts.firstOrNull { it.isDefault && it.isEnabled }
            ?: cachedAccounts.firstOrNull { it.isEnabled }

        val targetUri = SipUriFormatter.buildTargetSipUri(rawInput, selectedAccount)
            ?: return Result.failure(IllegalArgumentException("Enter a valid phone number or SIP URI."))

        val address = c.interpretUrl(targetUri)
            ?: return Result.failure(IllegalArgumentException("Could not parse SIP address: $targetUri"))

        val callParams = c.createCallParams(null)
            ?: return Result.failure(IllegalStateException("Failed to initialize call parameters."))

        callParams.isAudioEnabled = true
        callParams.isVideoEnabled = false

        val linphoneAccount = selectedAccount?.let { accountMap[it.id] } ?: c.defaultAccount
        if (linphoneAccount != null) {
            callParams.account = linphoneAccount
        }

        currentCallAccountId = selectedAccount?.id
        currentCallAccountLabel = selectedAccount?.label ?: ""
        currentCallIsIncoming = false
        currentCallRemoteNumber = SipUriFormatter.extractDisplayNumber(targetUri)
        currentCallConnected = false
        currentCallDeclinedByLocal = false
        currentCallLogged = false
        currentCallStartMillis = System.currentTimeMillis()

        val call = c.inviteAddressWithParams(address, callParams)
            ?: return Result.failure(IllegalStateException("Failed to initiate SIP INVITE."))

        scope.launch {
            currentCallContactName = contactsRepository.resolveContactName(currentCallRemoteNumber)
            _activeCallState.value = _activeCallState.value.copy(
                callId = call.callLog?.callId ?: currentCallStartMillis.toString(),
                remoteDisplayName = currentCallContactName ?: currentCallRemoteNumber,
                remoteAddress = currentCallRemoteNumber,
                accountId = currentCallAccountId,
                accountLabel = currentCallAccountLabel,
                isIncoming = false
            )
        }
        return Result.success(Unit)
    }

    fun acceptIncomingCall() {
        scope.launch {
            if (!hasRecordAudioPermission()) {
                _uiMessages.tryEmit("Microphone permission is needed to answer this call.")
                return@launch
            }
            val call = core?.currentCall ?: return@launch
            if (call.state == Call.State.IncomingReceived || call.state == Call.State.IncomingEarlyMedia) {
                audioHelper.stopRingtoneAndVibration()
                audioHelper.acquireCallAudioFocus()
                runCatching {
                    val params = core?.createCallParams(call)
                    params?.isAudioEnabled = true
                    params?.isVideoEnabled = false
                    if (params != null) call.acceptWithParams(params) else call.accept()
                    telecomBridge.notifyAnswered()
                }.onFailure { err ->
                    _uiMessages.tryEmit("Unable to answer call: ${err.message}")
                }
            }
        }
    }

    fun rejectIncomingCall() {
        scope.launch {
            val call = core?.currentCall ?: return@launch
            currentCallDeclinedByLocal = true
            audioHelper.stopRingtoneAndVibration()
            runCatching { call.decline(Reason.Declined) }
            telecomBridge.notifyDisconnected(DisconnectCause.REJECTED)
        }
    }

    fun endCurrentCall() {
        scope.launch {
            val c = core ?: return@launch
            val call = c.currentCall ?: c.calls.firstOrNull()
            if (call != null) {
                if (call.state == Call.State.IncomingReceived) {
                    currentCallDeclinedByLocal = true
                    runCatching { call.decline(Reason.Declined) }
                } else {
                    runCatching { call.terminate() }
                }
            } else {
                resetCallUiState()
            }
        }
    }

    fun toggleMute() {
        scope.launch {
            val c = core ?: return@launch
            val call = c.currentCall ?: return@launch
            val newMuted = !call.microphoneMuted
            call.microphoneMuted = newMuted
            c.isMicEnabled = !newMuted
            val updated = _activeCallState.value.copy(isMuted = newMuted)
            _activeCallState.value = updated
            if (updated.hasActiveSession) {
                notificationHelper.showActiveCallNotification(updated)
            }
        }
    }

    fun toggleHold() {
        scope.launch {
            val c = core ?: return@launch
            val call = c.currentCall ?: return@launch
            when (call.state) {
                Call.State.Paused, Call.State.Pausing -> call.resume()
                Call.State.StreamsRunning, Call.State.Connected -> call.pause()
                else -> {}
            }
        }
    }

    fun sendDtmf(digit: Char) {
        scope.launch {
            val call = core?.currentCall ?: return@launch
            runCatching { call.sendDtmf(digit) }
        }
    }

    fun selectAudioRoute(route: AudioRoute) {
        scope.launch {
            val c = core ?: return@launch
            val call = c.currentCall
            val targetType = when (route) {
                AudioRoute.EARPIECE -> AudioDevice.Type.Earpiece
                AudioRoute.SPEAKER -> AudioDevice.Type.Speaker
                AudioRoute.BLUETOOTH -> AudioDevice.Type.Bluetooth
                AudioRoute.WIRED_HEADSET -> AudioDevice.Type.Headset
            }
            val matchingDevice = c.audioDevices.firstOrNull { device ->
                device.type == targetType ||
                    (route == AudioRoute.WIRED_HEADSET && device.type == AudioDevice.Type.Headphones) ||
                    (route == AudioRoute.BLUETOOTH && device.type == AudioDevice.Type.BluetoothA2DP)
            }
            if (call != null && matchingDevice != null) {
                call.outputAudioDevice = matchingDevice
            }
            audioHelper.applySystemAudioRoute(route)
            _activeCallState.value = _activeCallState.value.copy(activeAudioRoute = route)
        }
    }

    fun toggleSpeaker() {
        val current = _activeCallState.value.activeAudioRoute
        val next = if (current == AudioRoute.SPEAKER) AudioRoute.EARPIECE else AudioRoute.SPEAKER
        selectAudioRoute(next)
    }

    private fun handleNetworkChanged(status: NetworkStatus) {
        val c = core ?: return
        c.isNetworkReachable = status.isConnected
        if (status.isConnected) {
            c.refreshRegisters()
        } else {
            val updated = _registrationStates.value.mapValues { (_, _) -> RegistrationState.Offline }
            _registrationStates.value = updated
        }
    }

    private fun applyCoreSettings(settings: AppSettings) {
        val c = core ?: return
        c.isEchoCancellationEnabled = settings.echoCancellationEnabled
        c.mediaEncryption = when (settings.mediaEncryption) {
            MediaEncryptionMode.NONE -> MediaEncryption.None
            MediaEncryptionMode.SRTP -> MediaEncryption.SRTP
            MediaEncryptionMode.ZRTP -> MediaEncryption.ZRTP
            MediaEncryptionMode.DTLS -> MediaEncryption.DTLS
        }
        c.isMediaEncryptionMandatory =
            settings.mandatorySrtp && settings.mediaEncryption != MediaEncryptionMode.NONE

        val natPolicy = c.natPolicy ?: c.createNatPolicy()
        val stun = settings.stunServer.trim()
        if (stun.isNotEmpty()) {
            natPolicy.isStunEnabled = true
            natPolicy.stunServer = stun
            natPolicy.isIceEnabled = true
        } else {
            natPolicy.isStunEnabled = false
            natPolicy.isIceEnabled = false
        }
        c.natPolicy = natPolicy
    }

    private fun handleCallStateChanged(
        core: Core,
        call: Call,
        state: Call.State,
        message: String
    ) {
        when (state) {
            Call.State.IncomingReceived -> {
                if (core.callsNb > 1) {
                    // Prevent duplicate concurrent call sessions
                    val busyNumber = SipUriFormatter.extractDisplayNumber(call.remoteAddress.asStringUriOnly())
                    val acc = call.params.account?.let { linphoneAccountToId[it] }
                    val accLabel = cachedAccounts.firstOrNull { it.id == acc }?.label.orEmpty()
                    runCatching { call.decline(Reason.Busy) }
                    scope.launch {
                        val name = contactsRepository.resolveContactName(busyNumber)
                        callHistoryRepository.recordCall(
                            remoteNumber = busyNumber,
                            contactName = name,
                            callType = CallType.MISSED,
                            durationSeconds = 0,
                            accountId = acc,
                            accountLabel = accLabel,
                            isEncryptedMedia = false
                        )
                    }
                    return
                }

                val remoteUri = call.remoteAddress.asStringUriOnly()
                val remoteNum = SipUriFormatter.extractDisplayNumber(remoteUri)
                val remoteDisplay = call.remoteAddress.displayName?.takeIf { it.isNotBlank() }
                val matchedAccount = call.params.account?.let { a ->
                    val id = linphoneAccountToId[a]
                    cachedAccounts.firstOrNull { it.id == id }
                } ?: cachedAccounts.firstOrNull { acc ->
                    val localUri = call.callLog?.localAddress?.asStringUriOnly().orEmpty()
                    localUri.contains(acc.username) && localUri.contains(acc.domain)
                }

                currentCallAccountId = matchedAccount?.id
                currentCallAccountLabel = matchedAccount?.label.orEmpty()
                currentCallIsIncoming = true
                currentCallRemoteNumber = remoteNum
                currentCallConnected = false
                currentCallDeclinedByLocal = false
                currentCallLogged = false
                currentCallStartMillis = System.currentTimeMillis()

                scope.launch {
                    val resolvedName = contactsRepository.resolveContactName(remoteNum) ?: remoteDisplay
                    currentCallContactName = resolvedName
                    val newState = ActiveCallUiState(
                        callId = call.callLog?.callId ?: currentCallStartMillis.toString(),
                        phase = CallPhase.IncomingRinging,
                        remoteDisplayName = resolvedName ?: remoteNum,
                        remoteAddress = remoteNum,
                        accountId = currentCallAccountId,
                        accountLabel = currentCallAccountLabel,
                        isIncoming = true,
                        availableAudioRoutes = computeAvailableRoutes(core)
                    )
                    _activeCallState.value = newState
                    audioHelper.startRingtoneAndVibration(cachedSettings.vibrationOnRing)
                    notificationHelper.showIncomingCallNotification(newState)
                    telecomBridge.startTelecomCall(
                        displayName = newState.remoteDisplayName,
                        sipAddress = remoteUri,
                        isIncoming = true,
                        onAnswerFromSystem = {
                            acceptIncomingCall()
                        },
                        onDisconnectFromSystem = {
                            endCurrentCall()
                        },
                        onSetActiveFromSystem = {
                            if (call.state == Call.State.Paused) call.resume()
                        },
                        onSetInactiveFromSystem = {
                            if (call.state == Call.State.StreamsRunning) call.pause()
                        }
                    )
                }
            }

            Call.State.OutgoingInit,
            Call.State.OutgoingProgress -> {
                val remoteNum = currentCallRemoteNumber.ifBlank {
                    SipUriFormatter.extractDisplayNumber(call.remoteAddress.asStringUriOnly())
                }
                val newState = _activeCallState.value.copy(
                    callId = call.callLog?.callId ?: currentCallStartMillis.toString(),
                    phase = CallPhase.OutgoingDialing,
                    remoteDisplayName = currentCallContactName ?: remoteNum,
                    remoteAddress = remoteNum,
                    accountId = currentCallAccountId,
                    accountLabel = currentCallAccountLabel,
                    isIncoming = false,
                    availableAudioRoutes = computeAvailableRoutes(core)
                )
                _activeCallState.value = newState
                audioHelper.acquireCallAudioFocus()
                notificationHelper.showActiveCallNotification(newState)
                telecomBridge.startTelecomCall(
                    displayName = newState.remoteDisplayName,
                    sipAddress = call.remoteAddress.asStringUriOnly(),
                    isIncoming = false,
                    onAnswerFromSystem = {},
                    onDisconnectFromSystem = { endCurrentCall() },
                    onSetActiveFromSystem = {
                        if (call.state == Call.State.Paused) call.resume()
                    },
                    onSetInactiveFromSystem = {
                        if (call.state == Call.State.StreamsRunning) call.pause()
                    }
                )
            }

            Call.State.OutgoingRinging,
            Call.State.OutgoingEarlyMedia -> {
                val newState = _activeCallState.value.copy(phase = CallPhase.OutgoingRinging)
                _activeCallState.value = newState
                notificationHelper.showActiveCallNotification(newState)
            }

            Call.State.Connected,
            Call.State.StreamsRunning -> {
                audioHelper.stopRingtoneAndVibration()
                audioHelper.acquireCallAudioFocus()
                currentCallConnected = true
                telecomBridge.notifyActive()
                startDurationTickerIfNeeded()

                val encryption = call.currentParams.mediaEncryption
                val encrypted = encryption != MediaEncryption.None
                val encryptionLabel = when (encryption) {
                    MediaEncryption.SRTP -> "SRTP"
                    MediaEncryption.ZRTP -> "ZRTP"
                    MediaEncryption.DTLS -> "DTLS"
                    else -> "RTP"
                }
                val currentRoute = call.outputAudioDevice?.let(::mapAudioDeviceToRoute)
                    ?: _activeCallState.value.activeAudioRoute

                val newState = _activeCallState.value.copy(
                    phase = CallPhase.Connected,
                    isOnHold = false,
                    isMuted = call.microphoneMuted,
                    activeAudioRoute = currentRoute,
                    availableAudioRoutes = computeAvailableRoutes(core),
                    isEncryptedMedia = encrypted,
                    mediaEncryptionLabel = encryptionLabel
                )
                _activeCallState.value = newState
                notificationHelper.showActiveCallNotification(newState)
            }

            Call.State.Paused,
            Call.State.PausedByRemote -> {
                telecomBridge.notifyInactive()
                val newState = _activeCallState.value.copy(
                    phase = CallPhase.Paused,
                    isOnHold = true
                )
                _activeCallState.value = newState
                notificationHelper.showActiveCallNotification(newState)
            }

            Call.State.End,
            Call.State.Error,
            Call.State.Released -> {
                val isErrorState = state == Call.State.Error
                val duration = call.duration.coerceAtLeast(_activeCallState.value.durationSeconds)
                finalizeCallSession(
                    isErrorState = isErrorState,
                    errorMessage = message,
                    durationSeconds = if (currentCallConnected) duration else 0
                )
            }

            else -> Unit
        }
    }

    private fun finalizeCallSession(
        isErrorState: Boolean,
        errorMessage: String,
        durationSeconds: Int
    ) {
        durationTickerJob?.cancel()
        durationTickerJob = null
        audioHelper.releaseCallAudioResources()
        notificationHelper.cancelCallNotification()

        val disconnectReason = when {
            isErrorState -> DisconnectCause.ERROR
            currentCallDeclinedByLocal -> DisconnectCause.REJECTED
            currentCallIsIncoming && !currentCallConnected -> DisconnectCause.MISSED
            else -> DisconnectCause.LOCAL
        }
        telecomBridge.notifyDisconnected(disconnectReason)

        if (!currentCallLogged && currentCallRemoteNumber.isNotBlank()) {
            currentCallLogged = true
            val callType = when {
                !currentCallIsIncoming && isErrorState -> CallType.FAILED
                !currentCallIsIncoming -> CallType.OUTGOING
                currentCallConnected -> CallType.INCOMING
                currentCallDeclinedByLocal -> CallType.REJECTED
                else -> CallType.MISSED
            }
            val encrypted = _activeCallState.value.isEncryptedMedia
            val remoteNum = currentCallRemoteNumber
            val contactName = currentCallContactName
            val accId = currentCallAccountId
            val accLabel = currentCallAccountLabel
            val startMillis = currentCallStartMillis

            scope.launch {
                callHistoryRepository.recordCall(
                    remoteNumber = remoteNum,
                    contactName = contactName,
                    callType = callType,
                    timestampMillis = startMillis.takeIf { it > 0 } ?: System.currentTimeMillis(),
                    durationSeconds = durationSeconds,
                    accountId = accId,
                    accountLabel = accLabel,
                    isEncryptedMedia = encrypted
                )
                if (callType == CallType.MISSED) {
                    notificationHelper.showMissedCallNotification(contactName.orEmpty(), remoteNum)
                }
            }
        }

        if (isErrorState && errorMessage.isNotBlank()) {
            _uiMessages.tryEmit("Call failed: $errorMessage")
        }

        resetCallUiState()

        if (pendingAccountSync) {
            pendingAccountSync = false
            scope.launch { syncAccountsNow() }
        }
    }

    private fun resetCallUiState() {
        _activeCallState.value = ActiveCallUiState()
        currentCallStartMillis = 0L
        currentCallConnected = false
        currentCallDeclinedByLocal = false
        currentCallRemoteNumber = ""
        currentCallContactName = null
    }

    private fun startDurationTickerIfNeeded() {
        if (durationTickerJob?.isActive == true) return
        durationTickerJob = scope.launch {
            while (isActive) {
                delay(1000L)
                val current = _activeCallState.value
                if (current.phase == CallPhase.Connected) {
                    val sdkDuration = core?.currentCall?.duration ?: 0
                    val nextDuration = maxOf(sdkDuration, current.durationSeconds + 1)
                    _activeCallState.value = current.copy(durationSeconds = nextDuration)
                }
            }
        }
    }

    private fun refreshAvailableAudioRoutes(core: Core) {
        _activeCallState.value = _activeCallState.value.copy(
            availableAudioRoutes = computeAvailableRoutes(core)
        )
    }

    private fun computeAvailableRoutes(core: Core): Set<AudioRoute> {
        val routes = mutableSetOf(AudioRoute.EARPIECE, AudioRoute.SPEAKER)
        core.audioDevices.forEach { device ->
            when (device.type) {
                AudioDevice.Type.Bluetooth,
                AudioDevice.Type.BluetoothA2DP -> routes.add(AudioRoute.BLUETOOTH)
                AudioDevice.Type.Headset,
                AudioDevice.Type.Headphones -> routes.add(AudioRoute.WIRED_HEADSET)
                else -> {}
            }
        }
        return routes
    }

    private fun mapAudioDeviceToRoute(device: AudioDevice): AudioRoute {
        return when (device.type) {
            AudioDevice.Type.Speaker -> AudioRoute.SPEAKER
            AudioDevice.Type.Bluetooth,
            AudioDevice.Type.BluetoothA2DP -> AudioRoute.BLUETOOTH
            AudioDevice.Type.Headset,
            AudioDevice.Type.Headphones -> AudioRoute.WIRED_HEADSET
            else -> AudioRoute.EARPIECE
        }
    }

    private fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun friendlyRegistrationError(raw: String): String {
        val lower = raw.lowercase()
        return when {
            "401" in lower || "403" in lower || "unauthorized" in lower || "forbidden" in lower ->
                "Authentication failed — check username and password."
            "404" in lower || "not found" in lower ->
                "SIP user not found on server."
            "timeout" in lower || "408" in lower || "unreachable" in lower ->
                "Server unreachable or timed out. Verify host, port, and transport."
            "tls" in lower || "ssl" in lower || "certificate" in lower ->
                "TLS handshake or certificate verification failed."
            else -> raw.ifBlank { "Registration failed" }
        }
    }
}
