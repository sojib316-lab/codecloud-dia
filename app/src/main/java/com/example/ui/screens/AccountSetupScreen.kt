package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.domain.model.SipAccount
import com.example.domain.model.SipTransport
import com.example.domain.model.SipUriFormatter

@Composable
fun AccountSetupScreen(
    editingAccountId: Long?,
    loadAccount: suspend (Long) -> SipAccount?,
    onValidate: (username: String, password: String, domain: String, portText: String, expiresText: String) -> SipUriFormatter.ValidationResult,
    onSave: (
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
        expiresSeconds: Int
    ) -> Unit,
    onBack: () -> Unit
) {
    var displayName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var domain by remember { mutableStateOf("") }
    var portText by remember { mutableStateOf("5060") }
    var transport by remember { mutableStateOf(SipTransport.UDP) }
    var proxy by remember { mutableStateOf("") }
    var outboundProxy by remember { mutableStateOf("") }
    var expiresText by remember { mutableStateOf("600") }
    var isEnabled by remember { mutableStateOf(true) }
    var isDefault by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(editingAccountId) {
        if (editingAccountId != null && editingAccountId > 0L) {
            loadAccount(editingAccountId)?.let { acc ->
                displayName = acc.displayName
                username = acc.username
                password = acc.password
                domain = acc.domain
                portText = acc.port.toString()
                transport = acc.transport
                proxy = acc.proxy
                outboundProxy = acc.outboundProxy
                expiresText = acc.registrationExpiresSeconds.toString()
                isEnabled = acc.isEnabled
                isDefault = acc.isDefault
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag("account_setup_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = if (editingAccountId != null) "Edit SIP Account" else "Add SIP Account",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("Display Name (Optional)") },
                placeholder = { Text("e.g. Office Line") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("account_display_name_input")
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("SIP Username *") },
                placeholder = { Text("e.g. 1001") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("account_username_input")
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("SIP Password *") },
                singleLine = true,
                visualTransformation = if (passwordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("account_password_input")
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = domain,
                    onValueChange = { domain = it },
                    label = { Text("SIP Domain / Server *") },
                    placeholder = { Text("sip.example.com") },
                    singleLine = true,
                    modifier = Modifier.weight(2f).testTag("account_domain_input")
                )
                OutlinedTextField(
                    value = portText,
                    onValueChange = { portText = it.filter(Char::isDigit) },
                    label = { Text("Port *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).testTag("account_port_input")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "SIP Transport",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SipTransport.entries.forEach { option ->
                    FilterChip(
                        selected = transport == option,
                        onClick = {
                            val prevDefault = transport.defaultPort.toString()
                            transport = option
                            if (portText == prevDefault || portText.isBlank()) {
                                portText = option.defaultPort.toString()
                            }
                        },
                        label = { Text(option.label) },
                        modifier = Modifier.testTag("transport_chip_${option.name}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = proxy,
                onValueChange = { proxy = it },
                label = { Text("SIP Proxy (Optional)") },
                placeholder = { Text("Leave blank to use SIP domain") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("account_proxy_input")
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = outboundProxy,
                onValueChange = { outboundProxy = it },
                label = { Text("Outbound Proxy (Optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("account_outbound_proxy_input")
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = expiresText,
                onValueChange = { expiresText = it.filter(Char::isDigit) },
                label = { Text("Registration Expiry (seconds)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth().testTag("account_expires_input")
            )

            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Enable Account", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Automatically register this account with the SIP server.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = isEnabled, onCheckedChange = { isEnabled = it })
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Set as Default Account", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Use this account by default for outgoing SIP calls.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = isDefault, onCheckedChange = { isDefault = it })
            }

            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = {
                    when (val result = onValidate(username, password, domain, portText, expiresText)) {
                        is SipUriFormatter.ValidationResult.Error -> errorMessage = result.message
                        SipUriFormatter.ValidationResult.Valid -> {
                            errorMessage = null
                            onSave(
                                editingAccountId ?: 0L,
                                displayName,
                                username,
                                password,
                                domain,
                                portText.toInt(),
                                transport,
                                proxy,
                                outboundProxy,
                                isEnabled,
                                isDefault,
                                expiresText.toInt()
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("account_save_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Text("Save & Register", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
