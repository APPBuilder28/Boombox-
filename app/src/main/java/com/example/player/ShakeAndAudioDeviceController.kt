package com.example.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import kotlin.math.sqrt

/**
 * Hardware controller for:
 * 1) Real accelerometer shake-to-skip detection using SensorManager (with cooldown debounce).
 * 2) Real Bluetooth / wired headset connection monitoring using AudioManager.AudioDeviceCallback
 *    and ACTION_AUDIO_BECOMING_NOISY (zero extra runtime permissions required).
 */
class ShakeAndAudioDeviceController(
    private val context: Context,
    private val onShakeDetected: () -> Unit,
    private val onAudioBecomingNoisy: () -> Unit,
    private val onBluetoothAudioConnected: () -> Unit,
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var isShakeRegistered = false
    private var lastShakeTimeMs = 0L
    private var isAudioCallbacksRegistered = false

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                onAudioBecomingNoisy()
            }
        }
    }

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            val devices = addedDevices ?: return
            val hasBluetoothAudio = devices.any { dev ->
                dev.isSink && (
                    dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                        dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                        dev.type == AudioDeviceInfo.TYPE_HEARING_AID
                    )
            }
            if (hasBluetoothAudio) {
                onBluetoothAudioConnected()
            }
        }
    }

    fun startAudioDeviceMonitoring() {
        if (isAudioCallbacksRegistered) return
        isAudioCallbacksRegistered = true
        runCatching {
            audioManager.registerAudioDeviceCallback(audioDeviceCallback, mainHandler)
        }
        runCatching {
            val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            context.registerReceiver(noisyReceiver, filter)
        }
    }

    fun setShakeEnabled(enabled: Boolean) {
        if (enabled && !isShakeRegistered && accelerometer != null) {
            isShakeRegistered = sensorManager?.registerListener(
                this,
                accelerometer,
                SensorManager.SENSOR_DELAY_UI,
            ) == true
        } else if (!enabled && isShakeRegistered) {
            runCatching { sensorManager?.unregisterListener(this) }
            isShakeRegistered = false
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val values = event?.values ?: return
        val gX = values[0] / SensorManager.GRAVITY_EARTH
        val gY = values[1] / SensorManager.GRAVITY_EARTH
        val gZ = values[2] / SensorManager.GRAVITY_EARTH
        val gForce = sqrt(gX * gX + gY * gY + gZ * gZ)

        if (gForce > 2.35f) {
            val now = System.currentTimeMillis()
            if (now - lastShakeTimeMs > 1200L) {
                lastShakeTimeMs = now
                mainHandler.post { onShakeDetected() }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    fun release() {
        setShakeEnabled(false)
        if (isAudioCallbacksRegistered) {
            isAudioCallbacksRegistered = false
            runCatching { audioManager.unregisterAudioDeviceCallback(audioDeviceCallback) }
            runCatching { context.unregisterReceiver(noisyReceiver) }
        }
    }
}
