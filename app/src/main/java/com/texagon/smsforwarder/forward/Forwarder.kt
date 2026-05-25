package com.texagon.smsforwarder.forward

import android.content.Context
import android.telephony.SmsManager
import android.util.Log
import com.texagon.smsforwarder.data.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * Hand-rolled forwarder. Two sinks:
 *   1. SMS via SmsManager (uses the device's SIM).
 *   2. ntfy via plain HTTP POST (no OkHttp dependency — keeps the APK small).
 */
object Forwarder {

    private const val TAG = "Forwarder"

    suspend fun forward(
        context: Context,
        sender: String,
        body: String,
        settings: SettingsStore
    ) {
        val payload = buildString {
            append("From: ").append(sender).append('\n').append(body)
        }

        val dests = settings.destinationNumbers
        Log.i(
            TAG,
            "forward(): from=$sender bodyLen=${body.length} " +
                "smsToggle=${settings.forwardSmsEnabled} destCount=${dests.size} " +
                "ntfyToggle=${settings.forwardNtfyEnabled} url='${settings.ntfyUrl}' " +
                "tokenLen=${settings.ntfyToken.length}"
        )

        if (settings.forwardSmsEnabled && dests.isNotEmpty()) {
            for (dest in dests) {
                sendSms(context, dest, payload)
            }
        } else {
            Log.i(TAG, "skip SMS sink (toggle=${settings.forwardSmsEnabled}, destCount=${dests.size})")
        }
        if (settings.forwardNtfyEnabled && settings.ntfyUrl.isNotBlank()) {
            postNtfy(settings.ntfyUrl, settings.ntfyToken, sender, body)
        } else {
            Log.i(TAG, "skip ntfy sink (toggle=${settings.forwardNtfyEnabled}, urlBlank=${settings.ntfyUrl.isBlank()})")
        }
    }

    private fun sendSms(context: Context, dest: String, text: String) {
        try {
            val sm = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
            val parts = sm.divideMessage(text)
            sm.sendMultipartTextMessage(dest, null, parts, null, null)
        } catch (t: Throwable) {
            Log.e(TAG, "sendSms failed", t)
        }
    }

    private suspend fun postNtfy(
        url: String,
        token: String,
        sender: String,
        body: String
    ): Unit = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            Log.i(TAG, "postNtfy(): POST $url (token=${token.isNotBlank()})")
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Content-Type", "text/plain; charset=utf-8")
                setRequestProperty("Title", "SMS from $sender")
                setRequestProperty("Tags", "envelope_with_arrow")
                if (token.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer $token")
                }
            }
            conn.outputStream.use { it.write(body.toByteArray(StandardCharsets.UTF_8)) }
            val code = conn.responseCode
            val respBody = try {
                val s = if (code in 200..299) conn.inputStream else conn.errorStream
                s?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() } ?: ""
            } catch (_: Throwable) { "" }
            Log.i(TAG, "postNtfy(): code=$code body=${respBody.take(300)}")
            if (code !in 200..299) {
                Log.w(TAG, "ntfy non-2xx: $code body=${respBody.take(300)}")
            }
        } catch (t: Throwable) {
            Log.e(TAG, "postNtfy failed for url=$url", t)
        } finally {
            conn?.disconnect()
        }
    }
}
