package com.dronebridge.app.service

import android.app.*
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.dronebridge.app.MainActivity
import com.dronebridge.app.dji.DJIManager
import com.dronebridge.app.network.*
import dji.sdk.keyvalue.key.FlightControllerKey
import dji.sdk.keyvalue.key.KeyTools
import dji.v5.manager.KeyManager
import kotlinx.coroutines.*

/**
 * Foreground service that periodically sends telemetry and health data to the backend.
 * Also captures DJI notifications/warnings and forwards them.
 */
class TelemetryService : Service() {

    companion object {
        private const val TAG = "TelemetryService"
        private const val CHANNEL_ID = "drone_telemetry_channel"
        private const val NOTIFICATION_ID = 1
        private const val TELEMETRY_INTERVAL_MS = 1000L  // 1 second
        private const val HEALTH_INTERVAL_MS = 5000L      // 5 seconds
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val api: BackendApi by lazy { RetrofitClient.api }
    private lateinit var djiManager: DJIManager
    private var serialNumber: String = "UNKNOWN"

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification("Starting telemetry..."))

        djiManager = DJIManager(this)
        djiManager.initialize { connected ->
            Log.i(TAG, "Service DJI connection: $connected")
        }

        // Try to get drone serial number
        try {
            val sn = KeyManager.getInstance().getValue(
                KeyTools.createKey(FlightControllerKey.KeySerialNumber)
            )
            if (sn != null) serialNumber = sn
        } catch (e: Exception) {
            Log.w(TAG, "Could not get serial number: ${e.message}")
        }

        startTelemetryLoop()
        startHealthLoop()
        listenForDJIWarnings()
    }

    private fun startTelemetryLoop() {
        scope.launch {
            while (isActive) {
                try {
                    val status = djiManager.getLatestStatus()
                    if (status.latitude != 0.0 || status.longitude != 0.0) {
                        val payload = TelemetryPayload(
                            serialNumber = serialNumber,
                            latitude = status.latitude,
                            longitude = status.longitude,
                            altitude = status.altitude,
                            heading = status.heading,
                            speed = status.speed,
                            batteryPct = status.batteryPercent,
                            signalStr = status.signalStrength
                        )

                        val response = api.sendTelemetry(payload)
                        if (!response.isSuccessful) {
                            Log.w(TAG, "Telemetry send failed: ${response.code()}")
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Telemetry error: ${e.message}")
                }
                delay(TELEMETRY_INTERVAL_MS)
            }
        }
    }

    private fun startHealthLoop() {
        scope.launch {
            while (isActive) {
                try {
                    val status = djiManager.getLatestStatus()
                    val payload = HealthPayload(
                        serialNumber = serialNumber,
                        flightMode = status.flightMode,
                        gpsSignal = status.gpsSignal,
                        satelliteCount = status.satelliteCount,
                        batteryVoltage = status.batteryVoltage,
                        batteryTemperature = status.batteryTemperature,
                        motorStatus = status.motorStatus.ifEmpty { mapOf("all" to "NORMAL") },
                        imuStatus = status.imuStatus,
                        compassStatus = status.compassStatus,
                        visionSensorStatus = status.visionSensorStatus,
                        controllerBattery = status.controllerBattery,
                        controllerSignal = status.controllerSignal
                    )

                    val response = api.sendHealth(payload)
                    if (!response.isSuccessful) {
                        Log.w(TAG, "Health send failed: ${response.code()}")
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Health error: ${e.message}")
                }
                delay(HEALTH_INTERVAL_MS)
            }
        }
    }

    private fun listenForDJIWarnings() {
        // Listen for flight controller warnings / tip messages
        try {
            KeyManager.getInstance().listen(
                KeyTools.createKey(FlightControllerKey.KeyAreMotorsOn), this
            ) { oldValue, newValue ->
                if (oldValue == true && newValue == false) {
                    sendNotificationToBackend("WARNING", "Motors Stopped", "Drone motors have been stopped")
                } else if (oldValue == false && newValue == true) {
                    sendNotificationToBackend("INFO", "Motors Started", "Drone motors are now running")
                }
            }

            KeyManager.getInstance().listen(
                KeyTools.createKey(FlightControllerKey.KeyIsLowBatteryWarning), this
            ) { _, newValue ->
                if (newValue == true) {
                    sendNotificationToBackend("ALERT", "Low Battery Warning", "Drone battery is critically low!")
                }
            }

            KeyManager.getInstance().listen(
                KeyTools.createKey(FlightControllerKey.KeyIsSeriousLowBatteryWarning), this
            ) { _, newValue ->
                if (newValue == true) {
                    sendNotificationToBackend("ALERT", "CRITICAL Battery", "Drone battery is critically low — forced landing imminent!")
                }
            }

            // Home point update
            KeyManager.getInstance().listen(
                KeyTools.createKey(FlightControllerKey.KeyHomeLocation), this
            ) { _, newValue ->
                newValue?.let {
                    sendNotificationToBackend("INFO", "Home Point Updated",
                        "Home point set to ${it.latitude}, ${it.longitude}")
                }
            }

            Log.i(TAG, "DJI warning listeners registered")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register warning listeners: ${e.message}")
        }
    }

    private fun sendNotificationToBackend(type: String, title: String, message: String) {
        scope.launch {
            try {
                api.sendNotification(
                    NotificationPayload(
                        serialNumber = serialNumber,
                        type = type,
                        title = title,
                        message = message
                    )
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to send notification: ${e.message}")
            }
        }
    }

    private fun sendErrorToBackend(level: String, message: String, code: String? = null) {
        scope.launch {
            try {
                api.sendError(
                    ErrorPayload(
                        serialNumber = serialNumber,
                        level = level,
                        code = code,
                        message = message
                    )
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to send error: ${e.message}")
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Drone Telemetry",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Streams telemetry data to the command center"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(content: String): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Drone Bridge Active")
            .setContentText(content)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
        djiManager.cleanup()
        try {
            KeyManager.getInstance().cancelListen(this)
        } catch (_: Exception) {}
        Log.i(TAG, "TelemetryService destroyed")
    }
}
