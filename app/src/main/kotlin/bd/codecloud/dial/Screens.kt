package bd.codecloud.dial

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.CallLog
import android.view.SurfaceView
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CallMade
import androidx.compose.material.icons.filled.CallMissed
import androidx.compose.material.icons.filled.CallReceived
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

val Blue = Color(0xFF1B3A5F) // navy
val Teal = Color(0xFFC9A227) // gold accent (legacy name)
val Gold = Color(0xFFC9A227)
val Navy = Color(0xFF0F2340)
val Green = Color(0xFF00A651)
val MissedRed = Color(0xFFE53935)
val AvatarBlue = Color(0xFF0F2340)

@Composable
fun Avatar(name: String, size: Int = 46) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(AvatarBlue),
        contentAlignment = Alignment.Center
    ) {
        val letter = name.trim().firstOrNull()?.uppercase() ?: ""
        if (letter.isNotEmpty() && letter[0].isLetter())
            Text(letter, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size / 2.4).sp)
        else Icon(Icons.Filled.Person, null, tint = Color.White)
    }
}

@Composable
fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(50))
            .background(if (selected) Blue else MaterialTheme.colorScheme.surface)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(label, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
    }
}

@Composable
fun SearchField(value: String, onValue: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value, onValueChange = onValue,
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Filled.Search, null) },
        singleLine = true, shape = RoundedCornerShape(50),
        modifier = modifier
    )
}

/**
 * Premium navy/gold pill: SIP registration dot + active account + balance.
 * Tapping opens SIP Accounts & Balance.
 */
