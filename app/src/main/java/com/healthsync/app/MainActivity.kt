package com.healthsync.app

import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.lifecycle.lifecycleScope
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.net.Inet4Address
import java.net.NetworkInterface
import java.time.Instant
import java.time.temporal.ChronoUnit

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var healthConnectClient: HealthConnectClient
    private var server: HealthHttpServer? = null

    private val permissions = setOf(
        HealthPermission.getReadPermission(WeightRecord::class),
        HealthPermission.getReadPermission(BodyFatRecord::class)
    )

    private val requestPermissionsLauncher = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        if (granted.containsAll(permissions)) {
            startLocalServer()
        } else {
            statusText.text = "Permissions denied. Tap the button to grant Health Connect access."
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        statusText = TextView(this).apply {
            text = "Checking Health Connect..."
            textSize = 18f
            setPadding(0, 0, 0, 48)
        }

        val permissionButton = Button(this).apply {
            text = "Grant Health Connect Permissions"
            setOnClickListener {
                requestPermissionsLauncher.launch(permissions)
            }
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 120, 48, 48)
            addView(statusText)
            addView(permissionButton)
        }
        setContentView(layout)

        if (HealthConnectClient.getSdkStatus(this) != HealthConnectClient.SDK_AVAILABLE) {
            statusText.text = "Health Connect is not installed or available on this device."
            return
        }

        healthConnectClient = HealthConnectClient.getOrCreate(this)

        lifecycleScope.launch {
            val granted = healthConnectClient.permissionController.getGrantedPermissions()
            if (granted.containsAll(permissions)) {
                startLocalServer()
            } else {
                statusText.text = "Tap the button below to grant Weight & Body Fat access."
            }
        }
    }

    private fun startLocalServer() {
        if (server != null) return
        try {
            server = HealthHttpServer(8080, healthConnectClient).apply { start() }
            val ip = getLocalIpAddress() ?: "UNKNOWN_IP"
            statusText.text = "Server running!\n\nEndpoint:\nhttp://$ip:8080/health\n\nKeep this app open while running your iPhone Shortcut."
        } catch (e: Exception) {
            statusText.text = "Failed to start server: ${e.message}"
        }
    }

    private fun getLocalIpAddress(): String? {
        val interfaces = NetworkInterface.getNetworkInterfaces()
        while (interfaces.hasMoreElements()) {
            val intf = interfaces.nextElement()
            val addrs = intf.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (!addr.isLoopbackAddress && addr is Inet4Address) {
                    return addr.hostAddress
                }
            }
        }
        return null
    }

    override fun onDestroy() {
        super.onDestroy()
        server?.stop()
    }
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
        // Remove the 30-day lower bound and add a 1-day buffer for timezone offsets
        val range = TimeRangeFilter.before(now.plus(1, ChronoUnit.DAYS))

        val granted = client.permissionController.getGrantedPermissions()

        val weights = client.readRecords(
            ReadRecordsRequest(WeightRecord::class, timeRangeFilter = range)
        ).records

        val bodyFats = client.readRecords(
            ReadRecordsRequest(BodyFatRecord::class, timeRangeFilter = range)
        ).records

        val latestWeight = weights.maxByOrNull { it.time }
        val latestBodyFat = bodyFats.maxByOrNull { it.time }

        return JSONObject().apply {
            put("debug_granted_permissions", granted.joinToString(", "))
            put("debug_weight_count", weights.size)
            put("debug_body_fat_count", bodyFats.size)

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
