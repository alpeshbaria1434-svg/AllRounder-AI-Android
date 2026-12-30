package com.alpesh.allrounderai

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object SkydiveHelper {

    private const val SKYDIVE_URL = "https://allrounder-core-v2.onrender.com/skydive/step"
    @Volatile
    var isRunning: Boolean = false

    fun stop() {
        isRunning = false
    }

    /**
     * mode = "act" (Auto-Operator: જાતે ક્લિક/ટાઈપ કરે)
     * mode = "teach" (Teacher Mode: માત્ર સમજાવે કે ક્યાં ક્લિક કરવું)
     */
    fun runGoal(
        goal: String,
        mode: String = "act",
        maxSteps: Int = 5
    ): String {
        val service = AuraAccessibilityService.instance
            ?: return "⚠️ AURA Phone Control બંધ છે! પહેલા Settings માંથી 'AURA Phone Control' ચાલુ કરો."

        isRunning = true
        val log = StringBuilder()
        val modeLabel = if (mode == "teach") "👨‍🏫 Teacher Mode" else "🪂 Skydive Auto-Operator"
        log.append("$modeLabel શરૂ કર્યું: \"$goal\"\n\n")

        val blockedApps = JSONArray().apply {
            put("com.google.android.apps.nbu.paisa.user") // GPay
            put("com.phonepe.app") // PhonePe
            put("net.one97.paytm") // Paytm
        }

        try {
            for (step in 1..maxSteps) {
                if (!isRunning) {
                    log.append("🛑 યુઝર દ્વારા અટકાવવામાં આવ્યું.\n")
                    break
                }

                val uiTree = service.getScreenText().take(3000)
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
                val message = resp.optString("message", resp.optString("instruction", resp.toString()))

                log.append("સ્ટેપ $step: $message\n")

                if (mode == "teach") {
                    // Teacher Mode માં માત્ર ગાઈડ આપે, જાતે ક્લિક ન કરે
                    break
                }

                when (action) {
                    "click" -> {
                        if (target.isNotBlank()) {
                            val ok = service.clickByText(target)
                            log.append(if (ok) "  ✅ '$target' પર ક્લિક કર્યું.\n" else "  ❌ '$target' મળ્યું નહીં.\n")
                        }
                    }
                    "type" -> {
                        if (textToType.isNotBlank()) {
                            val ok = service.typeText(textToType)
                            log.append(if (ok) "  ✅ '$textToType' ટાઈપ કર્યું.\n" else "  ❌ ટાઈપ બોક્સ મળ્યું નહીં.\n")
                        }
                    }
                    "back" -> {
                        service.performBack()
                        log.append("  ✅ Back દબાવ્યું.\n")
                    }
                    "home" -> {
                        service.performHome()
                        log.append("  ✅ Home પર ગયા.\n")
                    }
                    "done", "stop", "blocked" -> {
                        break
                    }
                    else -> {
                        break
                    }
                }

                Thread.sleep(1500)
            }
        } catch (e: Exception) {
            log.append("⚠️ Skydive એરર: ${e.message}\n")
        } finally {
            isRunning = false
        }

        return log.toString().trim()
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