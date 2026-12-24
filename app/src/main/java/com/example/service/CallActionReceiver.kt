package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.CodeCloudDialApplication
import com.example.MainActivity

class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext as? CodeCloudDialApplication ?: return
        val sipEngine = app.container.sipEngineManager
        when (intent?.action) {
            CallNotificationHelper.ACTION_ANSWER_CALL -> {
                sipEngine.acceptIncomingCall()
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    action = CallNotificationHelper.ACTION_OPEN_ACTIVE_CALL
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                context.startActivity(openIntent)
            }
            CallNotificationHelper.ACTION_DECLINE_CALL -> {
                sipEngine.rejectIncomingCall()
            }
            CallNotificationHelper.ACTION_END_CALL -> {
                sipEngine.endCurrentCall()
            }
            CallNotificationHelper.ACTION_TOGGLE_MUTE -> {
                sipEngine.toggleMute()
            }
        }
    }
}
