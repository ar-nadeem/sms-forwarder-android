package com.texagon.smsforwarder

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class App : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java)

        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_SERVICE,
                "SMS Forwarder running",
                NotificationManager.IMPORTANCE_MIN
            ).apply { description = "Ongoing notification while forwarding is active." }
        )

        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_EVENTS,
                "Forwarding events",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Per-message forwarding results." }
        )
    }

    companion object {
        const val CHANNEL_SERVICE = "sf_service"
        const val CHANNEL_EVENTS = "sf_events"
    }
}
