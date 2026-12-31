package bd.codecloud.dial

import android.Manifest
import android.app.Application
import android.content.Intent
import android.os.Build
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.CallLog
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

class DialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Diag.init(this)
        Diag.log("app", "Dristy Dialer started")
        val prefs = Prefs(this)
        Sip.onCallEnded = { number, incoming, connected, duration ->
            val type = when {
                incoming && !connected -> CallLog.Calls.MISSED_TYPE
                incoming -> CallLog.Calls.INCOMING_TYPE
                else -> CallLog.Calls.OUTGOING_TYPE
            }
            prefs.addSipHistory(
                HistoryItem("", number, type, System.currentTimeMillis(), duration, "SIP")
            )
        }
        val accounts = prefs.accounts
        if (accounts.isNotEmpty()) {
            runCatching { Sip.registerAll(this, accounts, prefs.activeAccountId) }
        }
    }
}

class MainActivity : ComponentActivity() {
    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val perms = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.WRITE_CALL_LOG,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.ANSWER_PHONE_CALLS,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.CAMERA
        )
        if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
        permissionLauncher.launch(perms.toTypedArray())

        val initialNumber = intent?.data?.schemeSpecificPart ?: ""
        setContent { DialApp(initialNumber) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}

@Composable
fun DialApp(initialNumber: String) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    var themeMode by remember { mutableIntStateOf(prefs.themeMode) }
    val dark = when (themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) darkColorScheme(
            primary = Color(0xFFE3B341), onPrimary = Color(0xFF0A1628),
            secondary = Color(0xFFC9A227), background = Color(0xFF0A1628),
            surface = Color(0xFF13263F), onBackground = Color(0xFFF5EFE0),
            onSurface = Color(0xFFF5EFE0)
        ) else lightColorScheme(
            primary = Color(0xFF0F2340), onPrimary = Color(0xFFF5EFE0),
            secondary = Color(0xFFC9A227), background = Color(0xFFF7F3E8),
            surface = Color.White, onBackground = Color(0xFF0F2340),
            onSurface = Color(0xFF0F2340)
        )
    ) {
        App(prefs, initialNumber, themeMode) { mode ->
            themeMode = mode; prefs.themeMode = mode
        }
    }
}

