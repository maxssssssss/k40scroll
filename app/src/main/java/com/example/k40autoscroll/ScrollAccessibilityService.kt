package com.example.k40autoscroll

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import kotlin.random.Random

class ScrollAccessibilityService : AccessibilityService() {
    companion object { const val ACTION_STOP = "com.example.k40autoscroll.STOP" }
    private val handler = Handler(Looper.getMainLooper())
    private var upCount = 0
    private var overlay: FrameLayout? = null
    private var wm: WindowManager? = null
    private val stopReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) { stopAutomation() }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        registerReceiver(stopReceiver, IntentFilter(ACTION_STOP))
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        if (getSharedPreferences("cfg", MODE_PRIVATE).getBoolean("running", false)) startAutomation()
    }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (getSharedPreferences("cfg", MODE_PRIVATE).getBoolean("running", false) && overlay == null) startAutomation()
    }
    override fun onInterrupt() { stopAutomation() }

    private val task = object : Runnable {
        override fun run() {
            if (!getSharedPreferences("cfg", MODE_PRIVATE).getBoolean("running", false)) { stopAutomation(); return }
            val metrics = resources.displayMetrics
            val w = metrics.widthPixels.toFloat(); val h = metrics.heightPixels.toFloat()
            val isDown = (++upCount % 11 == 0) // 10 upward gestures, then 1 downward
            val x = w * Random.nextDouble(0.35, 0.65).toFloat()
            val distance = h * Random.nextDouble(0.40, 0.68).toFloat()
            val center = h * Random.nextDouble(0.48, 0.60).toFloat()
            val startY = if (isDown) center - distance / 2 else center + distance / 2
            val endY = if (isDown) center + distance / 2 else center - distance / 2
            val path = Path().apply { moveTo(x, startY.coerceIn(80f, h - 80f)); lineTo(x, endY.coerceIn(80f, h - 80f)) }
            val gesture = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, Random.nextLong(300, 801))).build()
            dispatchGesture(gesture, null, null)
            handler.postDelayed(this, Random.nextLong(15_000, 60_001))
        }
    }

    private fun startAutomation() {
        if (overlay == null) {
            val view = FrameLayout(this).apply { setBackgroundColor(android.graphics.Color.BLACK) }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.TRANSLUCENT
            ).apply { gravity = Gravity.TOP or Gravity.START }
            try { wm?.addView(view, params); overlay = view } catch (_: Exception) { }
        }
        handler.removeCallbacks(task)
        handler.postDelayed(task, Random.nextLong(15_000, 60_001))
    }

    private fun stopAutomation() {
        handler.removeCallbacks(task)
        overlay?.let { try { wm?.removeView(it) } catch (_: Exception) { } }
        overlay = null
        getSharedPreferences("cfg", MODE_PRIVATE).edit().putBoolean("running", false).apply()
        if (!isFinishing) { /* leave user in control; black activity can be closed with Back */ }
    }
    override fun onDestroy() {
        stopAutomation()
        try { unregisterReceiver(stopReceiver) } catch (_: Exception) { }
        super.onDestroy()
    }
}
