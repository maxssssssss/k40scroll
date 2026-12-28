package com.example.k40autoscroll

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
        }
        fun addText(s: String) { layout.addView(TextView(this).apply { text = s; textSize = 16f; setPadding(0, 12, 0, 12) }) }
        fun addButton(s: String, action: () -> Unit) { layout.addView(Button(this).apply { text = s; setOnClickListener { action() } }) }
        addText("K40 自动滑动（非 Root）\n此工具只能保持屏幕点亮并覆盖黑色画面，不能让屏幕真正断电。")
        addButton("① 打开无障碍设置") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        addButton("② 开启黑屏覆盖权限") {
            if (!Settings.canDrawOverlays(this)) startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        addButton("③ 开始黑屏自动滑动") {
            getSharedPreferences("cfg", MODE_PRIVATE).edit().putBoolean("running", true).apply()
            startActivity(Intent(this, BlackOverlayActivity::class.java))
        }
        addButton("停止") {
            getSharedPreferences("cfg", MODE_PRIVATE).edit().putBoolean("running", false).apply()
            sendBroadcast(Intent(ScrollAccessibilityService.ACTION_STOP).setPackage(packageName))
        }
        addText("使用：先开启本应用的无障碍服务，再开启覆盖权限。打开要滚动的 App，回到本应用点开始。\n注意：不同 MIUI 版本可能限制无障碍服务；首次请在非重要页面测试。")
        setContentView(layout)
    }
}
