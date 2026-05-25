package com.texagon.smsforwarder.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.texagon.smsforwarder.data.SettingsStore
import com.texagon.smsforwarder.forward.Forwarder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val settings = SettingsStore(context)
        if (!settings.enabled) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val bySender = messages.groupBy { it.originatingAddress ?: "unknown" }

        val pending = goAsync()
        scope.launch {
            try {
                for ((sender, parts) in bySender) {
                    val body = parts.joinToString(separator = "") { it.messageBody.orEmpty() }
                    Forwarder.forward(context, sender, body, settings)
                }
            } catch (t: Throwable) {
                Log.e(TAG, "forward failed", t)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "SmsReceiver"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
