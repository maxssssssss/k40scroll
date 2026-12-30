package com.example.k40autoscroll

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.TextView
import kotlin.random.Random

class ScrollAccessibilityService : AccessibilityService() {

    companion object {
        const val ACTION_STOP = "com.example.k40autoscroll.STOP"
        private const val MIN_DELAY_MS = 3_000L
        private const val MAX_DELAY_MS = 10_000L
    }

    private val handler = Handler(Looper.getMainLooper())
    private var upCount = 0
    private var scheduled = false
    private var nextRunAt = 0L
    private var isRegistered = false
    private var lastStatus = "等待启动"

    private var windowManager: WindowManager? = null
    private var statusView: TextView? = null

    private val stopReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            stopAutomation()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val filter = IntentFilter(ACTION_STOP)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(stopReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(stopReceiver, filter)
        }
        isRegistered = true

        if (isRunning()) startAutomation()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Accessibility events may arrive repeatedly. Never reset an active countdown.
        if (isRunning() && !scheduled) startAutomation()
    }

    override fun onInterrupt() {
        stopAutomation()
    }

    private fun isRunning(): Boolean =
        getSharedPreferences("cfg", MODE_PRIVATE).getBoolean("running", false)

    private fun createStatusOverlay() {
        if (statusView != null) return

        val density = resources.displayMetrics.density
        val background = GradientDrawable().apply {
            setColor(0xE6202020.toInt())
            cornerRadius = 12f * density
            setStroke((1f * density).toInt().coerceAtLeast(1), 0xFF777777.toInt())
        }

        val view = TextView(this).apply {
            textSize = 13f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(
                (12 * density).toInt(),
                (9 * density).toInt(),
                (12 * density).toInt(),
                (9 * density).toInt()
            )
            this.background = background
            text = "自动滑动：正在初始化"
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (12 * density).toInt()
            y = (48 * density).toInt()
        }

        try {
            windowManager?.addView(view, params)
            statusView = view
        } catch (_: Exception) {
            lastStatus = "状态窗口创建失败"
        }
    }

    private fun updateStatus() {
        val secondsLeft = if (scheduled) {
            ((nextRunAt - SystemClock.elapsedRealtime() + 999) / 1000).coerceAtLeast(0)
        } else {
            0L
        }

        val nextDirection = if ((upCount + 1) % 11 == 0) "向下" else "向上"
        val message = if (isRunning()) {
            "自动滑动：运行中\n" +
                "状态：$lastStatus\n" +
                "已发送手势：$upCount 次\n" +
                "下次方向：$nextDirection\n" +
                "下次滑动：$secondsLeft 秒后"
        } else {
            "自动滑动：已停止\n状态：$lastStatus"
        }

        statusView?.text = message
    }

    private val ticker = object : Runnable {
        override fun run() {
            if (!isRunning() || !scheduled) return
            updateStatus()
            handler.postDelayed(this, 1_000L)
        }
    }

    private fun scheduleNext() {
        if (!isRunning()) return

        handler.removeCallbacks(task)
        handler.removeCallbacks(ticker)

        val delay = Random.nextLong(MIN_DELAY_MS, MAX_DELAY_MS + 1)
        nextRunAt = SystemClock.elapsedRealtime() + delay
        scheduled = true

        updateStatus()
        handler.postDelayed(task, delay)
        handler.postDelayed(ticker, 1_000L)
    }

    private val task = object : Runnable {
        override fun run() {
            if (!isRunning()) {
                stopAutomation()
                return
            }

            scheduled = false
            handler.removeCallbacks(ticker)

            val metrics = resources.displayMetrics
            val width = metrics.widthPixels.toFloat()
            val height = metrics.heightPixels.toFloat()

            if (width <= 0f || height <= 160f) {
                lastStatus = "屏幕尺寸无效，稍后重试"
                updateStatus()
                scheduleNext()
                return
            }

            // Ten upward swipes, then one downward swipe.
            val isDown = (++upCount % 11 == 0)
            val x = width * Random.nextDouble(0.35, 0.65).toFloat()
            val distance = height * Random.nextDouble(0.40, 0.68).toFloat()
            val center = height * Random.nextDouble(0.48, 0.60).toFloat()

            val startY = if (isDown) center - distance / 2 else center + distance / 2
            val endY = if (isDown) center + distance / 2 else center - distance / 2

            val path = Path().apply {
                moveTo(x, startY.coerceIn(80f, height - 80f))
                lineTo(x, endY.coerceIn(80f, height - 80f))
            }

            val gesture = GestureDescription.Builder()
                .addStroke(
                    GestureDescription.StrokeDescription(
                        path,
                        0,
                        Random.nextLong(300L, 801L)
                    )
                )
                .build()

            lastStatus = if (isDown) "正在发送向下滑动" else "正在发送向上滑动"

            val accepted = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        lastStatus = "手势执行完成"
                        updateStatus()
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        lastStatus = "手势被系统取消"
                        updateStatus()
                    }
                },
                null
            )

            if (!accepted) lastStatus = "系统未接受手势请求"

            updateStatus()
            scheduleNext()
        }
    }

    private fun startAutomation() {
        if (!isRunning()) return
        createStatusOverlay()
        if (scheduled) {
            updateStatus()
            return
        }

        lastStatus = "任务已启动，等待首次滑动"
        scheduleNext()
    }

    private fun stopAutomation() {
        handler.removeCallbacks(task)
        handler.removeCallbacks(ticker)
        scheduled = false
        lastStatus = "用户已停止"

        getSharedPreferences("cfg", MODE_PRIVATE)
            .edit()
            .putBoolean("running", false)
            .apply()

        statusView?.let {
            try {
                windowManager?.removeView(it)
            } catch (_: Exception) {
            }
        }
        statusView = null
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
