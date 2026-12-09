package com.nekochat.timhelper

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/**
 * 启动页 / 设置页：申请悬浮窗权限、开关悬浮窗、进入全屏模式。
 */
class MainActivity : AppCompatActivity() {

    private lateinit var statusView: TextView
    private lateinit var startButton: Button
    private lateinit var stopButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildUi())
        requestNotificationPermissionIfNeeded()
    }

    override fun onResume() {
        super.onResume()
        refreshState()
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics
    ).toInt()

    private fun buildUi(): ScrollView {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(40), dp(24), dp(32))
            setBackgroundColor(Color.parseColor("#F3F6FA"))
        }

        root.addView(TextView(this).apply {
            text = "🐱 猫娘聊天助手"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            setTextColor(Color.parseColor("#0F172A"))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })

        root.addView(TextView(this).apply {
            text = "悬浮窗模式：小龙猫球一直浮在屏幕上，点开就能生成猫娘回复，\n不用在 TIM 和本 App 之间来回切换。"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(Color.parseColor("#475569"))
            setLineSpacing(dp(4).toFloat(), 1f)
            setPadding(0, dp(10), 0, dp(22))
        })

        statusView = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(Color.parseColor("#0F172A"))
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.WHITE)
                setStroke(dp(1), Color.parseColor("#E2E8F0"))
            }
        }
        root.addView(statusView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(18) })

        startButton = Button(this).apply {
            text = "开启悬浮窗"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#0099FF"))
            }
            setOnClickListener { toggleOverlay() }
        }
        root.addView(startButton, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(52)
        ).apply { bottomMargin = dp(10) })

        stopButton = Button(this).apply {
            text = "停止悬浮窗"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(Color.parseColor("#DC2626"))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.WHITE)
                setStroke(dp(1), Color.parseColor("#FECACA"))
            }
            setOnClickListener {
                OverlayService.stop(this@MainActivity)
                Toast.makeText(this@MainActivity, "已停止悬浮窗", Toast.LENGTH_SHORT).show()
                refreshState()
            }
        }
        root.addView(stopButton, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(48)
        ).apply { bottomMargin = dp(18) })

        val fullScreen = Button(this).apply {
            text = "全屏模式（原界面）"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(Color.parseColor("#0284C7"))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#E0F2FE"))
            }
            setOnClickListener {
                startActivity(Intent(this@MainActivity, FullScreenActivity::class.java))
            }
        }
        root.addView(fullScreen, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(44)
        ))

        root.addView(TextView(this).apply {
            text = "使用提示\n" +
                "1. 点「开启悬浮窗」，按系统提示允许「显示在其他应用上层」\n" +
                "2. 返回桌面或打开 TIM，屏幕边上会一直挂着蓝色小猫球\n" +
                "3. 点小猫球展开面板，点 ✕ 收起；面板顶部可以拖动\n" +
                "4. 通知栏里也能展开/收起或关闭悬浮窗"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(Color.parseColor("#64748B"))
            setLineSpacing(dp(5).toFloat(), 1f)
            setPadding(0, dp(26), 0, 0)
            gravity = Gravity.START
        })

        return ScrollView(this).apply { addView(root) }
    }

    private fun refreshState() {
        val hasOverlay = OverlayService.hasPermission(this)
        val running = OverlayService.running
        statusView.text = buildString {
            append("悬浮窗权限：")
            append(if (hasOverlay) "已开启 ✅" else "未开启 ❌")
            append("\n悬浮窗状态：")
            append(if (running) "运行中 🐾" else "未运行")
        }
        startButton.text = if (running) "悬浮窗已在运行" else "开启悬浮窗"
        startButton.isEnabled = !running
        stopButton.isEnabled = running
    }

    private fun toggleOverlay() {
        if (!OverlayService.hasPermission(this)) {
            Toast.makeText(this, "请先允许「显示在其他应用上层」", Toast.LENGTH_LONG).show()
            OverlayService.requestPermission(this)
            return
        }
        OverlayService.start(this)
        Toast.makeText(this, "已开启，回到桌面就能看到小猫球啦", Toast.LENGTH_SHORT).show()
        moveTaskToBack(true)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            runCatching {
                ActivityCompat.requestPermissions(
                    this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIFICATION
                )
            }
        }
    }

    companion object {
        private const val REQ_NOTIFICATION = 1001
    }
}
