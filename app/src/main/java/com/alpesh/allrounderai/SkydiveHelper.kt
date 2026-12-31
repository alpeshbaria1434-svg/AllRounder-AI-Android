package com.alpesh.allrounderai

import android.content.Context
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object SkydiveHelper {
    private const val SKYDIVE_URL = "https://allrounder-core-v2.onrender.com/skydive/step"
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile var isRunning: Boolean = false

    fun stop() { isRunning = false }

    private fun showToast(context: Context, msg: String) {
        mainHandler.post { Toast.makeText(context.applicationContext, msg, Toast.LENGTH_LONG).show() }
    }

    private fun getUiTreeWithCoords(svc: AuraAccessibilityService): String {
        val root = svc.rootInActiveWindow ?: return svc.getScreenText().take(3000)
        val sb = StringBuilder()
        fun walk(node: AccessibilityNodeInfo?) {
            if (node == null || sb.length > 2800) return
            val label = (node.text ?: node.contentDescription)?.toString()?.trim()
            if (!label.isNullOrEmpty()) {
                val r = Rect()
                node.getBoundsInScreen(r)
                val cx = (r.left + r.right) / 2
                val cy = (r.top + r.bottom) / 2
                sb.append("$label [x=$cx,y=$cy]\n")
            }
            for (i in 0 until node.childCount) walk(node.getChild(i))
        }
        walk(root)
        return if (sb.isNotEmpty()) sb.toString() else svc.getScreenText().take(3000)
    }

    fun startAsync(context: Context, goal: String, mode: String = "act", maxSteps: Int = 5): String {
        if (AuraAccessibilityService.instance == null) {
            PhoneControlHelper.openAccessibilitySettings(context)
            return "⚠️ AURA Phone Control બંધ છે! પહેલા Settings માંથી ચાલુ કરો."
        }
        if (!FloatingOverlayHelper.hasPermission(context)) {
            FloatingOverlayHelper.requestPermission(context)
            return "⚠️ પહેલા 'Display over other apps' પરમિશન ચાલુ કરો."
        }
        if (isRunning) return "⚠️ Skydive પહેલેથી ચાલુ છે. રોકવા માટે લાલ STOP બટન દબાવો."

        isRunning = true
        val modeLabel = if (mode == "teach") "👨‍🏫 Teacher Mode" else "🪂 Skydive Auto-Operator"
        FloatingOverlayHelper.showStopButton(context) { stop() }

        Thread {
            val blocked = JSONArray().apply {
                put("com.google.android.apps.nbu.paisa.user")
                put("com.phonepe.app")
                put("net.one97.paytm")
            }
            try {
                for (step in 1..maxSteps) {
                    if (!isRunning) break
                    val svc = AuraAccessibilityService.instance ?: break
                    val body = JSONObject().apply {
                        put("goal", goal)
                        put("ui_tree_text", getUiTreeWithCoords(svc))
                        put("current_app", "android")
                        put("mode", mode)
                        put("blocked_apps", blocked)
                    }
                    val resp = postJson(SKYDIVE_URL, body)
                    val action = resp.optString("action", "done").lowercase()
                    val target = resp.optString("target", "")
                    val textToType = resp.optString("text", "")
                    val x = resp.optInt("x", 0)
                    val y = resp.optInt("y", 0)
                    val guide = resp.optString("guide_text", resp.optString("message", ""))

                    if (guide.isNotBlank()) showToast(context, "🤖 સ્ટેપ $step: $guide")
                    if (x > 0 || y > 0) FloatingOverlayHelper.showTeacherCircle(context, x, y)
                    if (mode == "teach") break

                    when (action) {
                        "click" -> if (target.isNotBlank()) svc.clickByText(target)
                        "type" -> if (textToType.isNotBlank()) svc.typeText(textToType)
                        "back" -> svc.performBack()
                        "home" -> svc.performHome()
                        else -> break
                    }
                    Thread.sleep(1500)
                }
            } catch (e: Exception) {
                showToast(context, "⚠️ Skydive એરર: ${e.message}")
            } finally {
                isRunning = false
                FloatingOverlayHelper.hideStopButton(context)
            }
        }.start()

        return "$modeLabel શરૂ થઈ ગયું: \"$goal\"\n(સ્ક્રીન પર લાલ STOP બટન આવી ગયું છે.)"
    }

    private fun postJson(urlStr: String, body: JSONObject): JSONObject {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            connectTimeout = 60000; readTimeout = 60000; doOutput = true
        }
        OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }
        val st = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        return JSONObject(BufferedReader(InputStreamReader(st)).use { it.readText() })
    }
}