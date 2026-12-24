package bd.codecloud.dial

import android.Manifest
import android.app.Application
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.CallLog
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

class DialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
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
            Manifest.permission.READ_PHONE_STATE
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
            primary = Color(0xFF4FC3F7), background = Color(0xFF0E1420),
            surface = Color(0xFF182233), onBackground = Color(0xFFECEFF1),
            onSurface = Color(0xFFECEFF1)
        ) else lightColorScheme(
            primary = Color(0xFF1565C0), background = Color(0xFFF6F9FC),
            surface = Color.White, onBackground = Color(0xFF10202E),
            onSurface = Color(0xFF10202E)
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
    var splash by remember { mutableStateOf(true) }
    val regState by Sip.regState.collectAsState()
    val sipCall by Sip.callUi.collectAsState()
    val simCall by SimCalls.ui.collectAsState()

    val account = remember(accountsVersion) { prefs.activeAccount() }
    LaunchedEffect(Unit) { delay(900); splash = false }

    fun placeCall(number: String, useSip: Boolean) {
        if (number.isBlank()) return
        if (useSip) {
            val account = prefs.activeAccount()
            if (account == null) {
                Toast.makeText(context, "আগে Balances থেকে SIP account যোগ কর", Toast.LENGTH_LONG).show()
                tab = 3
                return
            }
            if (!Sip.call(context, number, account.server)) {
                Toast.makeText(context, "SIP call শুরু হয়নি", Toast.LENGTH_LONG).show()
            }
        } else {
            if (!SimCalls.isDefaultDialer(context)) {
                Toast.makeText(
                    context,
                    "SIM কল অ্যাপের ভেতরে পেতে CodeCloud.BD Dial-কে default dialer কর",
                    Toast.LENGTH_LONG
                ).show()
            }
            SimCalls.placeCall(context, number)
        }
    }

    fun requestCall(number: String) {
        if (number.isBlank()) return
        if (prefs.askBeforeCall) askNumber = number else placeCall(number, prefs.defaultSip)
    }

    if (splash) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF0D47A1), Color(0xFF00897B)))
            ),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(92.dp).clip(CircleShape).background(Color.White),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.Phone, null, tint = Color(0xFF1565C0), modifier = Modifier.size(48.dp)) }
                Spacer(Modifier.size(16.dp))
                Text("CodeCloud.BD Dial", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("SIM + SIP Calling", color = Color(0xFFB3E5FC), fontSize = 14.sp)
            }
        }
        return
    }

    if (sipCall.active) {
        SipCallScreen(sipCall)
        return
    }
    if (simCall.active) {
        SimCallScreen(simCall)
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
                            "CodeCloud.BD ",
                            fontWeight = FontWeight.Bold, fontSize = 21.sp,
                            color = Color(0xFF00897B)
                        )
                        Text(
                            "Dial", fontWeight = FontWeight.Bold, fontSize = 21.sp,
                            color = MaterialTheme.colorScheme.primary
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
                }
                if (prefs.headerImage.isNotBlank()) {
                    AsyncImage(
                        model = prefs.headerImage, contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(38.dp).clip(CircleShape)
                    )
                    Spacer(Modifier.size(8.dp))
                }
                // Green balance pill like reference
                Row(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(Color(0xFF00ACC1), Color(0xFF00C853))))
                        .clickable { tab = 3 }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color.White))
                    Spacer(Modifier.size(6.dp))
                    Text(
                        if (account?.balance != null)
                            "৳${"%.2f".format(account.balance)} • ${account.minutes ?: 0} min"
                        else "Balance",
                        color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold
                    )
                }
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
                    NavigationBarItem(tab == 0, { tab = 0 }, { Icon(Icons.Filled.History, null) }, label = { Text("History") })
                    NavigationBarItem(tab == 1, { tab = 1 }, { Icon(Icons.Filled.Dialpad, null) }, label = { Text("Dial") })
                    NavigationBarItem(tab == 2, { tab = 2 }, { Icon(Icons.Filled.Contacts, null) }, label = { Text("Contacts") })
                    NavigationBarItem(tab == 3, { tab = 3 }, { Icon(Icons.Filled.AccountBalanceWallet, null) }, label = { Text("Balances") })
                    NavigationBarItem(tab == 4, { tab = 4 }, { Icon(Icons.Filled.Settings, null) }, label = { Text("Settings") })
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                0 -> HistoryTab(prefs, favorites) { requestCall(it) }
                1 -> DialerTab(dialNumber, { dialNumber = it }) { requestCall(dialNumber) }
                2 -> ContactsTab(favorites, { num ->
                    favorites = if (num in favorites) favorites - num else favorites + num
                    prefs.favorites = favorites
                }) { requestCall(it) }
                3 -> BalancesTab(prefs) { accountsVersion++ }
                else -> SettingsTab(prefs, themeMode, onTheme) { accountsVersion++ }
            }
        }
    }

    askNumber?.let { number ->
        AlertDialog(
            onDismissRequest = { askNumber = null },
            title = { Text("কল করবি কোনটা দিয়ে?") },
            text = { Text(number) },
            confirmButton = {
                Button(onClick = { askNumber = null; placeCall(number, true) }) {
                    Icon(Icons.Filled.Phone, null); Spacer(Modifier.size(6.dp)); Text("SIP")
                }
            },
            dismissButton = {
                TextButton(onClick = { askNumber = null; placeCall(number, false) }) {
                    Icon(Icons.Filled.SimCard, null); Spacer(Modifier.size(6.dp)); Text("SIM")
                }
            }
        )
    }
}
