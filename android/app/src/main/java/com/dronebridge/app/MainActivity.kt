package com.dronebridge.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.view.SurfaceHolder
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.dronebridge.app.databinding.ActivityMainBinding
import com.dronebridge.app.service.TelemetryService
import com.dronebridge.app.dji.DJIManager
import com.dronebridge.app.network.BackendApi
import com.dronebridge.app.network.RetrofitClient
import kotlinx.coroutines.launch

/**
 * Main activity — shows DJI camera feed and manages telemetry service.
 */
class MainActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "MainActivity"
        private const val PERMISSION_REQUEST_CODE = 1001
        private val REQUIRED_PERMISSIONS = arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO,
        )
    }

    private lateinit var binding: ActivityMainBinding
    private lateinit var djiManager: DJIManager
    private val backendApi: BackendApi by lazy { RetrofitClient.api }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        djiManager = DJIManager(this)

        checkPermissions()
        setupUI()
    }

    private fun checkPermissions() {
        val ungrantedPermissions = REQUIRED_PERMISSIONS.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (ungrantedPermissions.isNotEmpty()) {
            ActivityCompat.requestPermissions(
                this,
                ungrantedPermissions.toTypedArray(),
                PERMISSION_REQUEST_CODE
            )
        } else {
            initializeDJI()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
                initializeDJI()
            } else {
                Toast.makeText(this, "Permissions required for DJI SDK", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun initializeDJI() {
        Log.i(TAG, "Initializing DJI connection...")
        binding.statusText.text = "Connecting to drone..."

        djiManager.initialize { connected ->
            runOnUiThread {
                if (connected) {
                    binding.statusText.text = "Connected to drone"
                    binding.statusIndicator.setBackgroundColor(getColor(android.R.color.holo_green_dark))
                    startTelemetryService()
                    setupVideoFeed()
                } else {
                    binding.statusText.text = "Drone not connected"
                    binding.statusIndicator.setBackgroundColor(getColor(android.R.color.holo_red_dark))
                }
            }
        }
    }

    private fun setupUI() {
        binding.btnStartStream.setOnClickListener {
            startTelemetryService()
            Toast.makeText(this, "Telemetry streaming started", Toast.LENGTH_SHORT).show()
        }

        binding.btnStopStream.setOnClickListener {
            stopTelemetryService()
            Toast.makeText(this, "Telemetry streaming stopped", Toast.LENGTH_SHORT).show()
        }

        binding.btnRefreshStatus.setOnClickListener {
            lifecycleScope.launch {
                djiManager.refreshStatus()
                updateStatusUI()
            }
        }
    }

    private fun setupVideoFeed() {
        try {
            djiManager.startVideoStream(binding.videoSurface.holder)
            binding.videoSurface.visibility = View.VISIBLE
            Log.i(TAG, "Video feed started")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start video feed: ${e.message}")
        }
    }

    private fun startTelemetryService() {
        val intent = Intent(this, TelemetryService::class.java)
        ContextCompat.startForegroundService(this, intent)
    }

    private fun stopTelemetryService() {
        val intent = Intent(this, TelemetryService::class.java)
        stopService(intent)
    }

    private fun updateStatusUI() {
        val status = djiManager.getLatestStatus()
        binding.statusText.text = buildString {
            append("Mode: ${status.flightMode}\n")
            append("Battery: ${status.batteryPercent}%\n")
            append("GPS: ${status.satelliteCount} sats\n")
            append("Alt: ${status.altitude}m | Spd: ${status.speed} m/s")
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        djiManager.cleanup()
    }
}
