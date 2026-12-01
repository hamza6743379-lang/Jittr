package com.hamza.macrohub

import android.app.ActivityManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.util.DisplayMetrics
import android.view.*
import android.widget.*
import kotlin.math.roundToInt

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var floatingBubble: TextView
    private lateinit var targetCircle: TextView
    private lateinit var gamePanel: LinearLayout

    private var isMacroRunning = false
    private var macroDelayMs = 35L
    private val handler = Handler(Looper.getMainLooper())

    private var frameCount = 0
    private var lastFpsTime = System.nanoTime()
    private var currentFps = 120
    private lateinit var statsTextView: TextView

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        setupTargetCircle()
        setupGamePanel()
        setupFloatingBubble()
        startFpsCounter()
    }

    private fun setupTargetCircle() {
        targetCircle = TextView(this).apply {
            text = "1"
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            textSize = 14f
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#80E53935"))
                setStroke(4, Color.parseColor("#FF1744"))
            }
        }

        val params = createOverlayParams(110, 110, 500, 400)
        makeDraggable(targetCircle, params)
        windowManager.addView(targetCircle, params)
    }

    private fun setupGamePanel() {
        gamePanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F2121212"))
            setPadding(32, 32, 32, 32)
            visibility = View.GONE
        }

        statsTextView = TextView(this).apply {
            text = "120 FPS  •  36°C  •  RAM %45"
            setTextColor(Color.parseColor("#FF5252"))
            textSize = 14f
            setPadding(0, 0, 0, 24)
        }
        gamePanel.addView(statsTextView)

        val toggleMacroBtn = Button(this).apply {
            text = "MAKRO: KAPALI"
            setBackgroundColor(Color.parseColor("#D50000"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                isMacroRunning = !isMacroRunning
                text = if (isMacroRunning) "MAKRO: AKTİF (${macroDelayMs}ms)" else "MAKRO: KAPALI"
                if (isMacroRunning) startMacroLoop()
            }
        }
        gamePanel.addView(toggleMacroBtn)

        val msLabel = TextView(this).apply {
            text = "Tıklama Hızı (MS): $macroDelayMs ms"
            setTextColor(Color.WHITE)
            setPadding(0, 24, 0, 8)
        }
        gamePanel.addView(msLabel)

        val msSeekBar = SeekBar(this).apply {
            max = 200
            progress = macroDelayMs.toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    macroDelayMs = (if (progress < 10) 10 else progress).toLong()
                    msLabel.text = "Tıklama Hızı (MS): $macroDelayMs ms"
                    if (isMacroRunning) toggleMacroBtn.text = "MAKRO: AKTİF (${macroDelayMs}ms)"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        gamePanel.addView(msSeekBar)

        val deviceInfoTitle = TextView(this).apply {
            text = "\nCİHAZ ÖZELLİKLERİ"
            setTextColor(Color.parseColor("#FF1744"))
            textSize = 13f
        }
        gamePanel.addView(deviceInfoTitle)

        val deviceDetails = TextView(this).apply {
            text = getDeviceSpecs()
            setTextColor(Color.LTGRAY)
            textSize = 12f
            setPadding(0, 8, 0, 24)
        }
        gamePanel.addView(deviceDetails)

        val closePanelBtn = Button(this).apply {
            text = "PANELİ GİZLE"
            setBackgroundColor(Color.DKGRAY)
            setTextColor(Color.WHITE)
            setOnClickListener { gamePanel.visibility = View.GONE }
        }
        gamePanel.addView(closePanelBtn)

        val panelParams = createOverlayParams(750, WindowManager.LayoutParams.WRAP_CONTENT, 50, 50)
        windowManager.addView(gamePanel, panelParams)
    }

    private fun setupFloatingBubble() {
        floatingBubble = TextView(this).apply {
            text = "⚡"
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            textSize = 18f
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#D50000"))
                setStroke(3, Color.WHITE)
            }
            setOnClickListener {
                gamePanel.visibility = if (gamePanel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            }
        }

        val bubbleParams = createOverlayParams(120, 120, 20, 200)
        makeDraggable(floatingBubble, bubbleParams)
        windowManager.addView(floatingBubble, bubbleParams)
    }

    private fun startMacroLoop() {
        handler.post(object : Runnable {
            override fun run() {
                if (!isMacroRunning) return
                val loc = IntArray(2)
                targetCircle.getLocationOnScreen(loc)
                val centerX = loc[0] + (targetCircle.width / 2f)
                val centerY = loc[1] + (targetCircle.height / 2f)

                MacroAccessibilityService.instance?.clickAt(centerX, centerY, 5L)
                handler.postDelayed(this, macroDelayMs)
            }
        })
    }

    private fun startFpsCounter() {
        Choreographer.getInstance().postFrameCallback(object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                frameCount++
                val elapsed = frameTimeNanos - lastFpsTime
                if (elapsed >= 1_000_000_000L) {
                    currentFps = ((frameCount * 1_000_000_000L) / elapsed).toInt()
                    frameCount = 0
                    lastFpsTime = frameTimeNanos
                    updateStatsUI()
                }
                Choreographer.getInstance().postFrameCallback(this)
            }
        })
    }

    private fun updateStatsUI() {
        val batteryIntent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val temp = (batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 350) ?: 350) / 10f

        val actManager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        actManager.getMemoryInfo(memInfo)
        val usedRamPercent = (((memInfo.totalMem - memInfo.availMem).toDouble() / memInfo.totalMem) * 100).roundToInt()

        statsTextView.text = "$currentFps FPS  •  ${temp}°C  •  RAM %$usedRamPercent"
    }

    private fun getDeviceSpecs(): String {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getRealMetrics(metrics)
        @Suppress("DEPRECATION")
        val refreshRate = windowManager.defaultDisplay.refreshRate.roundToInt()

        val actManager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        actManager.getMemoryInfo(memInfo)
        val totalRamGb = (memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)).roundToInt()

        return """
            • Model: ${Build.MANUFACTURER.uppercase()} ${Build.MODEL}
            • Çözünürlük: ${metrics.widthPixels} x ${metrics.heightPixels} (${refreshRate}Hz)
            • İşlemci: ${Build.HARDWARE} (${Build.SUPPORTED_ABIS[0]})
            • Toplam RAM: ${totalRamGb} GB | Android ${Build.VERSION.RELEASE}
        """.trimIndent()
    }

    private fun createOverlayParams(w: Int, h: Int, x: Int, y: Int): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            w, h,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x
            this.y = y
        }
    }

    private fun makeDraggable(view: View, params: WindowManager.LayoutParams) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        view.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - initialTouchX).toInt()
                    params.y = initialY + (event.rawY - initialTouchY).toInt()
                    windowManager.updateViewLayout(view, params)
                    true
                }
                else -> false
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        isMacroRunning = false
        windowManager.removeView(floatingBubble)
        windowManager.removeView(targetCircle)
        windowManager.removeView(gamePanel)
    }
}
