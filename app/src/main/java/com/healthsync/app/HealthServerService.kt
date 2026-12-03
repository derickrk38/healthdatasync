package com.healthsync.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.time.Instant
import java.time.temporal.ChronoUnit

class HealthServerService : Service() {

    private var server: HealthHttpServer? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(1, buildNotification())

        if (server == null) {
            val client = HealthConnectClient.getOrCreate(this)
            server = HealthHttpServer(8080, client).apply { start() }
        }
        return START_STICKY
    }

    private fun buildNotification(): Notification {
        val channelId = "health_sync_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "HealthSync Server",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("HealthSync Server Running")
            .setContentText("Listening on port 8080 for iPhone Shortcut")
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        server?.stop()
        server = null
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

class HealthHttpServer(
    port: Int,
    private val client: HealthConnectClient
) : NanoHTTPD(port) {

    override fun serve(session: IHTTPSession): Response {
        if (session.uri != "/health") {
            return newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Use /health")
        }

        return try {
            val json = runBlocking { fetchLatestHealthData() }
            newFixedLengthResponse(Response.Status.OK, "application/json", json.toString())
        } catch (e: Exception) {
            val err = JSONObject().put("error", e.message ?: "Unknown error")
            newFixedLengthResponse(Response.Status.INTERNAL_ERROR, "application/json", err.toString())
        }
    }

    private suspend fun fetchLatestHealthData(): JSONObject {
        val now = Instant.now()
        val range = TimeRangeFilter.before(now.plus(1, ChronoUnit.DAYS))

        val weights = client.readRecords(
            ReadRecordsRequest(WeightRecord::class, timeRangeFilter = range)
        ).records

        val bodyFats = client.readRecords(
            ReadRecordsRequest(BodyFatRecord::class, timeRangeFilter = range)
        ).records

        val latestWeight = weights.maxByOrNull { it.time }
        val latestBodyFat = bodyFats.maxByOrNull { it.time }

        return JSONObject().apply {
            if (latestWeight != null) {
                put("weight_lbs", latestWeight.weight.inPounds)
                put("weight_kg", latestWeight.weight.inKilograms)
                put("weight_time", latestWeight.time.toString())
            }
            if (latestBodyFat != null) {
                put("body_fat_percent", latestBodyFat.percentage.value)
                put("body_fat_time", latestBodyFat.time.toString())
            }
        }
    }
}
