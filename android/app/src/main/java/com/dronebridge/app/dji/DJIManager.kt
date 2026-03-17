package com.dronebridge.app.dji

import android.content.Context
import android.util.Log
import android.view.SurfaceHolder
import dji.sdk.keyvalue.key.FlightControllerKey
import dji.sdk.keyvalue.key.BatteryKey
import dji.sdk.keyvalue.key.RemoteControllerKey
import dji.sdk.keyvalue.key.KeyTools
import dji.v5.manager.KeyManager
import dji.v5.manager.datacenter.MediaDataCenter
import dji.v5.manager.interfaces.ICameraStreamManager

/**
 * Manages DJI MSDK v5 interactions — telemetry, health, video, and notifications.
 */
class DJIManager(private val context: Context) {

    companion object {
        private const val TAG = "DJIManager"
    }

    data class DroneStatus(
        val flightMode: String = "UNKNOWN",
        val latitude: Double = 0.0,
        val longitude: Double = 0.0,
        val altitude: Double = 0.0,
        val heading: Double = 0.0,
        val speed: Double = 0.0,
        val batteryPercent: Double = 0.0,
        val batteryVoltage: Double = 0.0,
        val batteryTemperature: Double = 0.0,
        val signalStrength: Double = 0.0,
        val satelliteCount: Int = 0,
        val gpsSignal: Int = 0,
        val imuStatus: String = "UNKNOWN",
        val compassStatus: String = "UNKNOWN",
        val motorStatus: Map<String, String> = emptyMap(),
        val visionSensorStatus: String = "UNKNOWN",
        val controllerBattery: Double = 0.0,
        val controllerSignal: Double = 0.0,
        val isConnected: Boolean = false
    )

    private var latestStatus = DroneStatus()
    private var connectionCallback: ((Boolean) -> Unit)? = null

    /**
     * Initialize DJI SDK connection and start listening for key changes.
     */
    fun initialize(onConnectionChange: (Boolean) -> Unit) {
        connectionCallback = onConnectionChange

        try {
            // Listen for aircraft location
            KeyManager.getInstance().listen(
                KeyTools.createKey(FlightControllerKey.KeyAircraftLocation), this
            ) { newValue ->
                newValue?.let { location ->
                    latestStatus = latestStatus.copy(
                        latitude = location.latitude,
                        longitude = location.longitude
                    )
                }
            }

            // Listen for altitude
            KeyManager.getInstance().listen(
                KeyTools.createKey(FlightControllerKey.KeyAltitude), this
            ) { newValue ->
                newValue?.let {
                    latestStatus = latestStatus.copy(altitude = it.toDouble())
                }
            }

            // Listen for velocity (speed)
            KeyManager.getInstance().listen(
                KeyTools.createKey(FlightControllerKey.KeyAircraftVelocity), this
            ) { newValue ->
                newValue?.let { velocity ->
                    val speed = Math.sqrt(
                        velocity.x * velocity.x +
                        velocity.y * velocity.y +
                        velocity.z * velocity.z
                    )
                    latestStatus = latestStatus.copy(speed = speed)
                }
            }

            // Listen for heading / compass
            KeyManager.getInstance().listen(
                KeyTools.createKey(FlightControllerKey.KeyCompassHeading), this
            ) { newValue ->
                newValue?.let {
                    latestStatus = latestStatus.copy(heading = it.toDouble())
                }
            }

            // Listen for GPS satellite count
            KeyManager.getInstance().listen(
                KeyTools.createKey(FlightControllerKey.KeyGPSSatelliteCount), this
            ) { newValue ->
                newValue?.let {
                    latestStatus = latestStatus.copy(satelliteCount = it)
                }
            }

            // Listen for GPS signal level
            KeyManager.getInstance().listen(
                KeyTools.createKey(FlightControllerKey.KeyGPSSignalLevel), this
            ) { newValue ->
                newValue?.let {
                    latestStatus = latestStatus.copy(gpsSignal = it.value())
                }
            }

            // Listen for flight mode
            KeyManager.getInstance().listen(
                KeyTools.createKey(FlightControllerKey.KeyFlightMode), this
            ) { newValue ->
                newValue?.let {
                    latestStatus = latestStatus.copy(flightMode = it.name)
                }
            }

            // Listen for battery percentage
            KeyManager.getInstance().listen(
                KeyTools.createKey(BatteryKey.KeyChargeRemainingInPercent), this
            ) { newValue ->
                newValue?.let {
                    latestStatus = latestStatus.copy(batteryPercent = it.toDouble())
                }
            }

            // Listen for battery voltage
            KeyManager.getInstance().listen(
                KeyTools.createKey(BatteryKey.KeyVoltage), this
            ) { newValue ->
                newValue?.let {
                    latestStatus = latestStatus.copy(batteryVoltage = it.toDouble() / 1000.0)
                }
            }

            // Listen for battery temperature
            KeyManager.getInstance().listen(
                KeyTools.createKey(BatteryKey.KeyBatteryTemperature), this
            ) { newValue ->
                newValue?.let {
                    latestStatus = latestStatus.copy(batteryTemperature = it.toDouble() / 10.0)
                }
            }

            // Listen for remote controller battery
            KeyManager.getInstance().listen(
                KeyTools.createKey(RemoteControllerKey.KeyChargeRemainingInPercent), this
            ) { newValue ->
                newValue?.let {
                    latestStatus = latestStatus.copy(controllerBattery = it.toDouble())
                }
            }

            // Listen for connection status
            KeyManager.getInstance().listen(
                KeyTools.createKey(FlightControllerKey.KeyConnection), this
            ) { newValue ->
                val connected = newValue == true
                latestStatus = latestStatus.copy(isConnected = connected)
                connectionCallback?.invoke(connected)
                Log.i(TAG, "Drone connection: $connected")
            }

            Log.i(TAG, "DJI key listeners registered")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize DJI listeners: ${e.message}", e)
        }
    }

    /**
     * Start the camera video stream on the given surface.
     */
    fun startVideoStream(surfaceHolder: SurfaceHolder) {
        try {
            val streamManager = MediaDataCenter.getInstance().cameraStreamManager
            streamManager.putCameraStreamSurface(
                ICameraStreamManager.FramePosition.POSITION_MAIN,
                surfaceHolder.surface,
                surfaceHolder.surfaceFrame.width(),
                surfaceHolder.surfaceFrame.height(),
                ICameraStreamManager.ScaleType.CENTER_INSIDE
            )
            Log.i(TAG, "Camera stream started on surface")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start camera stream: ${e.message}", e)
        }
    }

    /**
     * Get the latest aggregated status snapshot.
     */
    fun getLatestStatus(): DroneStatus = latestStatus

    /**
     * Force-refresh key values.
     */
    suspend fun refreshStatus() {
        // Status is continuously updated via listeners; this is a no-op placeholder
        Log.d(TAG, "Status refresh requested")
    }

    /**
     * Clean up listeners.
     */
    fun cleanup() {
        try {
            KeyManager.getInstance().cancelListen(this)
            Log.i(TAG, "DJI listeners cleaned up")
        } catch (e: Exception) {
            Log.e(TAG, "Cleanup error: ${e.message}")
        }
    }
}
