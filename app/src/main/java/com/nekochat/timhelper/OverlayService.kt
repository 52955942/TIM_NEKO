package com.nekochat.timhelper

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * 悬浮窗服务：常驻一个可拖动的小猫球，点一下展开猫娘聊天面板。
 * 面板可以和 TIM 同时显示，不用来回切 App。
 */
class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var bubbleView: View? = null
    private var panelView: FrameLayout? = null
    private var webView: WebView? = null
    private lateinit var bubbleParams: WindowManager.LayoutParams
    private lateinit var panelParams: WindowManager.LayoutParams
    private var panelVisible = false

    private val prefs by lazy { getSharedPreferences("neko_overlay", MODE_PRIVATE) }

    private val screenWidth: Int
        get() = resources.displayMetrics.widthPixels
    private val screenHeight: Int
        get() = resources.displayMetrics.heightPixels

    private val overlayType: Int
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createNotificationChannel()

        // 必须先 startForeground，再判断权限，否则 startForegroundService 会抛 ANR
        if (!startAsForeground()) {
            stopSelf()
            return
        }
        if (!hasPermission(this)) {
            stopSelf()
            return
        }
        running = true
        if (!addBubble()) {
            running = false
            stopSelf()
            return
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> {
                if (panelVisible) hidePanel() else showPanel()
            }
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        removeViews()
        webView?.destroy()
        webView = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // ---------------------------------------------------------------- foreground

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "猫娘悬浮窗",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "保持猫娘助手悬浮在屏幕上"
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun startAsForeground(): Boolean {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        return try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), type)
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun buildNotification(): android.app.Notification {
        val openIntent = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val toggleIntent = PendingIntent.getService(
            this, 2,
            Intent(this, OverlayService::class.java).setAction(ACTION_TOGGLE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this, 3,
            Intent(this, OverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("猫娘助手悬浮窗运行中")
            .setContentText("点小猫球展开面板，可一直浮在 TIM 上面")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openIntent)
            .addAction(0, "展开/收起", toggleIntent)
            .addAction(0, "关闭", stopIntent)
            .build()
    }

    // ---------------------------------------------------------------- views

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics
    ).toInt()

    private fun addBubble(): Boolean {
        val size = dp(56)
        val tv = TextView(this).apply {
            text = "🐱"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#0099FF"))
            }
            elevation = dp(8).toFloat()
            contentDescription = "猫娘助手"
            alpha = 0.96f
        }

        val defaultX = max(dp(8), screenWidth - size - dp(10))
        bubbleParams = WindowManager.LayoutParams(
            size,
            size,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.getInt(KEY_BUBBLE_X, defaultX).coerceIn(0, max(0, screenWidth - size))
            y = prefs.getInt(KEY_BUBBLE_Y, screenHeight / 3)
                .coerceIn(0, max(0, screenHeight - size))
        }

        tv.setOnTouchListener(DragTapListener(tv, bubbleParams) {
            if (panelVisible) hidePanel() else showPanel()
        })
        return try {
            windowManager.addView(tv, bubbleParams)
            bubbleView = tv
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun showPanel() {
        if (panelVisible) return
        if (panelView == null) {
            val created = buildPanel()
            try {
                windowManager.addView(created, panelParams)
                panelView = created
            } catch (e: Exception) {
                webView?.destroy()
                webView = null
                return
            }
        } else {
            panelView?.visibility = View.VISIBLE
        }
        panelVisible = true
        bubbleView?.visibility = View.GONE
        webView?.requestFocus()
    }

    private fun hidePanel() {
        panelView?.visibility = View.GONE
        panelVisible = false
        bubbleView?.visibility = View.VISIBLE
    }

    private fun removeViews() {
        bubbleView?.let { runCatching { windowManager.removeView(it) } }
        bubbleView = null
        panelView?.let { runCatching { windowManager.removeView(it) } }
        panelView = null
        panelVisible = false
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun buildPanel(): FrameLayout {
        val width = min(screenWidth - dp(12), dp(420))
        val height = min((screenHeight * 0.66f).toInt(), dp(680))

        // 面板窗口参数要先建好，拖动监听会直接改它
        panelParams = WindowManager.LayoutParams(
            width,
            height,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = max(0, (screenWidth - width) / 2)
            y = max(dp(24), (screenHeight - height) / 4)
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_UNSPECIFIED
        }

        val container = object : FrameLayout(this) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK &&
                    event.action == KeyEvent.ACTION_UP &&
                    panelVisible
                ) {
                    hidePanel()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }
        container.background = GradientDrawable().apply {
            cornerRadius = dp(18).toFloat()
            setColor(Color.WHITE)
        }
        container.clipToOutline = true
        container.outlineProvider = ViewOutlineProvider.BACKGROUND
        container.elevation = dp(12).toFloat()

        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        container.addView(
            column,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        // 顶部：标题 + 拖动条 + 关闭
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), 0, dp(6), 0)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#0099FF"), Color.parseColor("#12B7F5"))
            )
        }
        val title = TextView(this).apply {
            text = "🐱 猫娘助手"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER_VERTICAL
        }
        val hint = TextView(this).apply {
            text = "拖动此处移动"
            setTextColor(Color.parseColor("#D9EEFF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            gravity = Gravity.CENTER_VERTICAL or Gravity.END
        }
        val close = TextView(this).apply {
            text = "✕"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(6), dp(10), dp(6))
            isClickable = true
            setOnClickListener { hidePanel() }
        }
        header.addView(title, LinearLayout.LayoutParams(dp(80), dp(36)))
        header.addView(hint, LinearLayout.LayoutParams(0, dp(36), 1f))
        header.addView(close, LinearLayout.LayoutParams(dp(40), dp(36)))
        column.addView(
            header,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(36))
        )

        val web = WebView(this).apply {
            setBackgroundColor(Color.WHITE)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = true
            settings.textZoom = 100
            webViewClient = WebViewClient()
            loadUrl("file:///android_asset/index.html?overlay=1")
        }
        column.addView(web, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        webView = web

        header.setOnTouchListener(DragTapListener(container, panelParams) { })
        return container
    }

    /** 拖动 + 轻触识别；拖动结束后记住小猫球位置。 */
    private inner class DragTapListener(
        private val view: View,
        private val params: WindowManager.LayoutParams,
        private val onTap: () -> Unit
    ) : View.OnTouchListener {
        private var downRawX = 0f
        private var downRawY = 0f
        private var startX = 0
        private var startY = 0
        private var dragged = false

        override fun onTouch(v: View, event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    dragged = false
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).toInt()
                    val dy = (event.rawY - downRawY).toInt()
                    if (!dragged && (abs(dx) > dp(6) || abs(dy) > dp(6))) dragged = true
                    if (dragged) {
                        params.x = startX + dx
                        params.y = max(0, startY + dy)
                        runCatching { windowManager.updateViewLayout(view, params) }
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (!dragged) {
                        onTap()
                    } else if (params === bubbleParams) {
                        prefs.edit()
                            .putInt(KEY_BUBBLE_X, params.x)
                            .putInt(KEY_BUBBLE_Y, params.y)
                            .apply()
                    }
                    return true
                }
            }
            return false
        }
    }

    companion object {
        const val CHANNEL_ID = "neko_overlay_channel"
        const val NOTIFICATION_ID = 101
        const val ACTION_STOP = "com.nekochat.timhelper.action.STOP_OVERLAY"
        const val ACTION_TOGGLE = "com.nekochat.timhelper.action.TOGGLE_OVERLAY"
        private const val KEY_BUBBLE_X = "bubble_x"
        private const val KEY_BUBBLE_Y = "bubble_y"

        @Volatile
        var running: Boolean = false

        fun hasPermission(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)

        fun requestPermission(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + context.packageName)
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
        }

        fun start(context: Context) {
            val intent = Intent(context, OverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, OverlayService::class.java)) }
        }
    }
}