@Composable
fun SipStatusPill(prefs: Prefs, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val regState by Sip.regState.collectAsState()
    val account = remember(prefs.accounts, prefs.activeAccountId) { prefs.activeAccount() }
    val (dot, status) = when (regState) {
        RegState.REGISTERED -> Green to "Registered"
        RegState.REGISTERING -> Gold to "Registering…"
        RegState.FAILED -> MissedRed to "Failed"
        RegState.OFFLINE -> Color.Gray to "Offline"
    }
    Row(
        modifier.clip(RoundedCornerShape(50))
            .background(Brush.horizontalGradient(listOf(Color(0xFF0A1628), Navy, Color(0xFF1B3A5F))))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.size(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (account == null) "SIP • $status — account যোগ কর"
                else "SIP • $status • ${account.name.ifBlank { account.username }}",
                color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                when {
                    account == null -> "Tap করে SIP account সেট কর"
                    account.balance != null ->
                        "৳${"%.2f".format(account.balance)} • ≈ ${account.minutes ?: 0} min • ${account.username}@${account.host}"
                    else -> "${account.username}@${account.host} • balance আনা হয়নি"
                },
                color = Color(0xFFE3B341), fontSize = 11.sp, maxLines = 1
            )
        }
        Icon(Icons.Filled.AccountBalanceWallet, null, tint = Gold, modifier = Modifier.size(20.dp))
        Icon(Icons.Filled.ChevronRight, null, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

fun dayLabel(time: Long): String {
    val cal = Calendar.getInstance()
    val today = cal.get(Calendar.DAY_OF_YEAR); val year = cal.get(Calendar.YEAR)
    cal.timeInMillis = time
    return when {
        cal.get(Calendar.DAY_OF_YEAR) == today && cal.get(Calendar.YEAR) == year -> "Today"
        cal.get(Calendar.DAY_OF_YEAR) == today - 1 && cal.get(Calendar.YEAR) == year -> "Yesterday"
        else -> SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(time))
    }
}

fun durationLabel(sec: Long): String =
    if (sec <= 0) "" else " • ${sec / 60}m ${"%02d".format(sec % 60)}s"

/* ---------------- History (first screen) ---------------- */

@Composable
fun HistoryTab(prefs: Prefs, favorites: Set<String>, onCall: (String) -> Unit) {
    val context = LocalContext.current
    var history by remember { mutableStateOf<List<HistoryItem>>(emptyList()) }
    var contacts by remember { mutableStateOf<List<ContactItem>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") } // All Missed SIP SIM
    var showStats by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            prefs.headerImage = uri.toString()
            Toast.makeText(context, "Header image set", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(reload) {
        val (h, c) = withContext(Dispatchers.IO) {
            (loadHistory(context) + prefs.sipHistory).sortedByDescending { it.date } to loadContacts(context)
        }
        history = h; contacts = c
    }

    val favContacts = contacts.filter { it.number in favorites }
    val shown = history.filter { item ->
        val matchFilter = when (filter) {
            "Missed" -> item.type == CallLog.Calls.MISSED_TYPE
            "SIP" -> item.kind == "SIP"
            "SIM" -> item.kind == "SIM"
            else -> true
        }
        val matchQuery = query.isEmpty() || item.number.contains(query) ||
            item.name.contains(query, true)
        matchFilter && matchQuery
    }
    val grouped = shown.groupBy { dayLabel(it.date) }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SearchField(query, { query = it }, "Search history", Modifier.weight(1f))
            Box(
                Modifier.size(46.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface)
                    .clickable { showStats = true },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.BarChart, "Stats", tint = Blue) }
            Box(
                Modifier.size(46.dp).clip(CircleShape).background(Navy)
                    .clickable { imagePicker.launch("image/*") },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.Image, "Header image", tint = Color.White) }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("All", "Missed", "SIP", "SIM").forEach { f ->
                Chip(f, filter == f) { filter = f }
            }
            Spacer(Modifier.weight(1f))
            Text(
                "Clear all", color = MissedRed, fontSize = 13.sp,
                modifier = Modifier.clickable { confirmClear = true }.padding(6.dp)
            )
        }

        LazyColumn(Modifier.fillMaxSize().padding(top = 6.dp)) {
            if (favContacts.isNotEmpty()) {
                item {
                    Text(
                        "Favorites", color = Blue, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        favContacts.forEach { c ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(64.dp).clickable { onCall(c.number) }
                            ) {
                                Box(contentAlignment = Alignment.BottomEnd) {
                                    Avatar(c.name, 56)
                                    Box(
                                        Modifier.size(18.dp).clip(CircleShape).background(Color(0xFF263238)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Filled.Star, null, tint = Color(0xFFFFC107), modifier = Modifier.size(12.dp))
                                    }
                                }
                                Text(
                                    c.name, fontSize = 12.sp, maxLines = 1,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }
                    Text(
                        "Tap for details • Long-press or swipe to delete",
                        color = Color.Gray, fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }
            if (shown.isEmpty()) {
                item {
                    Text(
                        "কোনো কল হিস্ট্রি নাই", color = Color.Gray,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }
            grouped.forEach { (day, rows) ->
                item {
                    Text(
                        day, color = Blue, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                items(rows) { item -> HistoryRow(item) { onCall(item.number) } }
            }
        }
    }

    if (showStats) {
        val missed = history.count { it.type == CallLog.Calls.MISSED_TYPE }
        val incoming = history.count { it.type == CallLog.Calls.INCOMING_TYPE }
        val outgoing = history.count { it.type == CallLog.Calls.OUTGOING_TYPE }
        val sip = history.count { it.kind == "SIP" }
        val talk = history.sumOf { it.duration }
        AlertDialog(
            onDismissRequest = { showStats = false },
            title = { Text("Call Statistics") },
            text = {
                Text(
                    "Total calls: ${history.size}\n" +
                        "Received: $incoming\nOutgoing: $outgoing\nMissed: $missed\n" +
                        "SIP calls: $sip\nSIM calls: ${history.size - sip}\n" +
                        "Talk time: ${talk / 3600}h ${(talk % 3600) / 60}m"
                )
            },
            confirmButton = { TextButton(onClick = { showStats = false }) { Text("OK") } }
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all history?") },
            text = { Text("সব কল হিস্ট্রি মুছে যাবে।") },
            confirmButton = {
                Button(onClick = {
                    confirmClear = false
                    clearSimHistory(context)
                    prefs.sipHistory = emptyList()
                    reload++
                }) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun HistoryRow(item: HistoryItem, onCall: () -> Unit) {
    val missed = item.type == CallLog.Calls.MISSED_TYPE
    val incoming = item.type == CallLog.Calls.INCOMING_TYPE
    val displayName = item.name.ifEmpty { item.number }
    Row(
        Modifier.fillMaxWidth().clickable { onCall() }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(displayName, 48)
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                displayName, fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
                color = if (missed) MissedRed else MaterialTheme.colorScheme.onSurface
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Separate icons: missed = red, received, outgoing/dialed
                Icon(
                    when {
                        missed -> Icons.Filled.CallMissed
                        incoming -> Icons.Filled.CallReceived
                        else -> Icons.Filled.CallMade
                    },
                    contentDescription = when {
                        missed -> "Missed"
                        incoming -> "Received"
                        else -> "Outgoing"
                    },
                    tint = if (missed) MissedRed else Teal,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.size(4.dp))
                val time = SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date(item.date))
                Text(
                    when {
                        missed -> "Missed call • ${item.kind} • $time"
                        incoming -> "Received • ${item.kind} • $time${durationLabel(item.duration)}"
                        else -> "Outgoing • ${item.kind} • $time${durationLabel(item.duration)}"
                    },
                    color = if (missed) MissedRed else Color.Gray, fontSize = 12.sp
                )
            }
            if (item.name.isNotEmpty()) {
                Text(item.number, color = Color.Gray, fontSize = 11.sp)
            }
        }
        Icon(
            Icons.Filled.Phone, "Call",
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp)
        )
    }
}

/* ---------------- Dialpad ---------------- */

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DialerTab(
    prefs: Prefs,
    number: String,
    onNumber: (String) -> Unit,
    onCallDirect: (Boolean) -> Unit,
    onVideoCall: () -> Unit,
    onOpenAccounts: () -> Unit
) {
    val context = LocalContext.current
    var contacts by remember { mutableStateOf<List<ContactItem>>(emptyList()) }
    var history by remember { mutableStateOf<List<HistoryItem>>(emptyList()) }
    LaunchedEffect(Unit) {
        val (c, h) = withContext(Dispatchers.IO) { loadContacts(context) to loadHistory(context) }
        contacts = c; history = h
    }
    val mostCalled = remember(history) {
        history.filter { it.number.isNotBlank() }
            .groupBy { it.number }
            .entries.sortedByDescending { it.value.size }.take(2)
            .map { e -> ContactItem(e.value.first().name.ifEmpty { e.key }, e.key) }
    }
    val matches = remember(number, contacts) {
        if (number.length < 2) emptyList()
        else contacts.filter {
            it.number.replace(" ", "").replace("-", "").contains(number) ||
                it.name.contains(number, ignoreCase = true)
        }.take(3)
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(10.dp))
        SipStatusPill(prefs, onOpenAccounts, Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        if (matches.isNotEmpty()) {
            Text("Live contact search", color = Blue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            matches.forEach { c ->
                Row(
                    Modifier.fillMaxWidth().clickable { onNumber(c.number) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Avatar(c.name, 42); Spacer(Modifier.size(10.dp))
                    Column {
                        Text(c.name, fontWeight = FontWeight.SemiBold)
                        Text(c.number, color = Blue, fontSize = 13.sp)
                    }
                }
            }
        } else if (mostCalled.isNotEmpty()) {
            Text("Most Called", color = Blue, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            mostCalled.forEach { c ->
                Row(
                    Modifier.fillMaxWidth().clickable { onNumber(c.number) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Avatar(c.name, 44); Spacer(Modifier.size(10.dp))
                    Column {
                        Text(c.name, fontWeight = FontWeight.SemiBold)
                        Text(c.number, color = Blue, fontSize = 13.sp)
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val pasted = cm.primaryClip?.getItemAt(0)?.text?.toString()
                if (!pasted.isNullOrBlank()) onNumber(pasted.filter { it.isDigit() || it == '+' || it == '*' || it == '#' })
            }) { Icon(Icons.Filled.ContentPaste, "Paste", tint = Color.Gray) }
            Text(
                number.ifEmpty { "নম্বর লেখ" },
                fontSize = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                color = if (number.isEmpty()) Color.LightGray else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("number", number))
                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
            }) { Icon(Icons.Filled.ContentCopy, "Copy", tint = Color.Gray) }
            if (number.isNotEmpty()) {
                Box(
                    Modifier.size(44.dp).clip(CircleShape)
                        .combinedClickable(
                            onClick = { onNumber(number.dropLast(1)) },
                            onLongClick = { onNumber("") }
                        ),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.Backspace, "Delete", tint = Color.Gray) }
            }
        }
        Spacer(Modifier.height(10.dp))
        val keys = listOf(
            listOf("1" to "", "2" to "ABC", "3" to "DEF"),
            listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
            listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
            listOf("*" to "", "0" to "+", "#" to "")
        )
        keys.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                row.forEach { (key, letters) ->
                    Box(
                        Modifier.size(70.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .combinedClickable(
                                onClick = { onNumber(number + key) },
                                onLongClick = { if (key == "0") onNumber(number + "+") }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(key, fontSize = 26.sp, fontWeight = FontWeight.Medium)
                            if (letters.isNotEmpty())
                                Text(letters, fontSize = 9.sp, color = Color.Gray)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        // Explicit SIM / SIP buttons; other call taps still Ask Before Call.
        Row(
            Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(50))
                    .background(Navy).clickable { onCallDirect(false) },
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.SimCard, null, tint = Gold)
                    Spacer(Modifier.size(8.dp))
                    Text("SIM Call", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
            Box(
                Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(Navy, Gold)))
                    .clickable { onCallDirect(true) },
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Call, null, tint = Color.White)
                    Spacer(Modifier.size(8.dp))
                    Text("SIP Call", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
        Box(
            Modifier.fillMaxWidth().padding(bottom = 12.dp).height(48.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surface)
                .clickable { onVideoCall() },
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Videocam, null, tint = Gold)
                Spacer(Modifier.size(8.dp))
                Text(
                    "SIP Video Call", fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

/* ---------------- Contacts A-Z ---------------- */

@Composable
fun ContactsTab(
    favorites: Set<String>,
    onToggleFav: (String) -> Unit,
    onCall: (String) -> Unit,
    onCallDirect: (number: String, useSip: Boolean, video: Boolean) -> Unit
) {
    val context = LocalContext.current
    var contacts by remember { mutableStateOf<List<ContactItem>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    var detail by remember { mutableStateOf<ContactItem?>(null) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        contacts = withContext(Dispatchers.IO) { loadContacts(context) }
    }
    val shown = contacts.filter { c ->
        (filter == "All" || c.number in favorites) &&
            (query.isEmpty() || c.name.contains(query, true) || c.number.contains(query))
    }
    val grouped = shown.groupBy {
        it.name.trim().firstOrNull()?.uppercaseChar()?.takeIf { ch -> ch in 'A'..'Z' }?.toString() ?: "#"
    }.toSortedMap()
    // flat index of each letter header for A-Z rail scrolling
    val headerIndex = remember(grouped) {
        val map = mutableMapOf<String, Int>()
        var idx = 0
        grouped.forEach { (letter, rows) -> map[letter] = idx; idx += 1 + rows.size }
        map
    }

    Column(Modifier.fillMaxSize()) {
        SearchField(
            query, { query = it }, "Search contacts...",
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
        )
        Row(
            Modifier.padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Chip("All", filter == "All") { filter = "All" }
            Chip("★ Favorites", filter == "Favorites") { filter = "Favorites" }
        }
        Text(
            "Tap the star beside a name to add/remove a favorite in Dristy Dialer — phone contacts stay unchanged.",
            color = Color.Gray, fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        Row(Modifier.fillMaxSize()) {
            LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
                if (shown.isEmpty()) {
                    item { Text("কন্টাক্ট পাওয়া যায়নি", color = Color.Gray, modifier = Modifier.padding(24.dp)) }
                }
                grouped.forEach { (letter, rows) ->
                    item {
                        Text(
                            letter, color = Blue, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                    items(rows) { c ->
                        Row(
                            Modifier.fillMaxWidth().clickable { detail = c }
                                .padding(horizontal = 16.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Avatar(c.name, 48); Spacer(Modifier.size(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                                Text(c.number, color = Color.Gray, fontSize = 13.sp)
                            }
                            IconButton(onClick = { onToggleFav(c.number) }) {
                                Icon(
                                    if (c.number in favorites) Icons.Filled.Star else Icons.Filled.StarBorder,
                                    "Favorite",
                                    tint = if (c.number in favorites) Blue else Color.Gray
                                )
                            }
                            IconButton(onClick = { onCall(c.number) }) {
                                Icon(Icons.Filled.Phone, "Call", tint = Blue, modifier = Modifier.size(24.dp))
                            }
                        }
                    }
                }
            }
            // A-Z index rail
            Column(
                Modifier.width(22.dp).padding(top = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ('A'..'Z').forEach { ch ->
                    val letter = ch.toString()
                    val enabled = headerIndex.containsKey(letter)
                    Text(
                        letter, fontSize = 10.sp,
                        color = if (enabled) Blue else Color.LightGray,
                        fontWeight = if (enabled) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.clickable(enabled = enabled) {
                            headerIndex[letter]?.let { idx ->
                                scope.launch { listState.animateScrollToItem(idx) }
                            }
                        }.padding(vertical = 1.dp)
                    )
                }
            }
        }
    }
    detail?.let { selected ->
        val numbers = contacts.filter {
            (selected.contactId != 0L && it.contactId == selected.contactId) ||
                it.name.equals(selected.name, ignoreCase = true)
        }.distinctBy { it.number.replace(" ", "").replace("-", "") }
            .ifEmpty { listOf(selected) }
        ContactDetail(
            contact = selected,
            numbers = numbers,
            favorites = favorites,
            onToggleFav = onToggleFav,
            onBack = { detail = null },
            onCall = onCall,
            onCallDirect = onCallDirect
        )
    }
}

/* ---------------- Contact detail ---------------- */

@Composable
fun ContactDetail(
    contact: ContactItem,
    numbers: List<ContactItem>,
    favorites: Set<String>,
    onToggleFav: (String) -> Unit,
    onBack: () -> Unit,
    onCall: (String) -> Unit,
    onCallDirect: (number: String, useSip: Boolean, video: Boolean) -> Unit
) {
    val context = LocalContext.current
    var recent by remember { mutableStateOf<List<HistoryItem>>(emptyList()) }
    LaunchedEffect(contact.number) {
        recent = withContext(Dispatchers.IO) { loadHistory(context) }
            .filter { h -> numbers.any { it.number.replace(" ", "").replace("-", "") ==
                h.number.replace(" ", "").replace("-", "") } }
            .take(8)
    }
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable { onBack() },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.ArrowBack, "Back", tint = Gold) }
            Text("Contact", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { onToggleFav(contact.number) }) {
                Icon(
                    if (contact.number in favorites) Icons.Filled.Star else Icons.Filled.StarBorder,
                    "Favorite",
                    tint = if (contact.number in favorites) Gold else Color.Gray
                )
            }
        }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF0A1628), Navy)))
                .padding(vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Avatar(contact.name, 96)
            Spacer(Modifier.height(12.dp))
            Text(
                contact.name, color = Color.White, fontSize = 24.sp,
                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
            )
            Text(
                numbers.joinToString("  •  ") { it.number },
                color = Color(0xFFE3B341), fontSize = 13.sp, textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(14.dp))
        numbers.forEach { entry ->
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(entry.number, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onCall(entry.number) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Phone, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp)); Text("Call")
                        }
                        Button(onClick = { onCallDirect(entry.number, false, false) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.SimCard, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp)); Text("SIM")
                        }
                        Button(onClick = { onCallDirect(entry.number, true, false) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Call, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp)); Text("SIP")
                        }
                        Button(onClick = { onCallDirect(entry.number, true, true) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Videocam, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp)); Text("Video")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("number", entry.number))
                            Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Filled.ContentCopy, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp)); Text("Copy")
                        }
                        TextButton(onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${entry.number}"))
                                )
                            }.onFailure {
                                Toast.makeText(context, "Message app পাওয়া যায়নি", Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Icon(Icons.Filled.Message, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp)); Text("Message")
                        }
                    }
                }
            }
        }
        if (recent.isNotEmpty()) {
            Text(
                "Recent calls", color = Blue, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            recent.forEach { item -> HistoryRow(item) { onCall(item.number) } }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "Developed By: Sojib Khan", color = Color.Gray, fontSize = 11.sp,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))
    }
}

/* ---------------- Make calls with (SIM1 / SIM2 / SIP accounts) ---------------- */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MakeCallsWithSheet(
    prefs: Prefs,
    number: String,
    onDismiss: () -> Unit,
    onPickSim: (subscriptionId: Int?) -> Unit,
    onPickSip: (account: SipAccount, video: Boolean) -> Unit
) {
    val context = LocalContext.current
    var simLines by remember { mutableStateOf<List<SimLine>>(emptyList()) }
    val accounts = remember { prefs.accounts }
    val activeId = remember { prefs.activeAccount()?.id }
    val regState by Sip.regState.collectAsState()
    LaunchedEffect(Unit) {
        simLines = withContext(Dispatchers.IO) { loadSimLines(context) }
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text("Make calls with", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(number, color = Gold, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(14.dp))

            Text("SIM", color = Blue, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            if (simLines.isEmpty()) {
                CallRouteRow(
                    icon = { Icon(Icons.Filled.SimCard, null, tint = Gold) },
                    title = "SIM",
                    subtitle = "Phone-এর default SIM দিয়ে কল"
                ) { onPickSim(null) }
            } else {
                simLines.forEach { line ->
                    CallRouteRow(
                        icon = { Icon(Icons.Filled.SimCard, null, tint = Gold) },
                        title = line.label + if (line.carrier.isNotBlank()) " • ${line.carrier}" else "",
                        subtitle = line.number.ifBlank { "SIM দিয়ে কল" }
                    ) { onPickSim(line.subscriptionId) }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text("SIP", color = Blue, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            if (accounts.isEmpty()) {
                Text(
                    "কোনো SIP account নাই — Settings থেকে যোগ কর।",
                    color = Color.Gray, fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
            } else {
                accounts.forEach { account ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable { onPickSip(account, false) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(42.dp).clip(CircleShape).background(Navy),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Filled.Call, null, tint = Gold, modifier = Modifier.size(20.dp)) }
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    account.name.ifBlank { "SIP Account" },
                                    fontWeight = FontWeight.SemiBold, fontSize = 16.sp
                                )
                                if (account.id == activeId) {
                                    Spacer(Modifier.size(6.dp))
                                    Icon(Icons.Filled.Check, "Active", tint = Green, modifier = Modifier.size(16.dp))
                                }
                            }
                            Text(
                                "${account.username}@${account.host}" +
                                    (account.balance?.let {
                                        " • ৳${"%.2f".format(it)} • ≈ ${account.minutes ?: 0} min"
                                    } ?: "") +
                                    if (account.id == activeId) " • " + when (regState) {
                                        RegState.REGISTERED -> "Registered"
                                        RegState.REGISTERING -> "Registering…"
                                        RegState.FAILED -> "Failed"
                                        RegState.OFFLINE -> "Offline"
                                    } else "",
                                color = Color.Gray, fontSize = 12.sp
                            )
                        }
                        IconButton(onClick = { onPickSip(account, true) }) {
                            Icon(Icons.Filled.Videocam, "SIP video call", tint = Gold)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            Text(
                "Developed By: Sojib Khan", color = Color.Gray, fontSize = 11.sp,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun CallRouteRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(42.dp).clip(CircleShape).background(Navy),
            contentAlignment = Alignment.Center
        ) { icon() }
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text(subtitle, color = Color.Gray, fontSize = 12.sp)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = Color.Gray)
    }
    Spacer(Modifier.height(8.dp))
}

/* ---------------- Diagnostic logs ---------------- */

@Composable
fun DiagnosticsScreen(prefs: Prefs, onBack: () -> Unit) {
    val context = LocalContext.current
    val logLines by Diag.lines.collectAsState()
    val regState by Sip.regState.collectAsState()
    var simLines by remember { mutableStateOf<List<SimLine>>(emptyList()) }
    LaunchedEffect(Unit) {
        simLines = withContext(Dispatchers.IO) { loadSimLines(context) }
    }
    val account = remember { prefs.activeAccount() }
    val header = remember(regState, simLines) {
        buildString {
            appendLine("Dristy Dialer diagnostics")
            appendLine("App: 1.4.0 • Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Default dialer: ${SimCalls.isDefaultDialer(context)}")
            appendLine("SIP state: $regState ${Sip.regMessage.value}")
            appendLine(
                "Active SIP: " + (account?.let {
                    "${it.username}@${it.host}:${it.port}/${it.transport} codec=${it.codec}"
                } ?: "none")
            )
            appendLine(
                "SIMs: " + simLines.joinToString { "${it.label} ${it.carrier} ${it.number}" }
                    .ifBlank { "none detected / permission missing" }
            )
            appendLine("Developed By: Sojib Khan")
            appendLine("---- log ----")
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable { onBack() },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.ArrowBack, "Back", tint = Gold) }
            Text("Diagnostic Logs", fontWeight = FontWeight.Bold, fontSize = 20.sp)
        }
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                header.trim(), fontSize = 12.sp,
                modifier = Modifier.padding(14.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("diagnostics", Diag.snapshotText(header)))
                Toast.makeText(context, "Diagnostics copied", Toast.LENGTH_SHORT).show()
            }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.ContentCopy, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp)); Text("Copy")
            }
            Button(onClick = {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Dristy Dialer diagnostics")
                    putExtra(Intent.EXTRA_TEXT, Diag.snapshotText(header))
                }
                runCatching { context.startActivity(Intent.createChooser(send, "Share diagnostics")) }
            }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Share, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp)); Text("Share")
            }
            TextButton(onClick = { Diag.clear() }) {
                Icon(Icons.Filled.Delete, null, tint = MissedRed, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(4.dp)); Text("Clear", color = MissedRed)
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(
            Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0A1628)).padding(12.dp)
        ) {
            if (logLines.isEmpty()) {
                item { Text("কোনো log নাই এখনো।", color = Color(0xFFF5EFE0), fontSize = 12.sp) }
            }
            items(logLines.reversed()) { line ->
                Text(
                    line, color = Color(0xFFF5EFE0), fontSize = 11.sp,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

/* ---------------- Balances / multiple SIP ---------------- */

@Composable
fun BalancesTab(prefs: Prefs, onAccountsChanged: () -> Unit) {
    val context = LocalContext.current
    var accounts by remember { mutableStateOf(prefs.accounts) }
    var activeId by remember { mutableStateOf(prefs.activeAccountId) }
    var editing by remember { mutableStateOf<SipAccount?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var refreshingId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val regState by Sip.regState.collectAsState()

    fun save(list: List<SipAccount>, active: String = activeId) {
        accounts = list
        prefs.accounts = list
        activeId = active
        prefs.activeAccountId = active
        Sip.registerAll(context, list, active)
        onAccountsChanged()
    }

    fun refresh(account: SipAccount) {
        refreshingId = account.id
        scope.launch {
            Diag.log("balance", "Checking balance for ${account.username}@${account.host}")
            val bal = BalanceFetcher.fetch(account)
            Diag.log("balance", if (bal != null) "Balance fetched: $bal" else "Balance fetch failed")
            refreshingId = null
            if (bal != null) {
                save(accounts.map {
                    if (it.id == account.id) it.copy(balance = bal, balanceAt = System.currentTimeMillis()) else it
                })
                Toast.makeText(context, "Balance updated: ৳${"%.2f".format(bal)}", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(
                    context,
                    "Balance পাওয়া যায়নি — portal URL / password মিলছে কিনা দেখ",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Balances", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Text("SIP balances", color = Color.Gray, fontSize = 13.sp)
                }
                Button(onClick = { editing = null; showForm = true }) {
                    Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(4.dp)); Text("Add SIP Account")
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "SIP: " + when (regState) {
                    RegState.REGISTERED -> "Registered ✓"
                    RegState.REGISTERING -> "Registering…"
                    RegState.FAILED -> "Failed"
                    RegState.OFFLINE -> "Offline"
                },
                color = if (regState == RegState.REGISTERED) Green else Color.Gray, fontSize = 12.sp
            )
        }
        if (accounts.isEmpty()) {
            item {
                Text(
                    "কোনো SIP account নাই — Add SIP Account দিয়ে যোগ কর। একাধিক account যোগ করা যাবে।",
                    color = Color.Gray
                )
            }
        }
        items(accounts) { account ->
            val isActive = account.id == activeId || (activeId.isEmpty() && account == accounts.firstOrNull())
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                account.name.ifBlank { "SIP Account" },
                                fontWeight = FontWeight.Bold, fontSize = 17.sp
                            )
                            Text(
                                "${account.username}@${account.server}",
                                color = Teal, fontSize = 13.sp
                            )
                        }
                        if (isActive) {
                            Box(
                                Modifier.clip(RoundedCornerShape(50)).background(Green)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) { Text("Active", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (account.balance != null) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                "৳ ${"%.2f".format(account.balance)}",
                                color = Green, fontSize = 30.sp, fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.size(10.dp))
                            Text(
                                "≈ ${account.minutes ?: 0} min 00 sec",
                                color = Blue, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                        Text(
                            "At ${"%.0f".format(account.ratePerMinute * 100)} poisha/minute",
                            color = Color.Gray, fontSize = 12.sp
                        )
                    } else {
                        Text("Balance এখনো আনা হয়নি", color = Color.Gray, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { refresh(account) }) {
                            Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text(if (refreshingId == account.id) "Checking…" else "Balance")
                        }
                        if (!isActive) {
                            TextButton(onClick = { save(accounts, account.id) }) { Text("Set Active") }
                        }
                        TextButton(onClick = { editing = account; showForm = true }) {
                            Icon(Icons.Filled.Edit, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp)); Text("Edit")
                        }
                        TextButton(onClick = {
                            val list = accounts.filter { it.id != account.id }
                            save(list, if (activeId == account.id) (list.firstOrNull()?.id ?: "") else activeId)
                        }) {
                            Icon(Icons.Filled.Delete, null, tint = MissedRed, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp)); Text("Delete", color = MissedRed)
                        }
                    }
                }
            }
        }
        item {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF0A1628), Color(0xFF0F2340))))
                    .padding(18.dp)
            ) {
                Column {
                    Text("✦  DESIGNED & DEVELOPED BY  ✦", color = Gold, fontSize = 11.sp)
                    Text("Sojib Khan", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Dristy Dialer • by CodeCloud.BD",
                        color = Color(0xFFF5EFE0), fontSize = 12.sp
                    )
                }
            }
        }
    }

    if (showForm) {
        AccountFormDialog(
            initial = editing,
            onDismiss = { showForm = false },
            onSave = { acc ->
                val list = if (editing == null) accounts + acc
                else accounts.map { if (it.id == acc.id) acc else it }
                save(list, if (activeId.isEmpty()) acc.id else activeId)
                showForm = false
                Toast.makeText(context, "SIP account saved, registering…", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@Composable
fun AccountFormDialog(initial: SipAccount?, onDismiss: () -> Unit, onSave: (SipAccount) -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var server by remember { mutableStateOf(initial?.server ?: "") }
    var username by remember { mutableStateOf(initial?.username ?: "") }
    var password by remember { mutableStateOf(initial?.password ?: "") }
    var transport by remember { mutableStateOf(initial?.transport ?: "UDP") }
    var port by remember { mutableStateOf((initial?.port ?: 5060).toString()) }
    var codec by remember { mutableStateOf(initial?.codec ?: "Auto") }
    var portal by remember { mutableStateOf(initial?.portalUrl ?: "") }
    var rate by remember { mutableStateOf(((initial?.ratePerMinute ?: 0.30) * 100).toInt().toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add SIP Account" else "Edit SIP Account") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Account name") },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(server, { server = it }, label = { Text("SIP server (sip.example.com)") },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(username, { username = it }, label = { Text("SIP username / IP number") },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        password, { password = it }, label = { Text("Password") },
                        singleLine = true, visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("UDP", "TCP", "TLS").forEach { t ->
                            Chip(t, transport == t) { transport = t }
                        }
                    }
                    OutlinedTextField(
                        port, { port = it.filter { ch -> ch.isDigit() }.take(5) },
                        label = { Text("SIP port") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Codec", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Auto", "G.729", "Opus", "G.711", "GSM", "Speex", "iLBC").forEach { c ->
                            Chip(c, codec == c) { codec = c }
                        }
                    }
                    OutlinedTextField(
                        portal, { portal = it },
                        label = { Text("Portal URL (balance) — খালি রাখলে server থেকে নেবে") },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Portal password আর SIP password সেম হলে balance auto শো করবে।",
                        color = Color.Gray, fontSize = 11.sp
                    )
                    OutlinedTextField(
                        rate, { rate = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Rate (poisha/minute)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
            }
        },
        confirmButton = {
            Button(
                enabled = server.isNotBlank() && username.isNotBlank(),
                onClick = {
                    onSave(
                        (initial ?: SipAccount()).copy(
                            name = name.trim().ifBlank { "SIP Account" },
                            server = server.trim(), username = username.trim(),
                            password = password, transport = transport,
                            port = port.toIntOrNull()?.takeIf { it in 1..65535 } ?: 5060,
                            codec = codec,
                            portalUrl = portal.trim(),
                            ratePerMinute = (rate.toIntOrNull() ?: 30) / 100.0
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/* ---------------- Recordings ---------------- */

@Composable
fun RecordingsTab() {
    val context = LocalContext.current
    var items by remember { mutableStateOf<List<RecordingItem>>(emptyList()) }
    var playing by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf<RecordingItem?>(null) }
    val player = remember { MediaPlayer() }
    fun reload() { items = Recordings.list(context) }
    LaunchedEffect(Unit) { reload() }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { runCatching { player.stop() }; runCatching { player.release() } }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text("Recordings", fontSize = 24.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 10.dp))
        Text(
            "SIP রেকর্ডিংয়ে দুই পাশই থাকে। SIM রেকর্ডিং best-effort — ফোনের সীমাবদ্ধতায় শুধু নিজের দিকের শব্দ আসতে পারে।",
            color = Color.Gray, fontSize = 12.sp
        )
        Spacer(Modifier.height(10.dp))
        if (items.isEmpty()) {
            Text("কোনো রেকর্ডিং নাই — Settings থেকে Call Recording চালু কর, বা কলের সময় Record চাপ দে।",
                color = Color.Gray, modifier = Modifier.padding(vertical = 20.dp))
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(items) { rec ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(48.dp).clip(CircleShape).background(Navy)
                                .clickable {
                                    if (playing == rec.file.absolutePath) {
                                        runCatching { player.stop() }; playing = null
                                    } else {
                                        runCatching {
                                            player.reset()
                                            player.setDataSource(rec.file.absolutePath)
                                            player.setOnCompletionListener { playing = null }
                                            player.prepare(); player.start()
                                            playing = rec.file.absolutePath
                                        }.onFailure {
                                            Toast.makeText(context, "Play হয়নি", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (playing == rec.file.absolutePath) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                "Play", tint = Gold
                            )
                        }
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(rec.title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                            Text(
                                "${rec.kind} • " +
                                    SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH).format(Date(rec.date)) +
                                    if (rec.durationSec > 0)
                                        " • ${rec.durationSec / 60}:${"%02d".format(rec.durationSec % 60)}"
                                    else "",
                                color = Color.Gray, fontSize = 12.sp
                            )
                        }
                        IconButton(onClick = { confirmDelete = rec }) {
                            Icon(Icons.Filled.Delete, "Delete", tint = MissedRed)
                        }
                    }
                }
            }
        }
    }
    confirmDelete?.let { rec ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("রেকর্ডিং মুছবি?") },
            text = { Text(rec.title) },
            confirmButton = {
                Button(onClick = {
                    if (playing == rec.file.absolutePath) { runCatching { player.stop() }; playing = null }
                    rec.file.delete(); confirmDelete = null; reload()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } }
        )
    }
}

/* ---------------- Settings ---------------- */

@Composable
fun SettingsTab(
    prefs: Prefs, themeMode: Int, onTheme: (Int) -> Unit,
    onOpenAccounts: () -> Unit, onOpenDiagnostics: () -> Unit,
    onAccountsChanged: () -> Unit
) {
    val context = LocalContext.current
    var ask by remember { mutableStateOf(prefs.askBeforeCall) }
    var defaultSip by remember { mutableStateOf(prefs.defaultSip) }
    var isDefault by remember { mutableStateOf(SimCalls.isDefaultDialer(context)) }
    var recording by remember { mutableStateOf(prefs.callRecording) }
    val activeAccount = remember { prefs.activeAccount() }
    LaunchedEffect(Unit) { isDefault = SimCalls.isDefaultDialer(context) }

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Ask Before Call", fontWeight = FontWeight.Bold)
                            Text("সব জায়গায় প্রতি কলে SIM নাকি SIP জিজ্ঞেস করবে", color = Color.Gray, fontSize = 12.sp)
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
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("SIP Accounts & Balance", fontWeight = FontWeight.Bold)
                    Text(
                        if (activeAccount == null) "কোনো SIP account নাই — যোগ কর"
                        else "${activeAccount.username}@${activeAccount.server}:${activeAccount.port}" +
                            (activeAccount.balance?.let { " • ৳${"%.2f".format(it)} • ${activeAccount.minutes ?: 0} min" } ?: ""),
                        color = Color.Gray, fontSize = 12.sp
                    )
                    Button(onClick = onOpenAccounts) { Text("SIP Accounts / Balance") }
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Call Recording", fontWeight = FontWeight.Bold)
                            Text(
                                "অটো রেকর্ডিং — SIP কলে দুই পাশই রেকর্ড হবে। SIM কলে ফোনের সীমাবদ্ধতায় " +
                                    "শুধু নিজের দিকের শব্দ আসতে পারে (best-effort)।",
                                color = Color.Gray, fontSize = 12.sp
                            )
                        }
                        Switch(recording, { recording = it; prefs.callRecording = it })
                    }
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Theme / Dark Mode", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("System", themeMode == 0) { onTheme(0) }
                        Chip("Light", themeMode == 1) { onTheme(1) }
                        Chip("Dark", themeMode == 2) { onTheme(2) }
                    }
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("SIM Call In-App", fontWeight = FontWeight.Bold)
                    Text(
                        if (isDefault)
                            "Dristy Dialer-ই default dialer — SIM কল অ্যাপের ভেতরেই হবে, Google Dialer খুলবে না।"
                        else
                            "SIM কল অ্যাপের ভেতরে পেতে এটাকে default dialer করতে হবে।",
                        color = Color.Gray, fontSize = 12.sp
                    )
                    if (!isDefault) {
                        Button(onClick = { SimCalls.requestDefaultDialer(context) }) {
                            Text("Set as Default Dialer")
                        }
                    }
                }
            }
        }
        item {
            var simLines by remember { mutableStateOf<List<SimLine>>(emptyList()) }
            LaunchedEffect(Unit) {
                simLines = withContext(Dispatchers.IO) { loadSimLines(context) }
            }
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("SIM Cards", fontWeight = FontWeight.Bold)
                    if (simLines.isEmpty()) {
                        Text(
                            "SIM তথ্য পাওয়া যায়নি — Phone permission দেওয়া আছে কিনা দেখ। কল করার সময় SIM1/SIM2 বেছে নেওয়া যাবে।",
                            color = Color.Gray, fontSize = 12.sp
                        )
                    } else {
                        simLines.forEach { line ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.SimCard, null, tint = Gold, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.size(10.dp))
                                Column {
                                    Text(
                                        line.label + if (line.carrier.isNotBlank()) " • ${line.carrier}" else "",
                                        fontWeight = FontWeight.SemiBold, fontSize = 14.sp
                                    )
                                    if (line.number.isNotBlank())
                                        Text(line.number, color = Color.Gray, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.BugReport, null, tint = Gold)
                        Spacer(Modifier.size(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Diagnostic Logs", fontWeight = FontWeight.Bold)
                            Text(
                                "SIP registration, call আর balance-এর log — সমস্যা হলে copy/share করে পাঠানো যাবে। Password log-এ থাকে না।",
                                color = Color.Gray, fontSize = 12.sp
                            )
                        }
                    }
                    Button(onClick = onOpenDiagnostics) { Text("Open Diagnostic Logs") }
                }
            }
        }
        item {
            Text(
                "Dristy Dialer • SIM + SIP • সম্পূর্ণ ফ্রি, কোনো বিজ্ঞাপন নাই\nby CodeCloud.BD\nCodecs: G.729, Opus, G.711, GSM, Speex, iLBC\nDeveloped By: Sojib Khan",
                color = Color.Gray, fontSize = 12.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/* ---------------- In-call (SIP + SIM) ---------------- */

class CallRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    var file: File? = null
        private set

    @Suppress("DEPRECATION")
    fun start(number: String): Boolean {
        return runCatching {
            val f = Recordings.newFile(context, "SIM", number, "m4a")
            val rec = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
            rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.setOutputFile(f.absolutePath)
            rec.prepare(); rec.start()
            recorder = rec; file = f
            true
        }.getOrDefault(false)
    }

    fun stop(): File? {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        return file
    }
}

@Composable
fun CallActionButton(
    label: String, active: Boolean, danger: Boolean = false,
    icon: @Composable () -> Unit, onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(58.dp)) {
        Box(
            Modifier.size(56.dp).clip(CircleShape)
                .background(
                    when {
                        danger -> Color(0xFFFFEBEE)
                        active -> Blue
                        else -> MaterialTheme.colorScheme.surface
                    }
                )
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) { icon() }
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 11.sp, color = if (danger) MissedRed else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun InCallLayout(
    number: String,
    statusLine: String,
    pillText: String,
    incoming: Boolean,
    connected: Boolean,
    muted: Boolean,
    speaker: Boolean,
    onHold: Boolean,
    onMute: () -> Unit,
    onSpeaker: () -> Unit,
    onHoldToggle: () -> Unit,
    onDtmf: (Char) -> Unit,
    onAnswer: () -> Unit,
    onHangup: () -> Unit,
    isSip: Boolean = false,
    autoRecord: Boolean = false,
    video: Boolean = false,
    onVideoToggle: () -> Unit = {}
) {
    val context = LocalContext.current
    var showKeypad by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    val recorder = remember { CallRecorder(context) }
    fun startRec(): Boolean =
        if (isSip) Sip.startRecording() else recorder.start(number)
    fun stopRec() {
        if (isSip) Sip.stopRecording() else recorder.stop()
        recording = false
    }
    // Auto-recording when enabled in Settings (SIP: both sides via Linphone;
    // SIM: mic best-effort, other side may be missing on many phones).
    LaunchedEffect(connected) {
        if (autoRecord && connected && !recording) recording = startRec()
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { if (recording) stopRec() }
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(28.dp))
        Box(
            Modifier.clip(RoundedCornerShape(50)).background(Navy)
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) { Text(pillText, color = Gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.height(28.dp))
        if (isSip && video) {
            // Remote video fills the card; local preview floats bottom-end.
            Box(
                Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(24.dp))
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { ctx ->
                        SurfaceView(ctx).also { Sip.setNativeVideoWindow(it) }
                    },
                    onRelease = { Sip.setNativeVideoWindow(null); Sip.setPreviewWindow(null) },
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(12.dp)
                        .size(width = 96.dp, height = 128.dp)
                        .clip(RoundedCornerShape(16.dp)).background(Navy)
                ) {
                    AndroidView(
                        factory = { ctx ->
SurfaceView(ctx).also { Sip.setPreviewWindow(it) }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        } else {
            Avatar(number, 104)
            Spacer(Modifier.height(16.dp))
        }
        Text(number, fontSize = 27.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(statusLine, color = Blue, fontSize = 16.sp)

        if (showKeypad) {
            Spacer(Modifier.height(18.dp))
            listOf("123", "456", "789", "*0#").forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    row.forEach { key ->
                        Box(
                            Modifier.size(58.dp).clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable { onDtmf(key) },
                            contentAlignment = Alignment.Center
                        ) { Text(key.toString(), fontSize = 22.sp, fontWeight = FontWeight.Medium) }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }

        Spacer(Modifier.weight(1f))

        if (connected || !incoming) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                CallActionButton("Mute", muted, icon = {
                    Icon(if (muted) Icons.Filled.MicOff else Icons.Filled.Mic, null,
                        tint = if (muted) Color.White else MaterialTheme.colorScheme.onSurface)
                }) { onMute() }
                CallActionButton("Keypad", showKeypad, icon = {
                    Icon(Icons.Filled.Dialpad, null,
                        tint = if (showKeypad) Color.White else MaterialTheme.colorScheme.onSurface)
                }) { showKeypad = !showKeypad }
                CallActionButton(if (speaker) "Speaker" else "Earpiece", speaker, icon = {
                    Icon(if (speaker) Icons.Filled.VolumeUp else Icons.Filled.VolumeDown, null,
                        tint = if (speaker) Color.White else MaterialTheme.colorScheme.onSurface)
                }) { onSpeaker() }
                CallActionButton("Hold", onHold, icon = {
                    Icon(if (onHold) Icons.Filled.PlayArrow else Icons.Filled.Pause, null,
                        tint = if (onHold) Color.White else MaterialTheme.colorScheme.onSurface)
                }) { onHoldToggle() }
                if (isSip) {
                    CallActionButton(if (video) "Video" else "Video Off", video, icon = {
                        Icon(
                            if (video) Icons.Filled.Videocam else Icons.Filled.VideocamOff, null,
                            tint = if (video) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }) { onVideoToggle() }
                }
                CallActionButton("Record", recording, danger = recording, icon = {
                    Icon(Icons.Filled.FiberManualRecord, null, tint = MissedRed)
                }) {
                    if (recording) {
                        stopRec()
                        Toast.makeText(context, "Recording saved — Recordings tab-এ পাবি", Toast.LENGTH_LONG).show()
                    } else {
                        recording = startRec()
                        Toast.makeText(
                            context,
                            if (recording) "Recording…" else "Recording শুরু হয়নি",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
            Spacer(Modifier.height(26.dp))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(56.dp)) {
            if (incoming && !connected) {
                Box(
                    Modifier.size(72.dp).clip(CircleShape).background(Green)
                        .clickable { onAnswer() },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.Call, "Answer", tint = Color.White, modifier = Modifier.size(32.dp)) }
            }
            Box(
                Modifier.size(72.dp).clip(CircleShape).background(MissedRed)
                    .clickable {
                        if (recording) stopRec()
                        onHangup()
                    },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.CallEnd, "Hang up", tint = Color.White, modifier = Modifier.size(32.dp)) }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
fun SipCallScreen(callUi: CallUi, prefs: Prefs) {
    val context = LocalContext.current
    var muted by remember { mutableStateOf(false) }
    var speaker by remember { mutableStateOf(false) }
    var onHold by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) { now = System.currentTimeMillis(); delay(1000) }
    }
    val seconds = if (callUi.startedAt > 0) ((now - callUi.startedAt) / 1000).coerceAtLeast(0) else 0
    InCallLayout(
        number = callUi.number,
        statusLine = when {
            callUi.incoming && !callUi.connected -> "Incoming SIP call…"
            callUi.connected -> String.format(Locale.ENGLISH, "%02d:%02d", seconds / 60, seconds % 60)
            else -> "Calling via SIP…"
        },
        pillText = if (callUi.video) "SIP Video • ${Sip.codecLabel()}"
            else "SIP • Direct UDP (${Sip.codecLabel()}) • unencrypted",
        incoming = callUi.incoming, connected = callUi.connected,
        muted = muted, speaker = speaker, onHold = onHold,
        onMute = { muted = !muted; Sip.setMic(!muted) },
        onSpeaker = {
            speaker = !speaker
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            @Suppress("DEPRECATION") am.isSpeakerphoneOn = speaker
        },
        onHoldToggle = { onHold = !onHold; Sip.setHold(onHold) },
        onDtmf = { Sip.sendDtmf(it) },
        onAnswer = { Sip.answer(context) },
        onHangup = { Sip.hangup() },
        isSip = true, autoRecord = prefs.callRecording,
        video = callUi.video,
        onVideoToggle = {
            if (!Sip.setVideoEnabled(!callUi.video))
                Toast.makeText(context, "Video toggle হয়নি", Toast.LENGTH_SHORT).show()
        }
    )
}

@Composable
fun SimCallScreen(simCall: SimCallUi, prefs: Prefs) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) { now = System.currentTimeMillis(); delay(1000) }
    }
    val seconds = if (simCall.startedAt > 0) ((now - simCall.startedAt) / 1000).coerceAtLeast(0) else 0
    InCallLayout(
        number = simCall.number,
        statusLine = when {
            simCall.incoming && !simCall.connected -> "Incoming SIM call…"
            simCall.onHold -> "On hold"
            simCall.connected -> String.format(Locale.ENGLISH, "%02d:%02d", seconds / 60, seconds % 60)
            else -> "Calling via SIM…"
        },
        pillText = "SIM • Dristy Dialer",
        incoming = simCall.incoming, connected = simCall.connected,
        muted = simCall.muted, speaker = simCall.speaker, onHold = simCall.onHold,
        onMute = { SimCalls.setMuted(!simCall.muted) },
        onSpeaker = { SimCalls.setSpeaker(!simCall.speaker) },
        onHoldToggle = { SimCalls.setHold(!simCall.onHold) },
        onDtmf = { SimCalls.dtmf(it) },
        onAnswer = { SimCalls.answer() },
        onHangup = { SimCalls.hangup() },
        isSip = false, autoRecord = prefs.callRecording
    )
}
