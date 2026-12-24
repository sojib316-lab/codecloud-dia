package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.repository.CallHistoryRepository
import com.example.data.repository.ContactsRepository
import com.example.data.repository.SettingsRepository
import com.example.data.repository.SipAccountRepository
import com.example.di.AppContainer
import com.example.domain.model.ActiveCallUiState
import com.example.domain.model.AppSettings
import com.example.domain.model.AudioRoute
import com.example.domain.model.CallHistoryItem
import com.example.domain.model.CallType
import com.example.domain.model.ContactItem
import com.example.domain.model.RegistrationState
import com.example.domain.model.SipAccount
import com.example.domain.model.SipTransport
import com.example.domain.model.SipUriFormatter
import com.example.sip.NetworkStatus
import com.example.sip.SipEngineManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppViewModel(
    private val accountRepository: SipAccountRepository,
    private val callHistoryRepository: CallHistoryRepository,
    private val contactsRepository: ContactsRepository,
    private val settingsRepository: SettingsRepository,
    val sipEngine: SipEngineManager
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val accounts: StateFlow<List<SipAccount>> = accountRepository.accountsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val registrationStates: StateFlow<Map<Long, RegistrationState>> = sipEngine.registrationStates
    val activeCallState: StateFlow<ActiveCallUiState> = sipEngine.activeCallState
    val networkStatus: StateFlow<NetworkStatus> = sipEngine.networkStatus
    val uiMessages = sipEngine.uiMessages

    private val _selectedAccountId = MutableStateFlow<Long?>(null)
    val selectedAccountId: StateFlow<Long?> = _selectedAccountId.asStateFlow()

    private val _dialerInput = MutableStateFlow("")
    val dialerInput: StateFlow<String> = _dialerInput.asStateFlow()

    private val _contactsSearchQuery = MutableStateFlow("")
    val contactsSearchQuery: StateFlow<String> = _contactsSearchQuery.asStateFlow()

    private val _hasContactsPermission = MutableStateFlow(contactsRepository.hasContactsPermission())
    val hasContactsPermission: StateFlow<Boolean> = _hasContactsPermission.asStateFlow()

    private val _recentsSearchQuery = MutableStateFlow("")
    val recentsSearchQuery: StateFlow<String> = _recentsSearchQuery.asStateFlow()

    private val _recentsFilter = MutableStateFlow<CallType?>(null)
    val recentsFilter: StateFlow<CallType?> = _recentsFilter.asStateFlow()

    private val _callErrorBanner = MutableStateFlow<String?>(null)
    val callErrorBanner: StateFlow<String?> = _callErrorBanner.asStateFlow()

    val allContacts: StateFlow<List<ContactItem>> = contactsRepository.allContactsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredContacts: StateFlow<List<ContactItem>> = combine(
        allContacts,
        _contactsSearchQuery
    ) { contacts, query ->
        val q = query.trim().lowercase()
        if (q.isEmpty()) contacts
        else contacts.filter { item ->
            item.displayName.lowercase().contains(q) ||
                item.phoneNumbers.any { it.lowercase().contains(q) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favorites: StateFlow<List<ContactItem>> = contactsRepository.favoritesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dialerSuggestions: StateFlow<List<ContactItem>> = combine(
        allContacts,
        _dialerInput
    ) { contacts, input ->
        val q = input.trim().lowercase()
        if (q.length < 2) emptyList()
        else contacts.filter { item ->
            item.displayName.lowercase().contains(q) ||
                item.phoneNumbers.any {
                    it.replace(Regex("[\\s()\\-]"), "").lowercase().contains(q)
                }
        }.take(4)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val recentCalls: StateFlow<List<CallHistoryItem>> = combine(
        _recentsSearchQuery.flatMapLatest { q -> callHistoryRepository.searchCalls(q) },
        _recentsFilter
    ) { calls, filter ->
        if (filter == null) calls else calls.filter { it.callType == filter }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            accounts.collect { list ->
                val currentSel = _selectedAccountId.value
                if (currentSel == null || list.none { it.id == currentSel && it.isEnabled }) {
                    _selectedAccountId.value =
                        list.firstOrNull { it.isDefault && it.isEnabled }?.id
                            ?: list.firstOrNull { it.isEnabled }?.id
                            ?: list.firstOrNull()?.id
                }
            }
        }
        viewModelScope.launch {
            if (_hasContactsPermission.value) {
                contactsRepository.refreshSystemContacts()
            }
        }
    }

    fun markOnboardingCompleted() {
        viewModelScope.launch {
            settingsRepository.markOnboardingCompleted()
        }
    }

    fun selectOutgoingAccount(accountId: Long) {
        _selectedAccountId.value = accountId
    }

    fun appendDialChar(ch: Char) {
        _dialerInput.value += ch
    }

    fun setDialerInput(value: String) {
        _dialerInput.value = value
    }

    fun backspaceDialer() {
        val current = _dialerInput.value
        if (current.isNotEmpty()) {
            _dialerInput.value = current.dropLast(1)
        }
    }

    fun clearDialer() {
        _dialerInput.value = ""
    }

    fun clearCallError() {
        _callErrorBanner.value = null
    }

    fun placeCall(numberOrUri: String = _dialerInput.value, accountId: Long? = _selectedAccountId.value) {
        val result = sipEngine.placeCall(numberOrUri, accountId)
        result.onFailure { err ->
            _callErrorBanner.value = err.message ?: "Unable to place call"
        }.onSuccess {
            _callErrorBanner.value = null
        }
    }

    fun acceptCall() = sipEngine.acceptIncomingCall()
    fun rejectCall() = sipEngine.rejectIncomingCall()
    fun endCall() = sipEngine.endCurrentCall()
    fun toggleMute() = sipEngine.toggleMute()
    fun toggleHold() = sipEngine.toggleHold()
    fun toggleSpeaker() = sipEngine.toggleSpeaker()
    fun selectAudioRoute(route: AudioRoute) = sipEngine.selectAudioRoute(route)
    fun sendDtmf(digit: Char) = sipEngine.sendDtmf(digit)
    fun refreshRegistration() = sipEngine.refreshRegistration()

    fun onContactsPermissionUpdated(granted: Boolean) {
        _hasContactsPermission.value = granted
        if (granted) {
            viewModelScope.launch {
                contactsRepository.refreshSystemContacts()
            }
        }
    }

    fun updateContactsSearch(query: String) {
        _contactsSearchQuery.value = query
    }

    fun addManualContact(displayName: String, numberOrUri: String) {
        if (displayName.isBlank() || numberOrUri.isBlank()) return
        viewModelScope.launch {
            contactsRepository.addManualContact(displayName, numberOrUri)
        }
    }

    fun deleteManualContact(localContactId: Long) {
        viewModelScope.launch {
            contactsRepository.deleteManualContact(localContactId)
        }
    }

    fun toggleFavorite(contact: ContactItem) {
        viewModelScope.launch {
            contactsRepository.toggleFavorite(contact)
        }
    }

    fun updateRecentsSearch(query: String) {
        _recentsSearchQuery.value = query
    }

    fun setRecentsFilter(filter: CallType?) {
        _recentsFilter.value = filter
    }

    fun deleteCallHistoryItem(id: Long) {
        viewModelScope.launch {
            callHistoryRepository.deleteEntry(id)
        }
    }

    fun clearCallHistory() {
        viewModelScope.launch {
            callHistoryRepository.clearAll()
        }
    }

    suspend fun loadAccountForEdit(accountId: Long): SipAccount? {
        return accountRepository.getAccountWithCredentials(accountId)
    }

    fun saveAccount(
        id: Long,
        displayName: String,
        username: String,
        password: String,
        domain: String,
        port: Int,
        transport: SipTransport,
        proxy: String,
        outboundProxy: String,
        isEnabled: Boolean,
        isDefault: Boolean,
        expiresSeconds: Int,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            val account = SipAccount(
                id = id,
                displayName = displayName,
                username = username,
                password = password,
                domain = domain,
                port = port,
                transport = transport,
                proxy = proxy,
                outboundProxy = outboundProxy,
                isEnabled = isEnabled,
                isDefault = isDefault,
                registrationExpiresSeconds = expiresSeconds
            )
            accountRepository.saveAccount(account)
            sipEngine.syncAccountsNow()
            onSaved()
        }
    }

    fun setDefaultAccount(id: Long) {
        viewModelScope.launch {
            accountRepository.setDefaultAccount(id)
            _selectedAccountId.value = id
            sipEngine.syncAccountsNow()
        }
    }

    fun setAccountEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            accountRepository.setAccountEnabled(id, enabled)
            sipEngine.syncAccountsNow()
        }
    }

    fun deleteAccount(id: Long) {
        viewModelScope.launch {
            accountRepository.deleteAccount(id)
            sipEngine.syncAccountsNow()
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            settingsRepository.updateSettings(transform)
            val updated = settingsRepository.getSettingsOnce()
            sipEngine.applySettingsAndRefresh(updated)
        }
    }

    fun validateAccountInput(
        username: String,
        password: String,
        domain: String,
        portText: String,
        expiresText: String
    ): SipUriFormatter.ValidationResult =
        SipUriFormatter.validateAccountInput(username, password, domain, portText, expiresText)

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AppViewModel(
                accountRepository = container.sipAccountRepository,
                callHistoryRepository = container.callHistoryRepository,
                contactsRepository = container.contactsRepository,
                settingsRepository = container.settingsRepository,
                sipEngine = container.sipEngineManager
            ) as T
        }
    }
}
