package com.alpesh.allrounderai

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast

object FloatingOverlayHelper {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var stopView: View? = null
    private var stopWm: WindowManager? = null
    private var circleView: View? = null
    private var circleWm: WindowManager? = null

    fun hasPermission(context: Context): Boolean {
        if (AuraAccessibilityService.instance != null) return true
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
    }

    fun requestPermission(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val i = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(i)
        }
    }

    private fun getCtxAndType(context: Context): Pair<Context, Int> {
        val svc = AuraAccessibilityService.instance
        if (svc != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            return Pair(svc, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)
        }
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        return Pair(context.applicationContext, type)
    }

    fun showStopButton(context: Context, onStop: () -> Unit) {
        mainHandler.post {
            hideStopButton(context)
            try {
                val (ctx, type) = getCtxAndType(context)
                val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                val tv = TextView(ctx).apply {
                    text = "🛑 STOP"
                    setTextColor(Color.WHITE)
                    textSize = 15f
                    setTypeface(null, Typeface.BOLD)
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#E53935"))
                        cornerRadius = 60f
                        setStroke(4, Color.WHITE)
                    }
                    setPadding(36, 18, 36, 18)
                    setOnClickListener {
                        onStop()
                        hideAll(context)
                        Toast.makeText(context.applicationContext, "🛑 Skydive અટકાવ્યું!", Toast.LENGTH_SHORT).show()
                    }
                }
                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.END
                    x = 24
                    y = 200
                }
                wm.addView(tv, params)
                stopView = tv
                stopWm = wm
            } catch (e: Exception) {
                Toast.makeText(context.applicationContext, "⚠️ STOP એરર: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun showTeacherCircle(context: Context, xPos: Int, yPos: Int) {
        if (xPos <= 0 && yPos <= 0) return
        mainHandler.post {
            hideTeacherCircle(context)
            try {
                val (ctx, type) = getCtxAndType(context)
                val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                val size = 110
                val circle = View(ctx).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.TRANSPARENT)
                        setStroke(10, Color.parseColor("#FF1744"))
                    }
                }
                val params = WindowManager.LayoutParams(
                    size, size, type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = (xPos - size / 2).coerceAtLeast(0)
                    y = (yPos - size / 2).coerceAtLeast(0)
                }
                wm.addView(circle, params)
                circleView = circle
                circleWm = wm
                mainHandler.postDelayed({ hideTeacherCircle(context) }, 4000)
            } catch (_: Exception) {}
        }
    }

    fun hideStopButton(context: Context) {
        mainHandler.post {
            try { stopView?.let { stopWm?.removeView(it) } } catch (_: Exception) {}
            stopView = null; stopWm = null
        }
    }

    fun hideTeacherCircle(context: Context) {
        mainHandler.post {
            try { circleView?.let { circleWm?.removeView(it) } } catch (_: Exception) {}
            circleView = null; circleWm = null
        }
    }

    fun hideAll(context: Context) {
        hideStopButton(context)
        hideTeacherCircle(context)
    }
}