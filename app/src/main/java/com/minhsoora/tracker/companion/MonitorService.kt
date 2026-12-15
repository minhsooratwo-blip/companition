package com.minhsoora.tracker.companion

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant

/**
 * Foreground service: the ONLY reliable, non-root way on modern Android to
 * keep a receiver alive long enough to catch SCREEN_ON / SCREEN_OFF /
 * USER_PRESENT, and to keep a periodic Health Connect read loop running
 * while the device is otherwise idle. Must show a persistent notification
 * while running - that's an Android platform requirement for foreground
 * services, not a design choice this project can opt out of.
 */
class MonitorService : Service() {

    private val scopeJob = Job()
    private val scope = CoroutineScope(Dispatchers.Default + scopeJob)

    private lateinit var prefs: Prefs
    private lateinit var ingestClient: IngestClient
    private lateinit var healthConnectBridge: HealthConnectBridge

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val type = when (intent.action) {
                Intent.ACTION_SCREEN_ON -> "SCREEN_ON"
                Intent.ACTION_SCREEN_OFF -> "SCREEN_OFF"
                Intent.ACTION_USER_PRESENT -> "USER_PRESENT"
                else -> return
            }
            val ts = System.currentTimeMillis()
            scope.launch { ingestClient.postScreenEvent(type, ts) }
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        ingestClient = IngestClient(prefs)
        healthConnectBridge = HealthConnectBridge(this)

        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        // Runtime registration (not manifest) is required - these are
        // protected broadcasts Android will not deliver to a manifest
        // receiver since Android 8.
        registerReceiver(screenReceiver, filter)

        startHealthConnectLoop()
        prefs.serviceEnabled = true
    }

    private fun startHealthConnectLoop() {
        scope.launch {
            // Report once, at startup, exactly which metrics the user has
            // granted - the Agent uses this to know what to expect and
            // what to honestly report as unavailable.
            val granted = healthConnectBridge.grantedPermissions().map { it }
            ingestClient.postGrantedPermissions(granted)

            var lastRead = Instant.now().minusSeconds(3600)
            while (true) {
                val intervalMs = prefs.healthConnectIntervalMinutes.coerceAtLeast(5) * 60_000L
                delay(intervalMs)
                val sample = healthConnectBridge.readSince(lastRead)
                lastRead = Instant.now()
                // Only POST if we actually found something - an empty
                // object would otherwise look like "zero steps", which is
                // exactly the kind of fabricated data this project avoids.
                if (sample.length() > 1) {
                    ingestClient.postHealthSample(sample)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // START_STICKY: ask Android to recreate the service if it's killed
        // under memory pressure, matching the Node Agent's own crash-restart
        // philosophy. Android may still refuse under aggressive battery
        // optimization - that's a user-configurable OS setting, not
        // something this app can override without the user's consent.
        return START_STICKY
    }

    override fun onDestroy() {
        prefs.serviceEnabled = false
        try { unregisterReceiver(screenReceiver) } catch (_: IllegalArgumentException) { }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "MinhSooraTracker Companion", NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Dich vu nen theo doi man hinh va du lieu suc khoe cho MinhSooraTracker Agent"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("MinhSooraTracker dang theo doi")
            .setContentText("Dang gui su kien man hinh / suc khoe ve Agent tren Termux")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()

    companion object {
        private const val CHANNEL_ID = "minhsoora_companion_service"
        private const val NOTIFICATION_ID = 1
    }
}
