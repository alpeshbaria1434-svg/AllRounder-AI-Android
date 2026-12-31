package com.alpesh.allrounderai

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.Toast

object FloatingOverlayHelper {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var stopView: View? = null
    private var circleView: View? = null

    fun hasPermission(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
    }

    fun requestPermission(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(intent)
        }
    }

    private fun overlayType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    fun showStopButton(context: Context, onStop: () -> Unit) {
        if (!hasPermission(context)) return
        mainHandler.post {
            hideStopButton(context)
            try {
                val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                val btn = Button(context).apply {
                    text = "🛑 STOP"
                    setTextColor(Color.WHITE)
                    textSize = 13f
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#D32F2F"))
                        cornerRadius = 50f
                    }
                    setPadding(28, 12, 28, 12)
                    setOnClickListener {
                        onStop()
                        hideAll(context)
                        Toast.makeText(context, "🛑 Skydive અટકાવ્યું!", Toast.LENGTH_SHORT).show()
                    }
                }
                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    overlayType(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.END
                    x = 24
                    y = 140
                }
                wm.addView(btn, params)
                stopView = btn
            } catch (_: Exception) {}
        }
    }

    fun showTeacherCircle(context: Context, xPos: Int, yPos: Int) {
        if (!hasPermission(context) || (xPos <= 0 && yPos <= 0)) return
        mainHandler.post {
            hideTeacherCircle(context)
            try {
                val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                val size = 110
                val circle = View(context).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.TRANSPARENT)
                        setStroke(10, Color.parseColor("#FF1744"))
                    }
                }
                val params = WindowManager.LayoutParams(
                    size, size,
                    overlayType(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = (xPos - size / 2).coerceAtLeast(0)
                    y = (yPos - size / 2).coerceAtLeast(0)
                }
                wm.addView(circle, params)
                circleView = circle
                mainHandler.postDelayed({ hideTeacherCircle(context) }, 4500)
            } catch (_: Exception) {}
        }
    }

    fun hideStopButton(context: Context) {
        mainHandler.post {
            try {
                stopView?.let {
                    (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(it)
                }
            } catch (_: Exception) {}
            stopView = null
        }
    }

    fun hideTeacherCircle(context: Context) {
        mainHandler.post {
            try {
                circleView?.let {
                    (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(it)
                }
            } catch (_: Exception) {}
            circleView = null
        }
    }

    fun hideAll(context: Context) {
        hideStopButton(context)
        hideTeacherCircle(context)
    }
}