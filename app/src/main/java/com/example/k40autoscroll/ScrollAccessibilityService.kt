package com.example.k40autoscroll

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import kotlin.random.Random

class ScrollAccessibilityService : AccessibilityService() {

    companion object {
        const val ACTION_STOP =
            "com.example.k40autoscroll.STOP"
    }

    private val handler = Handler(Looper.getMainLooper())

    private var upCount = 0
    private var isRegistered = false

    private val stopReceiver = object : BroadcastReceiver() {
        override fun onReceive(
            context: Context?,
            intent: Intent?
        ) {
            stopAutomation()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()

        val filter = IntentFilter(ACTION_STOP)

        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(
                stopReceiver,
                filter,
                Context.RECEIVER_NOT_EXPORTED
            )
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(stopReceiver, filter)
        }

        isRegistered = true

        if (isRunning()) {
            startAutomation()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (isRunning()) {
            startAutomation()
        }
    }

    override fun onInterrupt() {
        stopAutomation()
    }

    private fun isRunning(): Boolean {
        return getSharedPreferences("cfg", MODE_PRIVATE)
            .getBoolean("running", false)
    }

    private fun randomDelay(): Long {
        return Random.nextLong(15_000, 60_001)
    }

    private val task = object : Runnable {

        override fun run() {

            if (!isRunning()) {
                stopAutomation()
                return
            }

            val metrics = resources.displayMetrics

            val width = metrics.widthPixels.toFloat()
            val height = metrics.heightPixels.toFloat()

            // 10 upward gestures, then 1 downward gesture
            val isDown = (++upCount % 11 == 0)

            val x = width *
                Random.nextDouble(0.35, 0.65).toFloat()

            val distance = height *
                Random.nextDouble(0.40, 0.68).toFloat()

            val center = height *
                Random.nextDouble(0.48, 0.60).toFloat()

            val startY = if (isDown) {
                center - distance / 2
            } else {
                center + distance / 2
            }

            val endY = if (isDown) {
                center + distance / 2
            } else {
                center - distance / 2
            }

            val path = Path().apply {
                moveTo(
                    x,
                    startY.coerceIn(80f, height - 80f)
                )

                lineTo(
                    x,
                    endY.coerceIn(80f, height - 80f)
                )
            }

            val duration = Random.nextLong(300, 801)

            val gesture = GestureDescription.Builder()
                .addStroke(
                    GestureDescription.StrokeDescription(
                        path,
                        0,
                        duration
                    )
                )
                .build()

            dispatchGesture(gesture, null, null)

            handler.postDelayed(this, randomDelay())
        }
    }

    private fun startAutomation() {

        handler.removeCallbacks(task)

        handler.postDelayed(task, randomDelay())
    }

    private fun stopAutomation() {

        handler.removeCallbacks(task)

        getSharedPreferences("cfg", MODE_PRIVATE)
            .edit()
            .putBoolean("running", false)
            .apply()
    }

    override fun onDestroy() {

        stopAutomation()

        if (isRegistered) {
            try {
                unregisterReceiver(stopReceiver)
            } catch (_: Exception) {
            }

            isRegistered = false
        }

        super.onDestroy()
    }
}