@Composable
fun App(prefs: Prefs, initialNumber: String, themeMode: Int, onTheme: (Int) -> Unit) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) } // 0 History first
    var dialNumber by remember { mutableStateOf(initialNumber) }
    var askNumber by remember { mutableStateOf<String?>(null) }
    var favorites by remember { mutableStateOf(prefs.favorites) }
    var accountsVersion by remember { mutableIntStateOf(0) }
    var overlay by remember { mutableStateOf<String?>(null) } // settings | accounts | diagnostics
    var splash by remember { mutableStateOf(true) }
    val regState by Sip.regState.collectAsState()
    val sipCall by Sip.callUi.collectAsState()
    val simCall by SimCalls.ui.collectAsState()

    val account = remember(accountsVersion) { prefs.activeAccount() }
    LaunchedEffect(Unit) { delay(900); splash = false }

    fun placeCall(
        number: String, useSip: Boolean,
        subscriptionId: Int? = null, sipAccount: SipAccount? = null, video: Boolean = false
    ) {
        if (number.isBlank()) {
            Toast.makeText(context, "আগে নম্বর লেখ", Toast.LENGTH_SHORT).show()
            return
        }
        if (useSip) {
            val account = sipAccount ?: prefs.activeAccount()
            if (account == null) {
                Toast.makeText(context, "আগে Settings থেকে SIP account যোগ কর", Toast.LENGTH_LONG).show()
                overlay = "accounts"
                return
            }
            if (account.id != prefs.activeAccountId) {
                prefs.activeAccountId = account.id
                accountsVersion++
            }
            if (!Sip.call(context, number, account, video)) {
                Toast.makeText(context, "SIP call শুরু হয়নি", Toast.LENGTH_LONG).show()
            }
        } else {
            if (!SimCalls.isDefaultDialer(context)) {
                Toast.makeText(
                    context,
                    "SIM কল অ্যাপের ভেতরে পেতে Dristy Dialer-কে default dialer কর",
                    Toast.LENGTH_LONG
                ).show()
            }
            SimCalls.placeCall(context, number, subscriptionId)
        }
    }

    fun requestCall(number: String) {
        if (number.isBlank()) return
        if (prefs.askBeforeCall) askNumber = number else placeCall(number, prefs.defaultSip)
    }

    if (splash) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF0A1628), Color(0xFF0F2340)))
            ),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(92.dp).clip(CircleShape).background(Color.White),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.Phone, null, tint = Color(0xFFC9A227), modifier = Modifier.size(48.dp)) }
                Spacer(Modifier.size(16.dp))
                Text("Dristy Dialer", color = Color(0xFFE3B341), fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text("SIM + SIP Calling • by CodeCloud.BD", color = Color(0xFFF5EFE0), fontSize = 14.sp)
                Spacer(Modifier.size(10.dp))
                Text("Developed By: Sojib Khan", color = Color(0xFFC9A227), fontSize = 12.sp)
            }
        }
        return
    }

    if (sipCall.active) {
        SipCallScreen(sipCall, prefs)
        return
    }
    if (simCall.active) {
        SimCallScreen(simCall, prefs)
        return
    }

    Scaffold(
        topBar = {
            Row(
                Modifier.fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Dristy ",
                            fontWeight = FontWeight.Bold, fontSize = 22.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            "Dialer", fontWeight = FontWeight.Bold, fontSize = 22.sp,
                            color = Color(0xFFC9A227)
                        )
                    }
                    Text(
                        when (regState) {
                            RegState.REGISTERED -> "SIP • Registered"
                            RegState.REGISTERING -> "SIP • Registering…"
                            RegState.FAILED -> "SIP • Failed"
                            RegState.OFFLINE -> "SIP • Offline"
                        },
                        fontSize = 11.sp,
                        color = if (regState == RegState.REGISTERED) Color(0xFF2E7D32) else Color.Gray
                    )
                    Text("by CodeCloud.BD", fontSize = 10.sp, color = Color(0xFFC9A227))
                }
                if (prefs.headerImage.isNotBlank()) {
                    val headerBitmap = remember(prefs.headerImage) {
                        runCatching {
                            context.contentResolver
                                .openInputStream(Uri.parse(prefs.headerImage))
                                ?.use { BitmapFactory.decodeStream(it) }
                        }.getOrNull()
                    }
                    if (headerBitmap != null) {
                        Image(
                            bitmap = headerBitmap.asImageBitmap(), contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(38.dp).clip(CircleShape)
                        )
                        Spacer(Modifier.size(8.dp))
                    }
                }
                // Navy/gold balance pill; dot shows live SIP registration state
                Row(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(Color(0xFF0F2340), Color(0xFFC9A227))))
                        .clickable { overlay = "accounts" }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(8.dp).clip(CircleShape).background(
                            when (regState) {
                                RegState.REGISTERED -> Color(0xFF2ECC71)
                                RegState.REGISTERING -> Color(0xFFE3B341)
                                RegState.FAILED -> Color(0xFFE53935)
                                RegState.OFFLINE -> Color.Gray
                            }
                        )
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        if (account?.balance != null)
                            "৳${"%.2f".format(account.balance)} • ${account.minutes ?: 0} min"
                        else "Balance",
                        color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.size(6.dp))
                Box(
                    Modifier.size(40.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { overlay = "settings" },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.Settings, "Settings", tint = Color(0xFFC9A227)) }
            }
        },
        bottomBar = {
            Column {
                Text(
                    "Developed By: Sojib Khan",
                    fontSize = 10.sp, color = Color.Gray, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface).padding(top = 2.dp)
                )
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    NavigationBarItem(tab == 0 && overlay == null, { tab = 0; overlay = null }, { Icon(Icons.Filled.History, null) }, label = { Text("History") })
                    NavigationBarItem(tab == 1 && overlay == null, { tab = 1; overlay = null }, { Icon(Icons.Filled.Contacts, null) }, label = { Text("Contacts") })
                    NavigationBarItem(tab == 2 && overlay == null, { tab = 2; overlay = null }, { Icon(Icons.Filled.Dialpad, null) }, label = { Text("Keypad") })
                    NavigationBarItem(tab == 3 && overlay == null, { tab = 3; overlay = null }, { Icon(Icons.Filled.FiberManualRecord, null) }, label = { Text("Recordings") })
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (overlay) {
                "settings" -> Column(Modifier.fillMaxSize()) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp)) {
                        Box(Modifier.size(40.dp).clip(CircleShape).clickable { overlay = null },
                            contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.ArrowBack, "Back", tint = Color(0xFFC9A227))
                        }
                        Text("Settings", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    }
                    SettingsTab(prefs, themeMode, onTheme, { overlay = "accounts" }, { overlay = "diagnostics" }) { accountsVersion++ }
                }
                "accounts" -> Column(Modifier.fillMaxSize()) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp)) {
                        Box(Modifier.size(40.dp).clip(CircleShape).clickable { overlay = "settings" },
                            contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.ArrowBack, "Back", tint = Color(0xFFC9A227))
                        }
                        Text("SIP Accounts & Balance", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    }
                    BalancesTab(prefs) { accountsVersion++ }
                }
                "diagnostics" -> DiagnosticsScreen(prefs) { overlay = "settings" }
                else -> when (tab) {
                    0 -> HistoryTab(prefs, favorites) { requestCall(it) }
                    1 -> ContactsTab(
                        favorites,
                        { num ->
                            favorites = if (num in favorites) favorites - num else favorites + num
                            prefs.favorites = favorites
                        },
                        { requestCall(it) }
                    ) { number, useSip, video -> placeCall(number, useSip, video = video) }
                    2 -> DialerTab(
                        prefs, dialNumber, { dialNumber = it },
                        { useSip -> placeCall(dialNumber, useSip) },
                        { placeCall(dialNumber, useSip = true, video = true) },
                        { overlay = "accounts" }
                    )
                    else -> RecordingsTab()
                }
            }
        }
    }

    askNumber?.let { number ->
        MakeCallsWithSheet(
            prefs = prefs,
            number = number,
            onDismiss = { askNumber = null },
            onPickSim = { subscriptionId ->
                askNumber = null
                placeCall(number, useSip = false, subscriptionId = subscriptionId)
            },
            onPickSip = { account, video ->
                askNumber = null
                placeCall(number, useSip = true, sipAccount = account, video = video)
            }
        )
    }
}
