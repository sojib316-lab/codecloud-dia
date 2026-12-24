package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.model.ActiveCallUiState
import com.example.domain.model.CallPhase

class CallNotificationHelper(private val context: Context) {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun createChannels() {
        val serviceChannel = NotificationChannel(
            CHANNEL_SIP_SERVICE,
            context.getString(R.string.notification_channel_service_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notification_channel_service_desc)
            setShowBadge(false)
        }

        val incomingChannel = NotificationChannel(
            CHANNEL_INCOMING_CALL,
            context.getString(R.string.notification_channel_incoming_call_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notification_channel_incoming_call_desc)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .build()
            )
            enableVibration(true)
        }

        val activeChannel = NotificationChannel(
            CHANNEL_ACTIVE_CALL,
            context.getString(R.string.notification_channel_active_call_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notification_channel_active_call_desc)
            setSound(null, null)
            setShowBadge(false)
        }

        val missedChannel = NotificationChannel(
            CHANNEL_MISSED_CALL,
            context.getString(R.string.notification_channel_missed_call_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notification_channel_missed_call_desc)
        }

        notificationManager.createNotificationChannels(
            listOf(serviceChannel, incomingChannel, activeChannel, missedChannel)
        )
    }

    fun buildServiceNotification(statusTitle: String, statusSubtitle: String): Notification {
        val openAppIntent = PendingIntent.getActivity(
            context,
            REQ_OPEN_APP,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_SIP_SERVICE)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(statusTitle)
            .setContentText(statusSubtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openAppIntent)
            .build()
    }

    fun buildIncomingCallNotification(callState: ActiveCallUiState): Notification {
        val fullScreenIntent = PendingIntent.getActivity(
            context,
            REQ_FULL_SCREEN_CALL,
            Intent(context, MainActivity::class.java).apply {
                action = ACTION_OPEN_INCOMING_CALL
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val answerIntent = PendingIntent.getBroadcast(
            context,
            REQ_ANSWER_CALL,
            Intent(context, CallActionReceiver::class.java).apply { action = ACTION_ANSWER_CALL },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val declineIntent = PendingIntent.getBroadcast(
            context,
            REQ_DECLINE_CALL,
            Intent(context, CallActionReceiver::class.java).apply { action = ACTION_DECLINE_CALL },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val callerLabel = callState.remoteDisplayName.ifBlank { callState.remoteAddress }
        val accountSub = if (callState.accountLabel.isNotBlank()) {
            "Incoming SIP call • ${callState.accountLabel}"
        } else {
            "Incoming SIP call"
        }

        return NotificationCompat.Builder(context, CHANNEL_INCOMING_CALL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(callerLabel)
            .setContentText(accountSub)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenIntent, true)
            .setContentIntent(fullScreenIntent)
            .addAction(0, "Decline", declineIntent)
            .addAction(0, "Answer", answerIntent)
            .build()
    }

    fun buildActiveCallNotification(callState: ActiveCallUiState): Notification {
        val openCallIntent = PendingIntent.getActivity(
            context,
            REQ_OPEN_CALL,
            Intent(context, MainActivity::class.java).apply {
                action = ACTION_OPEN_ACTIVE_CALL
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val muteIntent = PendingIntent.getBroadcast(
            context,
            REQ_TOGGLE_MUTE,
            Intent(context, CallActionReceiver::class.java).apply { action = ACTION_TOGGLE_MUTE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val hangupIntent = PendingIntent.getBroadcast(
            context,
            REQ_END_CALL,
            Intent(context, CallActionReceiver::class.java).apply { action = ACTION_END_CALL },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusLabel = when (callState.phase) {
            CallPhase.OutgoingDialing -> "Calling…"
            CallPhase.OutgoingRinging -> "Ringing…"
            CallPhase.Paused -> "On Hold"
            CallPhase.Connected -> "Ongoing SIP Call"
            else -> "SIP Call"
        }

        val caller = callState.remoteDisplayName.ifBlank { callState.remoteAddress }
        val muteLabel = if (callState.isMuted) "Unmute" else "Mute"

        return NotificationCompat.Builder(context, CHANNEL_ACTIVE_CALL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(caller)
            .setContentText(statusLabel)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setUsesChronometer(callState.phase == CallPhase.Connected)
            .setContentIntent(openCallIntent)
            .addAction(0, muteLabel, muteIntent)
            .addAction(0, "End Call", hangupIntent)
            .build()
    }

    fun showIncomingCallNotification(callState: ActiveCallUiState) {
        runCatching {
            notificationManager.notify(NOTIF_ID_CALL, buildIncomingCallNotification(callState))
        }
    }

    fun showActiveCallNotification(callState: ActiveCallUiState) {
        runCatching {
            notificationManager.notify(NOTIF_ID_CALL, buildActiveCallNotification(callState))
        }
    }

    fun cancelCallNotification() {
        notificationManager.cancel(NOTIF_ID_CALL)
    }

    fun showMissedCallNotification(callerName: String, remoteNumber: String) {
        val openRecentsIntent = PendingIntent.getActivity(
            context,
            REQ_OPEN_RECENTS,
            Intent(context, MainActivity::class.java).apply {
                action = ACTION_OPEN_RECENTS
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val display = callerName.ifBlank { remoteNumber }
        val notification = NotificationCompat.Builder(context, CHANNEL_MISSED_CALL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Missed SIP Call")
            .setContentText(display)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_MISSED_CALL)
            .setContentIntent(openRecentsIntent)
            .build()
        runCatching {
            notificationManager.notify((System.currentTimeMillis() % 100000).toInt() + 2000, notification)
        }
    }

    companion object {
        const val CHANNEL_SIP_SERVICE = "codecloud_dial_sip_service"
        const val CHANNEL_INCOMING_CALL = "codecloud_dial_incoming_calls"
        const val CHANNEL_ACTIVE_CALL = "codecloud_dial_active_calls"
        const val CHANNEL_MISSED_CALL = "codecloud_dial_missed_calls"

        const val NOTIF_ID_SERVICE = 1001
        const val NOTIF_ID_CALL = 1002

        const val ACTION_ANSWER_CALL = "com.example.ACTION_ANSWER_CALL"
        const val ACTION_DECLINE_CALL = "com.example.ACTION_DECLINE_CALL"
        const val ACTION_END_CALL = "com.example.ACTION_END_CALL"
        const val ACTION_TOGGLE_MUTE = "com.example.ACTION_TOGGLE_MUTE"
        const val ACTION_OPEN_INCOMING_CALL = "com.example.ACTION_OPEN_INCOMING_CALL"
        const val ACTION_OPEN_ACTIVE_CALL = "com.example.ACTION_OPEN_ACTIVE_CALL"
        const val ACTION_OPEN_RECENTS = "com.example.ACTION_OPEN_RECENTS"

        private const val REQ_OPEN_APP = 10
        private const val REQ_FULL_SCREEN_CALL = 11
        private const val REQ_ANSWER_CALL = 12
        private const val REQ_DECLINE_CALL = 13
        private const val REQ_OPEN_CALL = 14
        private const val REQ_TOGGLE_MUTE = 15
        private const val REQ_END_CALL = 16
        private const val REQ_OPEN_RECENTS = 17
    }
}
