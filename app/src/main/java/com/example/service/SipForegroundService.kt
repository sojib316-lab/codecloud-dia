package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.example.CodeCloudDialApplication
import com.example.domain.model.RegistrationState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class SipForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val app = application as CodeCloudDialApplication
        val container = app.container
        container.notificationHelper.createChannels()
        startForegroundCompat(
            container.notificationHelper.buildServiceNotification(
                statusTitle = "CodeCloud.BD Dial",
                statusSubtitle = "Initializing SIP connection…"
            )
        )
        container.sipEngineManager.startEngine()

        serviceScope.launch {
            combine(
                container.sipEngineManager.registrationStates,
                container.sipEngineManager.activeCallState,
                container.sipEngineManager.networkStatus
            ) { regStates, callState, netStatus ->
                Triple(regStates, callState, netStatus)
            }.collect { (regStates, callState, netStatus) ->
                val title = if (callState.hasActiveSession) {
                    "Active Call • ${callState.remoteDisplayName}"
                } else {
                    "CodeCloud.BD Dial"
                }
                val subtitle = when {
                    callState.hasActiveSession -> "Tap to return to call"
                    !netStatus.isConnected -> "Offline — waiting for network"
                    regStates.values.any { it is RegistrationState.Registered } -> {
                        val count = regStates.values.count { it is RegistrationState.Registered }
                        "$count SIP account(s) registered • ${netStatus.transportLabel}"
                    }
                    regStates.values.any { it is RegistrationState.Registering } ->
                        "Registering SIP account…"
                    regStates.values.any { it is RegistrationState.Failed } ->
                        "Registration failed — tap to review"
                    else -> "Ready • Add or enable a SIP account"
                }
                val notif = container.notificationHelper.buildServiceNotification(title, subtitle)
                startForegroundCompat(notif)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_SERVICE) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundCompat(notification: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                CallNotificationHelper.NOTIF_ID_SERVICE,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
            )
        } else {
            startForeground(CallNotificationHelper.NOTIF_ID_SERVICE, notification)
        }
    }

    companion object {
        const val ACTION_STOP_SERVICE = "com.example.ACTION_STOP_SIP_SERVICE"

        fun start(context: Context) {
            val intent = Intent(context, SipForegroundService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, SipForegroundService::class.java).apply {
                action = ACTION_STOP_SERVICE
            }
            context.startService(intent)
        }
    }
}
