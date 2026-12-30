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

        fun addText(message: String) {
            layout.addView(TextView(this).apply {
                text = message
                textSize = 16f
                setPadding(0, 12, 0, 12)
            })
        }

        fun addButton(label: String, action: () -> Unit) {
            layout.addView(Button(this).apply {
                text = label
                setOnClickListener { action() }
            })
        }

        addText(
            "K40 自动滑动（非 Root）\n" +
                "随机间隔：3–10 秒；每 10 次向上滑动后向下滑动 1 次。\n" +
                "运行时会显示状态悬浮文字和下一次滑动倒计时。\n\n" +
                "注意：黑色遮罩并不是真正关闭屏幕，显示屏仍保持点亮。"
        )

        addButton("① 打开无障碍设置") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        addButton("② 检查黑屏覆盖权限") {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        }

        addButton("③ 开始黑屏自动滑动") {
            getSharedPreferences("cfg", MODE_PRIVATE)
                .edit()
                .putBoolean("running", true)
                .apply()

            startActivity(Intent(this, BlackOverlayActivity::class.java))
        }

        addButton("停止自动滑动") {
            getSharedPreferences("cfg", MODE_PRIVATE)
                .edit()
                .putBoolean("running", false)
                .apply()

            sendBroadcast(
                Intent(ScrollAccessibilityService.ACTION_STOP)
                    .setPackage(packageName)
            )
        }

        addText(
            "使用方法：先启用本应用的无障碍服务，再打开目标 App，" +
                "回到本应用点击开始。停止时按返回键退出黑屏页面，再点击停止。\n\n" +
                "首次测试请在非重要页面进行。MIUI 可能限制后台运行，" +
                "建议将电池使用设置为不限制。"
        )

        setContentView(layout)
    }
}
