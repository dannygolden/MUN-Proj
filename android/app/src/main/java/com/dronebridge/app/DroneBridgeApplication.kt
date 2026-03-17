package com.dronebridge.app

import android.app.Application
import android.content.Context
import android.util.Log
import dji.v5.common.error.IDJIError
import dji.v5.common.register.DJISDKInitEvent
import dji.v5.manager.SDKManager
import dji.v5.manager.interfaces.SDKManagerCallback

/**
 * Application class — initializes the DJI MSDK v5.
 */
class DroneBridgeApplication : Application() {

    companion object {
        private const val TAG = "DroneBridgeApp"
        lateinit var instance: DroneBridgeApplication
            private set
    }

    override fun attachBaseContext(base: Context?) {
        super.attachBaseContext(base)
        instance = this
    }

    override fun onCreate() {
        super.onCreate()
        registerDJISDK()
    }

    private fun registerDJISDK() {
        SDKManager.getInstance().init(this, object : SDKManagerCallback {

            override fun onRegisterSuccess() {
                Log.i(TAG, "DJI SDK registered successfully")
            }

            override fun onRegisterFailure(error: IDJIError?) {
                Log.e(TAG, "DJI SDK registration failed: ${error?.description()}")
            }

            override fun onProductConnect(productId: Int) {
                Log.i(TAG, "Product connected: $productId")
            }

            override fun onProductDisconnect(productId: Int) {
                Log.w(TAG, "Product disconnected: $productId")
            }

            override fun onProductChanged(productId: Int) {
                Log.i(TAG, "Product changed: $productId")
            }

            override fun onInitProcess(event: DJISDKInitEvent?, totalProcess: Int) {
                Log.d(TAG, "SDK init process: ${event?.name}, total: $totalProcess")
            }

            override fun onDatabaseDownloadProgress(current: Long, total: Long) {
                Log.d(TAG, "Database download: $current / $total")
            }
        })
    }
}
