package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.domain.model.CallPhase
import com.example.domain.model.SipUriFormatter
import com.example.service.CallNotificationHelper
import com.example.service.SipForegroundService
import com.example.ui.navigation.CodeCloudRoute
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AccountSetupScreen
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.ActiveCallScreen
import com.example.ui.screens.ContactDetailScreen
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.DialerScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.IncomingCallScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.RecentsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.CodeCloudDialTheme
import com.example.ui.viewmodel.AppViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels {
        AppViewModel.Factory((application as CodeCloudDialApplication).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            CodeCloudDialTheme(
                themeMode = settings.themeMode,
                dynamicColor = settings.dynamicColor
            ) {
                CodeCloudMainApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data = intent?.data
        if (data != null && data.scheme.equals("sip", ignoreCase = true)) {
            viewModel.setDialerInput(data.toString())
        } else if (data != null && data.scheme.equals("tel", ignoreCase = true)) {
            viewModel.setDialerInput(Uri.decode(data.schemeSpecificPart ?: ""))
        }
    }
}

private data class TopLevelTab(
    val route: CodeCloudRoute,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TOP_LEVEL_TABS = listOf(
    TopLevelTab(
        route = CodeCloudRoute.Dialer,
        label = "Dialer",
        selectedIcon = Icons.Rounded.Dialpad,
        unselectedIcon = Icons.Outlined.Dialpad,
        testTag = "nav_dialer"
    ),
    TopLevelTab(
        route = CodeCloudRoute.Contacts,
        label = "Contacts",
        selectedIcon = Icons.Rounded.Contacts,
        unselectedIcon = Icons.Outlined.Contacts,
        testTag = "nav_contacts"
    ),
    TopLevelTab(
        route = CodeCloudRoute.Recents,
        label = "Recents",
        selectedIcon = Icons.Rounded.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_recents"
    ),
    TopLevelTab(
        route = CodeCloudRoute.Settings,
        label = "Settings",
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

@Composable
private fun CodeCloudMainApp(viewModel: AppViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val registrationStates by viewModel.registrationStates.collectAsStateWithLifecycle()
    val activeCallState by viewModel.activeCallState.collectAsStateWithLifecycle()
    val dialerInput by viewModel.dialerInput.collectAsStateWithLifecycle()
    val selectedAccountId by viewModel.selectedAccountId.collectAsStateWithLifecycle()
    val suggestions by viewModel.dialerSuggestions.collectAsStateWithLifecycle()
    val contacts by viewModel.filteredContacts.collectAsStateWithLifecycle()
    val allContacts by viewModel.allContacts.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val contactsSearch by viewModel.contactsSearchQuery.collectAsStateWithLifecycle()
    val hasContactsPermission by viewModel.hasContactsPermission.collectAsStateWithLifecycle()
    val recentCalls by viewModel.recentCalls.collectAsStateWithLifecycle()
    val recentsSearch by viewModel.recentsSearchQuery.collectAsStateWithLifecycle()
    val recentsFilter by viewModel.recentsFilter.collectAsStateWithLifecycle()
    val callErrorBanner by viewModel.callErrorBanner.collectAsStateWithLifecycle()

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var isCallScreenMinimized by rememberSaveable { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onContactsPermissionUpdated(granted)
    }

    val runtimeStartupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        results[Manifest.permission.RECORD_AUDIO]?.let { hasMicPermission = it }
        results[Manifest.permission.READ_CONTACTS]?.let { viewModel.onContactsPermissionUpdated(it) }
    }

    // Start SIP foreground service or engine according to user preference
    LaunchedEffect(settings.backgroundServiceEnabled) {
        if (settings.backgroundServiceEnabled) {
            runCatching { SipForegroundService.start(context) }
                .onFailure { viewModel.sipEngine.startEngine() }
        } else {
            runCatching { SipForegroundService.stop(context) }
            viewModel.sipEngine.startEngine()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.uiMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Reset minimization whenever a new call arrives or ends
    LaunchedEffect(activeCallState.callId, activeCallState.phase) {
        if (!activeCallState.hasActiveSession || activeCallState.phase == CallPhase.IncomingRinging) {
            isCallScreenMinimized = false
        }
    }

    // Request essential VoIP permissions after onboarding completes
    LaunchedEffect(settings.onboardingCompleted) {
        if (settings.onboardingCompleted) {
            val needed = buildList {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    add(Manifest.permission.RECORD_AUDIO)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
                ) {
                    add(Manifest.permission.BLUETOOTH_CONNECT)
                }
            }
            if (needed.isNotEmpty()) {
                runtimeStartupLauncher.launch(needed.toTypedArray())
            }
        }
    }

    // Full-screen Incoming Call or Active Call overlay takes precedence when active & not minimized
    if (activeCallState.phase == CallPhase.IncomingRinging) {
        IncomingCallScreen(
            callState = activeCallState,
            onAccept = {
                if (!hasMicPermission) {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
                viewModel.acceptCall()
            },
            onDecline = viewModel::rejectCall
        )
        return
    }

    if (activeCallState.hasActiveSession && !isCallScreenMinimized) {
        ActiveCallScreen(
            callState = activeCallState,
            onToggleMute = viewModel::toggleMute,
            onToggleHold = viewModel::toggleHold,
            onSelectAudioRoute = viewModel::selectAudioRoute,
            onSendDtmf = viewModel::sendDtmf,
            onEndCall = viewModel::endCall,
            onMinimize = { isCallScreenMinimized = true }
        )
        return
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isTopLevelRoute = TOP_LEVEL_TABS.any { tab ->
        currentDestination?.hasRoute(tab.route::class) == true
    }

    val navigateToTopLevel: (CodeCloudRoute) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    var pendingAskNumber by remember { mutableStateOf<String?>(null) }
    var pendingSimNumber by remember { mutableStateOf<String?>(null) }
    val callPhoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val num = pendingSimNumber; pendingSimNumber = null
        if (num != null) {
            val clean = num.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
            val intent = if (granted) Intent(Intent.ACTION_CALL, Uri.parse("tel:$clean"))
                else Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
            runCatching { context.startActivity(intent) }
        }
    }
    val placeSimCall: (String) -> Unit = { number ->
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE)
            == PackageManager.PERMISSION_GRANTED) {
            val clean = number.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
            runCatching { context.startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:$clean"))) }
                .onFailure { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))) } }
        } else {
            pendingSimNumber = number
            callPhoneLauncher.launch(Manifest.permission.CALL_PHONE)
        }
    }
    val placeSipCall: (String) -> Unit = { number ->
        if (!hasMicPermission) micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        viewModel.placeCall(number)
    }
    val initiateCallWithPermissionCheck: (String) -> Unit = { number ->
        if (number.isNotBlank()) {
            when {
                settings.askBeforeCall -> pendingAskNumber = number
                settings.defaultCallMode == "SIM" -> placeSimCall(number)
                else -> placeSipCall(number)
            }
        }
    }
    pendingAskNumber?.let { number ->
        AlertDialog(
            onDismissRequest = { pendingAskNumber = null },
            title = { Text("Call with") },
            text = { Text(number) },
            confirmButton = {
                TextButton(onClick = { pendingAskNumber = null; placeSipCall(number) }) { Text("SIP") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { pendingAskNumber = null; placeSimCall(number) }) { Text("SIM") }
                    TextButton(onClick = { pendingAskNumber = null }) { Text("Cancel") }
                }
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (isTopLevelRoute && !useNavigationRail) {
                  Column {
                    Text(
                        text = "Developed By: Sojib Khan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 2.dp)
                    )
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        TOP_LEVEL_TABS.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                  }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isTopLevelRoute && useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        TOP_LEVEL_TABS.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    // Persistent return-to-call banner if user minimized an ongoing call
                    if (activeCallState.hasActiveSession && isCallScreenMinimized) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isCallScreenMinimized = false }
                                .testTag("return_to_call_banner"),
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.PhoneInTalk,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Active Call • ${activeCallState.remoteDisplayName}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = SipUriFormatter.formatDuration(activeCallState.durationSeconds),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        NavHost(
                            navController = navController,
                            startDestination = CodeCloudRoute.Splash
                        ) {
                            composable<CodeCloudRoute.Splash> {
                                SplashScreen(
                                    onboardingCompleted = settings.onboardingCompleted,
                                    onNavigateNext = { goToOnboarding ->
                                        val dest = if (goToOnboarding) {
                                            CodeCloudRoute.Onboarding
                                        } else {
                                            CodeCloudRoute.Dialer
                                        }
                                        navController.navigate(dest) {
                                            popUpTo<CodeCloudRoute.Splash> { inclusive = true }
                                        }
                                    }
                                )
                            }

                            composable<CodeCloudRoute.Onboarding> {
                                OnboardingScreen(
                                    onSetupAccount = {
                                        viewModel.markOnboardingCompleted()
                                        navController.navigate(CodeCloudRoute.Dialer) {
                                            popUpTo<CodeCloudRoute.Onboarding> { inclusive = true }
                                        }
                                        navController.navigate(CodeCloudRoute.AccountSetup(null))
                                    },
                                    onContinueToDialer = {
                                        viewModel.markOnboardingCompleted()
                                        navController.navigate(CodeCloudRoute.Dialer) {
                                            popUpTo<CodeCloudRoute.Onboarding> { inclusive = true }
                                        }
                                    }
                                )
                            }

                            composable<CodeCloudRoute.Dialer> {
                                DialerScreen(
                                    dialerInput = dialerInput,
                                    accounts = accounts,
                                    selectedAccountId = selectedAccountId,
                                    registrationStates = registrationStates,
                                    suggestions = suggestions,
                                    hasMicPermission = hasMicPermission,
                                    callErrorMessage = callErrorBanner,
                                    onInputChange = viewModel::setDialerInput,
                                    onAppendChar = viewModel::appendDialChar,
                                    onBackspace = viewModel::backspaceDialer,
                                    onClearInput = viewModel::clearDialer,
                                    onSelectAccount = viewModel::selectOutgoingAccount,
                                    onCallClick = initiateCallWithPermissionCheck,
                                    onRequestMicPermission = {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    },
                                    onOpenAccounts = { navController.navigate(CodeCloudRoute.Accounts) },
                                    onOpenFavorites = { navController.navigate(CodeCloudRoute.Favorites) },
                                    onRefreshRegistration = viewModel::refreshRegistration,
                                    onDismissCallError = viewModel::clearCallError
                                )
                            }

                            composable<CodeCloudRoute.Contacts> {
                                ContactsScreen(
                                    contacts = contacts,
                                    searchQuery = contactsSearch,
                                    hasContactsPermission = hasContactsPermission,
                                    onSearchChange = viewModel::updateContactsSearch,
                                    onRequestPermission = {
                                        contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                    },
                                    onCallNumber = initiateCallWithPermissionCheck,
                                    onOpenContactDetails = { key ->
                                        navController.navigate(CodeCloudRoute.ContactDetails(key))
                                    },
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onAddManualContact = viewModel::addManualContact,
                                    onOpenFavorites = { navController.navigate(CodeCloudRoute.Favorites) }
                                )
                            }

                            composable<CodeCloudRoute.Favorites> {
                                FavoritesScreen(
                                    favorites = favorites,
                                    onBack = { navController.popBackStack() },
                                    onCallNumber = initiateCallWithPermissionCheck,
                                    onOpenContactDetails = { key ->
                                        navController.navigate(CodeCloudRoute.ContactDetails(key))
                                    },
                                    onToggleFavorite = viewModel::toggleFavorite
                                )
                            }

                            composable<CodeCloudRoute.ContactDetails> { backStackEntry ->
                                val route = backStackEntry.toRoute<CodeCloudRoute.ContactDetails>()
                                val contact = allContacts.firstOrNull { it.contactKey == route.contactKey }
                                    ?: favorites.firstOrNull { it.contactKey == route.contactKey }
                                ContactDetailScreen(
                                    contact = contact,
                                    onBack = { navController.popBackStack() },
                                    onCallNumber = initiateCallWithPermissionCheck,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onDeleteManualContact = viewModel::deleteManualContact
                                )
                            }

                            composable<CodeCloudRoute.Recents> {
                                RecentsScreen(
                                    calls = recentCalls,
                                    searchQuery = recentsSearch,
                                    activeFilter = recentsFilter,
                                    onSearchChange = viewModel::updateRecentsSearch,
                                    onFilterChange = viewModel::setRecentsFilter,
                                    onCallBack = { item ->
                                        initiateCallWithPermissionCheck(item.remoteNumber)
                                    },
                                    onDeleteItem = viewModel::deleteCallHistoryItem,
                                    onClearAll = viewModel::clearCallHistory
                                )
                            }

                            composable<CodeCloudRoute.Accounts> {
                                AccountsScreen(
                                    accounts = accounts,
                                    registrationStates = registrationStates,
                                    onBack = { navController.popBackStack() },
                                    onAddAccount = { navController.navigate(CodeCloudRoute.AccountSetup(null)) },
                                    onEditAccount = { id -> navController.navigate(CodeCloudRoute.AccountSetup(id)) },
                                    onSetDefault = viewModel::setDefaultAccount,
                                    onToggleEnabled = viewModel::setAccountEnabled,
                                    onDeleteAccount = viewModel::deleteAccount,
                                    onRefreshAll = viewModel::refreshRegistration
                                )
                            }

                            composable<CodeCloudRoute.AccountSetup> { backStackEntry ->
                                val route = backStackEntry.toRoute<CodeCloudRoute.AccountSetup>()
                                AccountSetupScreen(
                                    editingAccountId = route.accountId,
                                    loadAccount = viewModel::loadAccountForEdit,
                                    onValidate = viewModel::validateAccountInput,
                                    onSave = { id, displayName, username, password, domain, port, transport, proxy, outboundProxy, isEnabled, isDefault, expiresSeconds ->
                                        viewModel.saveAccount(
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
                                            expiresSeconds = expiresSeconds
                                        ) {
                                            navController.popBackStack()
                                        }
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable<CodeCloudRoute.Settings> {
                                SettingsScreen(
                                    settings = settings,
                                    accountCount = accounts.size,
                                    onUpdateSettings = viewModel::updateSettings,
                                    onOpenAccounts = { navController.navigate(CodeCloudRoute.Accounts) },
                                    onOpenAbout = { navController.navigate(CodeCloudRoute.About) }
                                )
                            }

                            composable<CodeCloudRoute.About> {
                                AboutScreen(
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
