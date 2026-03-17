package com.dronebridge.app.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * Retrofit API interface for the Next.js backend.
 */
interface BackendApi {

    // --- Telemetry ---
    @POST("api/telemetry")
    suspend fun sendTelemetry(@Body body: TelemetryPayload): Response<Any>

    // --- Health ---
    @POST("api/health")
    suspend fun sendHealth(@Body body: HealthPayload): Response<Any>

    // --- Errors ---
    @POST("api/errors")
    suspend fun sendError(@Body body: ErrorPayload): Response<Any>

    // --- Notifications ---
    @POST("api/notifications")
    suspend fun sendNotification(@Body body: NotificationPayload): Response<Any>
}

// ---- Payload data classes ----

data class TelemetryPayload(
    val serialNumber: String,
    val latitude: Double,
    val longitude: Double,
    val altitude: Double,
    val heading: Double,
    val speed: Double,
    val batteryPct: Double,
    val signalStr: Double
)

data class HealthPayload(
    val serialNumber: String,
    val flightMode: String,
    val gpsSignal: Int,
    val satelliteCount: Int,
    val batteryVoltage: Double,
    val batteryTemperature: Double,
    val motorStatus: Map<String, String>,
    val imuStatus: String,
    val compassStatus: String,
    val visionSensorStatus: String,
    val controllerBattery: Double,
    val controllerSignal: Double
)

data class ErrorPayload(
    val serialNumber: String,
    val level: String = "ERROR",
    val code: String? = null,
    val message: String,
    val details: String? = null
)

data class NotificationPayload(
    val serialNumber: String,
    val type: String = "INFO",
    val title: String,
    val message: String
)
