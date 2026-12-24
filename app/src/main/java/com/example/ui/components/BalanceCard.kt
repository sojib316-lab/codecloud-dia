package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.provider.BalanceResult
import com.example.provider.ProviderBalanceFetcher
import com.example.provider.ProviderConfig
import com.example.provider.ProviderStore
import kotlinx.coroutines.launch

@Composable
fun BalanceCard(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var result by remember { mutableStateOf<BalanceResult?>(ProviderStore.cached(ctx)) }
    var loading by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    fun refresh() {
        loading = true
        scope.launch {
            val r = ProviderBalanceFetcher.fetch(ctx)
            if (r.balance != null) { result = r; note = "" } else note = r.message
            loading = false
        }
    }
    LaunchedEffect(Unit) { if (ProviderStore.load(ctx).siteUrl.isNotBlank()) refresh() }
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer, shadowElevation = 2.dp) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("SIP Balance", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(result?.balance?.let { "৳%.2f".format(it) } ?: "—",
                    style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(result?.minutes?.let { "≈ $it min" } ?: note.ifBlank { "Settings-এ provider login দিন" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            IconButton(onClick = { refresh() }, enabled = !loading) {
                if (loading) CircularProgressIndicator(Modifier.size(22.dp))
                else Icon(Icons.Rounded.Refresh, contentDescription = "Refresh balance")
            }
        }
    }
}

@Composable
fun ProviderSettingsSection() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var cfg by remember { mutableStateOf(ProviderStore.load(ctx)) }
    var pass by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(cfg.siteUrl, { cfg = cfg.copy(siteUrl = it) },
            label = { Text("Provider website URL") },
            placeholder = { Text("https://provider.example/login") },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(cfg.username, { cfg = cfg.copy(username = it) },
            label = { Text("Website username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(pass, { pass = it }, label = { Text("Website password") },
            placeholder = { Text(if (ProviderStore.password(ctx).isNotEmpty()) "Saved — নতুন দিলে বদলাবে" else "") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(cfg.ratePerMinute.toString(),
            { cfg = cfg.copy(ratePerMinute = it.toDoubleOrNull() ?: cfg.ratePerMinute) },
            label = { Text("Rate per minute (৳)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { ProviderStore.save(ctx, cfg, pass); pass = ""; status = "Saved" }) { Text("Save") }
            OutlinedButton(onClick = {
                ProviderStore.save(ctx, cfg, pass); pass = ""; status = "Checking…"
                scope.launch {
                    val r = ProviderBalanceFetcher.fetch(ctx)
                    status = r.balance?.let { "Balance ৳%.2f • ≈ %d min".format(it, r.minutes ?: 0) } ?: r.message
                }
            }) { Text("Test balance") }
        }
        if (status.isNotEmpty()) Text(status, style = MaterialTheme.typography.bodySmall)
    }
}
