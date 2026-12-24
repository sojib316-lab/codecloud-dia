package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.AppSettings
import com.example.domain.model.MediaEncryptionMode
import com.example.domain.model.ThemeMode
import com.example.ui.components.ProviderSettingsSection

@Composable
fun SettingsScreen(
    settings: AppSettings,
    accountCount: Int,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenAbout: () -> Unit
) {
    var stunInput by remember(settings.stunServer) { mutableStateOf(settings.stunServer) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag("settings_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(16.dp))

            SettingsNavCard(
                icon = Icons.Rounded.AccountCircle,
                title = "SIP Accounts",
                subtitle = "$accountCount account(s) saved with Android Keystore encryption",
                onClick = onOpenAccounts,
                testTag = "settings_accounts_row"
            )

            Spacer(modifier = Modifier.height(20.dp))
            SectionHeader("CALLING")
            Spacer(modifier = Modifier.height(8.dp))
            Surface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium).padding(16.dp)) {
                    SettingsToggleRow(
                        title = "Ask Before Call",
                        subtitle = "Every call button asks SIM or SIP first.",
                        checked = settings.askBeforeCall,
                        onCheckedChange = { onUpdateSettings { s -> s.copy(askBeforeCall = it) } }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                    Text("Default when Ask is off", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("SIP", "SIM").forEach { mode ->
                            FilterChip(selected = settings.defaultCallMode == mode,
                                onClick = { onUpdateSettings { s -> s.copy(defaultCallMode = mode) } },
                                label = { Text(mode) })
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            SectionHeader("PROVIDER BALANCE")
            Spacer(modifier = Modifier.height(8.dp))
            Surface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium).padding(16.dp)) {
                    Text("যে provider ব্যবহার করবেন, তার website login দিন — balance ও minutes dialer-এ দেখাবে। Password Android Keystore-এ encrypted থাকে।",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(12.dp))
                    ProviderSettingsSection()
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            SectionHeader("APPEARANCE")
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                        .padding(16.dp)
                ) {
                    Text("Theme Mode", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = {
                                    onUpdateSettings { it.copy(themeMode = mode) }
                                },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("theme_chip_${mode.name}")
                            )
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                        SettingsToggleRow(
                            title = "Material You Dynamic Color",
                            subtitle = "Adapt accent colors to your system wallpaper.",
                            checked = settings.dynamicColor,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(dynamicColor = checked) }
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            SectionHeader("SIP SECURITY & AUDIO")
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                        .padding(16.dp)
                ) {
                    Text("Media Encryption", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            MediaEncryptionMode.NONE,
                            MediaEncryptionMode.SRTP,
                            MediaEncryptionMode.DTLS
                        ).forEach { mode ->
                            FilterChip(
                                selected = settings.mediaEncryption == mode,
                                onClick = {
                                    onUpdateSettings { it.copy(mediaEncryption = mode) }
                                },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = settings.mediaEncryption.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                    SettingsToggleRow(
                        title = "Require Mandatory SRTP",
                        subtitle = "Reject audio calls if the SIP peer cannot negotiate encrypted media.",
                        checked = settings.mandatorySrtp,
                        onCheckedChange = { checked ->
                            onUpdateSettings { it.copy(mandatorySrtp = checked) }
                        }
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                    SettingsToggleRow(
                        title = "Acoustic Echo Cancellation",
                        subtitle = "Reduces echo during speakerphone and hands-free calls.",
                        checked = settings.echoCancellationEnabled,
                        onCheckedChange = { checked ->
                            onUpdateSettings { it.copy(echoCancellationEnabled = checked) }
                        }
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                    SettingsToggleRow(
                        title = "Vibrate on Incoming Call",
                        subtitle = "Vibrate when receiving a SIP INVITE.",
                        checked = settings.vibrationOnRing,
                        onCheckedChange = { checked ->
                            onUpdateSettings { it.copy(vibrationOnRing = checked) }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            SectionHeader("NETWORK & BACKGROUND")
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                        .padding(16.dp)
                ) {
                    SettingsToggleRow(
                        title = "Auto-Register on Startup",
                        subtitle = "Register enabled SIP accounts when the app opens.",
                        checked = settings.autoRegisterOnStart,
                        onCheckedChange = { checked ->
                            onUpdateSettings { it.copy(autoRegisterOnStart = checked) }
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                    SettingsToggleRow(
                        title = "Keep Background SIP Service Active",
                        subtitle = "Shows a low-priority persistent notification to receive incoming calls while backgrounded.",
                        checked = settings.backgroundServiceEnabled,
                        onCheckedChange = { checked ->
                            onUpdateSettings { it.copy(backgroundServiceEnabled = checked) }
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                    OutlinedTextField(
                        value = stunInput,
                        onValueChange = {
                            stunInput = it
                            onUpdateSettings { current -> current.copy(stunServer = it.trim()) }
                        },
                        label = { Text("STUN Server (Optional)") },
                        placeholder = { Text("e.g. stun.l.google.com:19302") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            SettingsNavCard(
                icon = Icons.Rounded.Info,
                title = "About & SIP Testing Guide",
                subtitle = "App info, background limitations, and server testing checklist",
                onClick = onOpenAbout,
                testTag = "settings_about_row"
            )

            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsNavCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
