package bd.codecloud.dial

import android.content.Context
import android.media.AudioManager
import android.provider.CallLog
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
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CallMade
import androidx.compose.material.icons.filled.CallMissed
import androidx.compose.material.icons.filled.CallReceived
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val Blue = Color(0xFF1565C0)
val LightBlue = Color(0xFFE3F2FD)

@Composable
fun Avatar(name: String) {
    Box(
        Modifier.size(46.dp).clip(CircleShape).background(LightBlue),
        contentAlignment = Alignment.Center
    ) {
        val letter = name.trim().firstOrNull()?.uppercase() ?: ""
        if (letter.isNotEmpty()) Text(letter, color = Blue, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        else Icon(Icons.Filled.Person, null, tint = Blue)
    }
}

@Composable
fun ContactRow(contact: ContactItem, isFav: Boolean, onFav: (() -> Unit)?, onCall: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).clickable { onCall() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(contact.name)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(contact.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(contact.number, color = Color.Gray, fontSize = 13.sp)
            }
            if (onFav != null) {
                IconButton(onClick = onFav) {
                    Icon(
                        if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        null,
                        tint = if (isFav) Color(0xFFE53935) else Color.Gray
                    )
                }
            }
            Box(
                Modifier.size(42.dp).clip(CircleShape).background(Color(0xFF2E7D32)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.Call, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
        }
    }
}

@Composable
fun DialerTab(number: String, onNumber: (String) -> Unit, onCall: () -> Unit) {
    val context = LocalContext.current
    var contacts by remember { mutableStateOf<List<ContactItem>>(emptyList()) }
    LaunchedEffect(Unit) {
        contacts = withContext(Dispatchers.IO) { loadContacts(context) }
    }
    val matches = remember(number, contacts) {
        if (number.length < 2) emptyList()
        else contacts.filter {
            it.number.replace(" ", "").contains(number) ||
                it.name.contains(number, ignoreCase = true)
        }.take(3)
    }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        matches.forEach { c ->
            ContactRow(c, false, null) { onNumber(c.number) }
        }
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                number.ifEmpty { "নম্বর লেখ" },
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = if (number.isEmpty()) Color.LightGray else Color.Black,
                modifier = Modifier.weight(1f)
            )
            if (number.isNotEmpty()) {
                IconButton(onClick = { onNumber(number.dropLast(1)) }) {
                    Icon(Icons.Filled.Backspace, null, tint = Color.Gray)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        val keys = listOf(
            listOf("1", "2", "3"), listOf("4", "5", "6"),
            listOf("7", "8", "9"), listOf("*", "0", "#")
        )
        keys.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                row.forEach { key ->
                    Box(
                        Modifier.size(72.dp).clip(CircleShape).background(Color.White)
                            .clickable { onNumber(number + key) },
                        contentAlignment = Alignment.Center
                    ) { Text(key, fontSize = 28.sp, fontWeight = FontWeight.Medium) }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(68.dp).clip(CircleShape).background(Color(0xFF2E7D32))
                    .clickable { onCall() },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.Call, null, tint = Color.White, modifier = Modifier.size(30.dp)) }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
fun HistoryTab(onCall: (String) -> Unit) {
    val context = LocalContext.current
    var history by remember { mutableStateOf<List<HistoryItem>>(emptyList()) }
    var filter by remember { mutableStateOf(0) } // 0 all 1 in 2 out 3 missed
    LaunchedEffect(Unit) {
        history = withContext(Dispatchers.IO) { loadHistory(context) }
    }
    val shown = history.filter {
        when (filter) {
            1 -> it.type == CallLog.Calls.INCOMING_TYPE
            2 -> it.type == CallLog.Calls.OUTGOING_TYPE
            3 -> it.type == CallLog.Calls.MISSED_TYPE
            else -> true
        }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("All", "Incoming", "Outgoing", "Missed").forEachIndexed { i, label ->
                val selected = filter == i
                Box(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(if (selected) Blue else Color.White)
                        .clickable { filter = i }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(label, color = if (selected) Color.White else Color.Black, fontSize = 13.sp)
                }
            }
        }
        if (shown.isEmpty()) {
            Text("কোনো হিস্ট্রি নাই", color = Color.Gray, modifier = Modifier.padding(24.dp))
        }
        LazyColumn {
            items(shown) { item ->
                Card(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                        .clickable { onCall(item.number) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(item.name.ifEmpty { item.number })
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                item.name.ifEmpty { item.number },
                                fontWeight = FontWeight.Bold,
                                color = if (item.type == CallLog.Calls.MISSED_TYPE) Color(0xFFE53935) else Color.Black
                            )
                            val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH)
                            Text(
                                "${item.number} • ${fmt.format(Date(item.date))}" +
                                    if (item.duration > 0) " • ${item.duration / 60}m ${item.duration % 60}s" else "",
                                color = Color.Gray, fontSize = 12.sp
                            )
                        }
                        Icon(
                            when (item.type) {
                                CallLog.Calls.INCOMING_TYPE -> Icons.Filled.CallReceived
                                CallLog.Calls.OUTGOING_TYPE -> Icons.Filled.CallMade
                                CallLog.Calls.MISSED_TYPE -> Icons.Filled.CallMissed
                                else -> Icons.Filled.Call
                            },
                            null,
                            tint = if (item.type == CallLog.Calls.MISSED_TYPE) Color(0xFFE53935) else Blue
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ContactsTab(favorites: Set<String>, onToggleFav: (String) -> Unit, onCall: (String) -> Unit) {
    val context = LocalContext.current
    var contacts by remember { mutableStateOf<List<ContactItem>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        contacts = withContext(Dispatchers.IO) { loadContacts(context) }
    }
    val shown = contacts.filter {
        query.isEmpty() || it.name.contains(query, true) || it.number.contains(query)
    }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            placeholder = { Text("Search contacts") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            singleLine = true,
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth().padding(12.dp)
        )
        if (shown.isEmpty()) Text("কন্টাক্ট পাওয়া যায়নি", color = Color.Gray, modifier = Modifier.padding(24.dp))
        LazyColumn {
            items(shown) { c ->
                ContactRow(c, c.number in favorites, { onToggleFav(c.number) }) { onCall(c.number) }
            }
        }
    }
}

@Composable
fun FavoritesTab(favorites: Set<String>, onCall: (String) -> Unit) {
    val context = LocalContext.current
    var contacts by remember { mutableStateOf<List<ContactItem>>(emptyList()) }
    LaunchedEffect(Unit) {
        contacts = withContext(Dispatchers.IO) { loadContacts(context) }
    }
    val favs = contacts.filter { it.number in favorites }
    Column(Modifier.fillMaxSize()) {
        if (favs.isEmpty()) {
            Text("ফেভারিট নাই — Contacts থেকে ♥ দে", color = Color.Gray, modifier = Modifier.padding(24.dp))
        }
        LazyColumn {
            items(favs) { c -> ContactRow(c, true, null) { onCall(c.number) } }
        }
    }
}

@Composable
fun SettingsTab(prefs: Prefs) {
    val context = LocalContext.current
    var server by remember { mutableStateOf(prefs.server) }
    var username by remember { mutableStateOf(prefs.username) }
    var password by remember { mutableStateOf(prefs.password) }
    var transport by remember { mutableStateOf(prefs.transport) }
    var ask by remember { mutableStateOf(prefs.askBeforeCall) }
    var defaultSip by remember { mutableStateOf(prefs.defaultSip) }
    val regState by Sip.regState.collectAsState()
    val regMessage by Sip.regMessage.collectAsState()

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("SIP Account", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(server, { server = it }, label = { Text("SIP Server (sip.example.com)") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(username, { username = it }, label = { Text("Username") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(password, { password = it }, label = { Text("Password") },
                singleLine = true, visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("UDP", "TCP", "TLS").forEach { t ->
                    val selected = transport == t
                    Box(
                        Modifier.clip(RoundedCornerShape(50))
                            .background(if (selected) Blue else Color.White)
                            .clickable { transport = t }
                            .padding(horizontal = 18.dp, vertical = 8.dp)
                    ) { Text(t, color = if (selected) Color.White else Color.Black) }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Status: " + when (regState) {
                    RegState.REGISTERED -> "Registered ✓"
                    RegState.REGISTERING -> "Registering…"
                    RegState.FAILED -> "Failed ${if (regMessage.isNotEmpty()) "($regMessage)" else ""}"
                    RegState.OFFLINE -> "Offline"
                },
                color = if (regState == RegState.REGISTERED) Color(0xFF2E7D32) else Color.Gray
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    prefs.server = server.trim(); prefs.username = username.trim()
                    prefs.password = password; prefs.transport = transport
                    Sip.register(context, server, username, password, transport)
                }) { Text("Save & Register") }
                TextButton(onClick = { Sip.unregister(context) }) { Text("Unregister") }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Ask Before Call", fontWeight = FontWeight.Bold)
                            Text("প্রতি কলে SIM নাকি SIP জিজ্ঞেস করবে", color = Color.Gray, fontSize = 12.sp)
                        }
                        Switch(ask, { ask = it; prefs.askBeforeCall = it })
                    }
                    if (!ask) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Default: SIP", fontWeight = FontWeight.Bold)
                                Text("বন্ধ থাকলে SIM দিয়ে কল যাবে", color = Color.Gray, fontSize = 12.sp)
                            }
                            Switch(defaultSip, { defaultSip = it; prefs.defaultSip = it })
                        }
                    }
                }
            }
        }
        item {
            Text(
                "CodeCloud.BD Dial • SIM + SIP\nDeveloped By: Sojib Khan",
                color = Color.Gray, fontSize = 12.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun CallScreen(callUi: CallUi) {
    val context = LocalContext.current
    var muted by remember { mutableStateOf(false) }
    var speaker by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(callUi.connected) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val seconds = if (callUi.startedAt > 0) ((now - callUi.startedAt) / 1000).coerceAtLeast(0) else 0
    Column(
        Modifier.fillMaxSize().background(Color(0xFF0D2137)).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(60.dp))
        Box(
            Modifier.size(110.dp).clip(CircleShape).background(LightBlue),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Filled.Person, null, tint = Blue, modifier = Modifier.size(56.dp)) }
        Spacer(Modifier.height(20.dp))
        Text(callUi.number, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            when {
                callUi.incoming && !callUi.connected -> "Incoming SIP call…"
                callUi.connected -> String.format(Locale.ENGLISH, "%02d:%02d", seconds / 60, seconds % 60)
                else -> "Calling via SIP…"
            },
            color = Color(0xFFB0BEC5), fontSize = 16.sp
        )
        Spacer(Modifier.weight(1f))
        if (callUi.connected || !callUi.incoming) {
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(60.dp).clip(CircleShape)
                            .background(if (muted) Blue else Color(0xFF37474F))
                            .clickable { muted = !muted; Sip.setMic(!muted) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(if (muted) Icons.Filled.MicOff else Icons.Filled.Mic, null, tint = Color.White)
                    }
                    Text("Mute", color = Color.White, fontSize = 12.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(60.dp).clip(CircleShape)
                            .background(if (speaker) Blue else Color(0xFF37474F))
                            .clickable {
                                speaker = !speaker
                                val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                                @Suppress("DEPRECATION")
                                am.isSpeakerphoneOn = speaker
                            },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Filled.VolumeUp, null, tint = Color.White) }
                    Text("Speaker", color = Color.White, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(36.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(48.dp)) {
            if (callUi.incoming && !callUi.connected) {
                Box(
                    Modifier.size(72.dp).clip(CircleShape).background(Color(0xFF2E7D32))
                        .clickable { Sip.answer() },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.Call, null, tint = Color.White, modifier = Modifier.size(32.dp)) }
            }
            Box(
                Modifier.size(72.dp).clip(CircleShape).background(Color(0xFFE53935))
                    .clickable { Sip.hangup() },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.CallEnd, null, tint = Color.White, modifier = Modifier.size(32.dp)) }
        }
        Spacer(Modifier.height(40.dp))
    }
}
