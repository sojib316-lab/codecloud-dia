package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.model.ActiveCallUiState
import com.example.domain.model.AudioRoute
import com.example.domain.model.CallPhase
import com.example.domain.model.SipUriFormatter
import com.example.ui.components.ContactAvatar
import com.example.ui.components.EncryptionBadge
import com.example.ui.theme.CallEndRed
import com.example.ui.theme.CallTimerTextStyle
import com.example.ui.theme.DialpadDigitTextStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveCallScreen(
    callState: ActiveCallUiState,
    onToggleMute: () -> Unit,
    onToggleHold: () -> Unit,
    onSelectAudioRoute: (AudioRoute) -> Unit,
    onSendDtmf: (Char) -> Unit,
    onEndCall: () -> Unit,
    onMinimize: () -> Unit
) {
    var showDtmfSheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var dtmfSequence by remember { mutableStateOf("") }

    val initials = callState.remoteDisplayName
        .trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifEmpty { "S" }

    val statusText = when (callState.phase) {
        CallPhase.OutgoingDialing -> "Calling…"
        CallPhase.OutgoingRinging -> "Ringing…"
        CallPhase.Paused -> "On Hold"
        CallPhase.Connected -> SipUriFormatter.formatDuration(callState.durationSeconds)
        else -> "Connecting…"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .testTag("active_call_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top header bar
        Row(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onMinimize,
                modifier = Modifier.testTag("active_call_minimize_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Minimize call screen",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (callState.accountLabel.isNotBlank()) {
                Text(
                    text = callState.accountLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            EncryptionBadge(
                label = callState.mediaEncryptionLabel,
                isEncrypted = callState.isEncryptedMedia
            )
        }

        // Caller identity & live timer
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 16.dp)
        ) {
            ContactAvatar(
                displayName = callState.remoteDisplayName,
                initials = initials,
                photoUri = null,
                size = 88.dp
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = callState.remoteDisplayName.ifBlank { callState.remoteAddress },
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            if (callState.remoteAddress.isNotBlank() &&
                callState.remoteAddress != callState.remoteDisplayName
            ) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = callState.remoteAddress,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = statusText,
                style = CallTimerTextStyle,
                color = if (callState.phase == CallPhase.Paused) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.testTag("active_call_status_timer")
            )
        }

        // Control Grid + Hangup
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                CallControlTile(
                    icon = if (callState.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    label = if (callState.isMuted) "Unmute" else "Mute",
                    isActive = callState.isMuted,
                    onClick = onToggleMute,
                    testTag = "active_call_mute_button"
                )
                CallControlTile(
                    icon = Icons.Rounded.Dialpad,
                    label = "Keypad",
                    isActive = showDtmfSheet,
                    onClick = { showDtmfSheet = true },
                    testTag = "active_call_keypad_button"
                )
                val audioIcon = when (callState.activeAudioRoute) {
                    AudioRoute.SPEAKER -> Icons.AutoMirrored.Rounded.VolumeUp
                    AudioRoute.BLUETOOTH -> Icons.Rounded.BluetoothAudio
                    AudioRoute.WIRED_HEADSET -> Icons.Rounded.Headset
                    AudioRoute.EARPIECE -> Icons.Rounded.PhoneInTalk
                }
                CallControlTile(
                    icon = audioIcon,
                    label = callState.activeAudioRoute.label,
                    isActive = callState.activeAudioRoute != AudioRoute.EARPIECE,
                    onClick = {
                        if (callState.availableAudioRoutes.size <= 2) {
                            val next = if (callState.activeAudioRoute == AudioRoute.SPEAKER) {
                                AudioRoute.EARPIECE
                            } else {
                                AudioRoute.SPEAKER
                            }
                            onSelectAudioRoute(next)
                        } else {
                            showAudioSheet = true
                        }
                    },
                    testTag = "active_call_audio_button"
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                CallControlTile(
                    icon = if (callState.isOnHold) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    label = if (callState.isOnHold) "Resume" else "Hold",
                    isActive = callState.isOnHold,
                    onClick = onToggleHold,
                    testTag = "active_call_hold_button"
                )
                CallControlTile(
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    label = "Audio Route",
                    isActive = false,
                    onClick = { showAudioSheet = true },
                    testTag = "active_call_route_picker_button"
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            Surface(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onEndCall)
                    .testTag("active_call_end_button"),
                shape = CircleShape,
                color = CallEndRed
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.CallEnd,
                        contentDescription = "End Call",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showDtmfSheet) {
        ModalBottomSheet(onDismissRequest = { showDtmfSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = dtmfSequence.ifEmpty { "In-Call DTMF Keypad" },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(16.dp))
                val keys = listOf(
                    listOf('1', '2', '3'),
                    listOf('4', '5', '6'),
                    listOf('7', '8', '9'),
                    listOf('*', '0', '#')
                )
                keys.forEach { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        row.forEach { digit ->
                            Surface(
                                modifier = Modifier
                                    .size(width = 82.dp, height = 56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        dtmfSequence += digit
                                        onSendDtmf(digit)
                                    },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = digit.toString(),
                                        style = DialpadDigitTextStyle,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showAudioSheet) {
        ModalBottomSheet(onDismissRequest = { showAudioSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Select Audio Output",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                callState.availableAudioRoutes.forEach { route ->
                    val selected = route == callState.activeAudioRoute
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable {
                                onSelectAudioRoute(route)
                                showAudioSheet = false
                            },
                        shape = MaterialTheme.shapes.medium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    ) {
                        Text(
                            text = route.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun CallControlTile(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.widthIn(min = 84.dp)
    ) {
        Surface(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .clickable(onClick = onClick)
                .testTag(testTag),
            shape = CircleShape,
            color = if (isActive) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surface
            }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        1.dp,
                        if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (isActive) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
