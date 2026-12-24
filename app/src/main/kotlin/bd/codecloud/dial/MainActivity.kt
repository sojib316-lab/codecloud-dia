package bd.codecloud.dial

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.CallLog
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val prefs = Prefs(this)
        if (prefs.server.isNotBlank() && prefs.username.isNotBlank()) {
            runCatching { Sip.register(this, prefs.server, prefs.username, prefs.password, prefs.transport) }
        }
    }
}

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("dial", Context.MODE_PRIVATE)
    var server: String
        get() = sp.getString("server", "") ?: ""
        set(v) = sp.edit().putString("server", v).apply()
    var username: String
        get() = sp.getString("username", "") ?: ""
        set(v) = sp.edit().putString("username", v).apply()
    var password: String
        get() = sp.getString("password", "") ?: ""
        set(v) = sp.edit().putString("password", v).apply()
    var transport: String
        get() = sp.getString("transport", "UDP") ?: "UDP"
        set(v) = sp.edit().putString("transport", v).apply()
    var askBeforeCall: Boolean
        get() = sp.getBoolean("ask", true)
        set(v) = sp.edit().putBoolean("ask", v).apply()
    var defaultSip: Boolean
        get() = sp.getBoolean("defaultSip", true)
        set(v) = sp.edit().putBoolean("defaultSip", v).apply()
    var favorites: Set<String>
        get() = sp.getStringSet("favorites", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("favorites", v).apply()
}

data class ContactItem(val name: String, val number: String)
data class HistoryItem(val name: String, val number: String, val type: Int, val date: Long, val duration: Long)

fun loadContacts(context: Context): List<ContactItem> {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
        != PackageManager.PERMISSION_GRANTED
    ) return emptyList()
    val out = mutableListOf<ContactItem>()
    runCatching {
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            null, null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
        )?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameIdx) ?: continue
                val number = cursor.getString(numIdx) ?: continue
                out.add(ContactItem(name, number))
            }
        }
    }
    return out.distinctBy { it.number.replace(" ", "") }
}

fun loadHistory(context: Context): List<HistoryItem> {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG)
        != PackageManager.PERMISSION_GRANTED
    ) return emptyList()
    val out = mutableListOf<HistoryItem>()
    runCatching {
        context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls.CACHED_NAME, CallLog.Calls.NUMBER, CallLog.Calls.TYPE, CallLog.Calls.DATE, CallLog.Calls.DURATION),
            null, null,
            CallLog.Calls.DATE + " DESC"
        )?.use { cursor ->
            var count = 0
            while (cursor.moveToNext() && count < 200) {
                out.add(
                    HistoryItem(
                        name = cursor.getString(0) ?: "",
                        number = cursor.getString(1) ?: "",
                        type = cursor.getInt(2),
                        date = cursor.getLong(3),
                        duration = cursor.getLong(4)
                    )
                )
                count++
            }
        }
    }
    return out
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
            Manifest.permission.CALL_PHONE
        )
        if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
        permissionLauncher.launch(perms.toTypedArray())

        val initialNumber = intent?.data?.schemeSpecificPart ?: ""
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Color(0xFF1565C0),
                    background = Color(0xFFFFF8F1),
                    surface = Color.White
                )
            ) {
                App(initialNumber)
            }
        }
    }
}

fun simCall(context: Context, number: String) {
    val clean = number.trim()
    if (clean.isEmpty()) return
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE)
        == PackageManager.PERMISSION_GRANTED
    ) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:$clean")))
        }.onFailure {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")))
        }
    } else {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(initialNumber: String) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    var tab by remember { mutableIntStateOf(0) }
    var dialNumber by remember { mutableStateOf(initialNumber) }
    var askNumber by remember { mutableStateOf<String?>(null) }
    var favorites by remember { mutableStateOf(prefs.favorites) }
    val regState by Sip.regState.collectAsState()
    val callUi by Sip.callUi.collectAsState()

    fun placeCall(number: String, useSip: Boolean) {
        if (number.isBlank()) return
        if (useSip) {
            if (prefs.server.isBlank() || prefs.username.isBlank()) {
                Toast.makeText(context, "আগে Settings-এ SIP account বসা", Toast.LENGTH_LONG).show()
                tab = 4
                return
            }
            if (!Sip.call(context, number, prefs.server)) {
                Toast.makeText(context, "SIP call শুরু হয়নি", Toast.LENGTH_LONG).show()
            }
        } else {
            simCall(context, number)
        }
    }

    fun requestCall(number: String) {
        if (number.isBlank()) return
        if (prefs.askBeforeCall) askNumber = number else placeCall(number, prefs.defaultSip)
    }

    if (callUi.active) {
        CallScreen(callUi)
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("CodeCloud.BD Dial", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Text(
                            when (regState) {
                                RegState.REGISTERED -> "SIP • Registered"
                                RegState.REGISTERING -> "SIP • Registering…"
                                RegState.FAILED -> "SIP • Failed"
                                RegState.OFFLINE -> "SIP • Offline"
                            },
                            fontSize = 12.sp,
                            color = if (regState == RegState.REGISTERED) Color(0xFF2E7D32) else Color.Gray
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFFFFF8F1))
            )
        },
        bottomBar = {
            Column {
                Text(
                    "Developed By: Sojib Khan",
                    fontSize = 10.sp,
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().background(Color.White).padding(top = 2.dp)
                )
                NavigationBar(containerColor = Color.White) {
                    NavigationBarItem(tab == 0, { tab = 0 }, { Icon(Icons.Filled.Dialpad, null) }, label = { Text("Dial") })
                    NavigationBarItem(tab == 1, { tab = 1 }, { Icon(Icons.Filled.History, null) }, label = { Text("History") })
                    NavigationBarItem(tab == 2, { tab = 2 }, { Icon(Icons.Filled.Contacts, null) }, label = { Text("Contacts") })
                    NavigationBarItem(tab == 3, { tab = 3 }, { Icon(Icons.Filled.Favorite, null) }, label = { Text("Favorites") })
                    NavigationBarItem(tab == 4, { tab = 4 }, { Icon(Icons.Filled.Settings, null) }, label = { Text("Settings") })
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                0 -> DialerTab(dialNumber, { dialNumber = it }) { requestCall(dialNumber) }
                1 -> HistoryTab { requestCall(it) }
                2 -> ContactsTab(favorites, { num ->
                    favorites = if (num in favorites) favorites - num else favorites + num
                    prefs.favorites = favorites
                }) { requestCall(it) }
                3 -> FavoritesTab(favorites) { requestCall(it) }
                else -> SettingsTab(prefs)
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
