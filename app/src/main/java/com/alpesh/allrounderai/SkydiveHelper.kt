package com.alpesh.allrounderai

import android.content.Context
import android.os.Handler
import android.os.Looper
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

    @Volatile
    var isRunning: Boolean = false

    fun stop() {
        isRunning = false
    }

    private fun showToast(context: Context, msg: String) {
        mainHandler.post {
            Toast.makeText(context.applicationContext, msg, Toast.LENGTH_LONG).show()
        }
    }

    /**
     * પૂરેપૂરું બેકગ્રાઉન્ડમાં ચાલે છે — UI Thread બ્લોક નહીં થાય એટલે એપ ક્યારેય ક્રેશ નહીં થાય.
     */
    fun startAsync(
        context: Context,
        goal: String,
        mode: String = "act",
        maxSteps: Int = 5
    ): String {
        val service = AuraAccessibilityService.instance
        if (service == null) {
            PhoneControlHelper.openAccessibilitySettings(context)
            return "⚠️ AURA Phone Control બંધ છે! મેં Settings ખોલી દીધા છે, પહેલા 'AURA Phone Control' ચાલુ કરો."
        }

        if (isRunning) {
            return "⚠️ Skydive પહેલેથી ચાલુ છે. અટકાવવા માટે '/stop' લખો."
        }

        isRunning = true
        val modeLabel = if (mode == "teach") "👨‍🏫 Teacher Mode" else "🪂 Skydive Auto-Operator"

        Thread {
            val blockedApps = JSONArray().apply {
                put("com.google.android.apps.nbu.paisa.user") // GPay
                put("com.phonepe.app") // PhonePe
                put("net.one97.paytm") // Paytm
            }

            try {
                for (step in 1..maxSteps) {
                    if (!isRunning) {
                        showToast(context, "🛑 Skydive અટકાવવામાં આવ્યું.")
                        break
                    }

                    val activeService = AuraAccessibilityService.instance ?: break
                    val uiTree = activeService.getScreenText().take(3000)

                    val body = JSONObject().apply {
                        put("goal", goal)
                        put("ui_tree_text", uiTree)
                        put("current_app", "android")
                        put("mode", mode)
                        put("blocked_apps", blockedApps)
                    }

                    val resp = postJson(SKYDIVE_URL, body)
                    val action = resp.optString("action", "done").lowercase()
                    val target = resp.optString("target", "")
                    val textToType = resp.optString("text", "")
                    val guideText = resp.optString(
                        "guide_text",
                        resp.optString("message", resp.optString("instruction", ""))
                    )

                    if (guideText.isNotBlank()) {
                        showToast(context, "🤖 સ્ટેપ $step: $guideText")
                    }

                    if (mode == "teach") {
                        break
                    }

                    when (action) {
                        "click" -> {
                            if (target.isNotBlank()) {
                                activeService.clickByText(target)
                            }
                        }
                        "type" -> {
                            if (textToType.isNotBlank()) {
                                activeService.typeText(textToType)
                            }
                        }
                        "back" -> activeService.performBack()
                        "home" -> activeService.performHome()
                        "done", "stop", "blocked" -> break
                        else -> break
                    }

                    Thread.sleep(1500)
                }
            } catch (e: Exception) {
                showToast(context, "⚠️ Skydive એરર: ${e.message}")
            } finally {
                isRunning = false
            }
        }.start()

        return "$modeLabel શરૂ થઈ ગયું છે: \"$goal\"\n(બેકગ્રાઉન્ડમાં ચાલે છે — દરેક સ્ટેપની સૂચના સ્ક્રીન પર દેખાશે.)"
    }

    private fun postJson(urlStr: String, body: JSONObject): JSONObject {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            connectTimeout = 45000
            readTimeout = 45000
            doOutput = true
        }
        OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        val text = BufferedReader(InputStreamReader(stream)).use { it.readText() }
        return JSONObject(text)
    }
}