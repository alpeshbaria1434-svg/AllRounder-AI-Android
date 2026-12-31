package com.alpesh.allrounderai

import android.content.Context
import android.content.Intent
import android.provider.Settings
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object PhoneControlHelper {
    private const val SERVER_URL = "https://allrounder-ai-servers.onrender.com"

    fun openAccessibilitySettings(context: Context) {
        val i = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(i)
    }

    fun handleCommand(context: Context, input: String): String? {
        val cmd = input.trim()
        val low = cmd.lowercase()

        if (low == "/control" || low.contains("કંટ્રોલ ચાલુ")) {
            openAccessibilitySettings(context)
            return "Accessibility Settings ખોલ્યા છે. 'AURA Phone Control' ચાલુ કરો."
        }
        if (low == "/stop" || low == "stop skydive" || low == "સ્ટોપ સ્કાયડાઈવ") {
            SkydiveHelper.stop()
            return "🛑 Skydive અટકાવ્યું."
        }

        val skyGoal = when {
            low.startsWith("/skydive ") -> cmd.substring(9).trim()
            low.startsWith("skydive ") -> cmd.substring(8).trim()
            low.startsWith("સ્કાયડાઈવ ") -> cmd.substring(10).trim()
            else -> null
        }
        if (!skyGoal.isNullOrBlank()) return SkydiveHelper.startAsync(context, skyGoal, "act")

        val teachGoal = when {
            low.startsWith("/teach ") -> cmd.substring(7).trim()
            low.startsWith("teach ") -> cmd.substring(6).trim()
            low.startsWith("શીખવ ") -> cmd.substring(5).trim()
            low.startsWith("શીખવાડ ") -> cmd.substring(7).trim()
            else -> null
        }
        if (!teachGoal.isNullOrBlank()) return SkydiveHelper.startAsync(context, teachGoal, "teach")

        if (low == "/ai-screen" || low.contains("સ્ક્રીન સમજાવ") || low.contains("explain screen")) {
            val s = AuraAccessibilityService.instance ?: run {
                openAccessibilitySettings(context)
                return "⚠️ AURA Phone Control બંધ છે! પહેલા ચાલુ કરો."
            }
            val txt = s.getScreenText()
            return if (txt.isBlank()) "સ્ક્રીન પર ટેક્સ્ટ મળ્યું નહીં." else askAi(txt)
        }

        val steps = cmd.split(Regex("\\s+(?:અને\\s+પછી|પછી|then)\\s+|\\n+", RegexOption.IGNORE_CASE))
            .map { it.trim() }.filter { it.isNotEmpty() }
        if (steps.size > 1) {
            val resList = steps.map { st -> "• $st → ${runStep(context, st) ?: "(ઓળખાયું નહીં)"}" }
            return "🤖 મલ્ટી-સ્ટેપ રિઝલ્ટ:\n" + resList.joinToString("\n")
        }
        return runStep(context, cmd)
    }

    private fun runStep(context: Context, raw: String): String? {
        val cmd = raw.trim()
        val low = cmd.lowercase()
        val isBack = low == "/back" || low == "back" || low.contains("બેક જા") || low.contains("પાછળ જા")
        val isHome = low == "/home" || low == "home" || low.contains("હોમ પર જા")
        val isRecents = low == "/recents" || low.contains("રીસન્ટ એપ")
        val isNotif = low == "/notif" || low.contains("નોટિફિકેશન ખોલ")
        val isScreen = low == "/screen" || low.contains("સ્ક્રીન વાંચ") || low.contains("સ્ક્રીન પર શું છે")

        val clickT = when {
            low.startsWith("/click ") -> cmd.substring(7).trim()
            low.startsWith("ક્લિક કર ") -> cmd.substring(9).trim()
            else -> null
        }
        val typeT = when {
            low.startsWith("/type ") -> cmd.substring(6).trim()
            low.startsWith("ટાઈપ કર ") -> cmd.substring(8).trim()
            else -> null
        }

        if (!(isBack || isHome || isRecents || isNotif || isScreen || clickT != null || typeT != null)) {
            if (low.startsWith("open ") || low.endsWith(" ખોલો") || low.endsWith(" ખોલ")) {
                val app = low.removePrefix("open ").removeSuffix(" ખોલો").removeSuffix(" ખોલ").trim()
                return openApp(context, app)
            }
            return null
        }

        val s = AuraAccessibilityService.instance ?: run {
            openAccessibilitySettings(context)
            return "⚠️ AURA Phone Control બંધ છે!"
        }
        return when {
            isBack -> if (s.performBack()) "✅ Back" else "❌ Back ફેઈલ"
            isHome -> if (s.performHome()) "✅ Home" else "❌ Home ફેઈલ"
            isRecents -> if (s.performRecents()) "✅ Recent Apps" else "❌ ફેઈલ"
            isNotif -> if (s.openNotifications()) "✅ Notification ખોલ્યું" else "❌ ફેઈલ"
            isScreen -> "📱 સ્ક્રીન:\n${s.getScreenText()}"
            clickT != null -> if (s.clickByText(clickT)) "✅ '$clickT' ક્લિક" else "❌ '$clickT' મળ્યું નહીં"
            typeT != null -> if (s.typeText(typeT)) "✅ '$typeT' ટાઈપ" else "❌ બોક્સ મળ્યું નહીં"
            else -> null
        }
    }

    private fun openApp(context: Context, name: String): String {
        val map = mapOf(
            "youtube" to "com.google.android.youtube",
            "whatsapp" to "com.whatsapp",
            "chrome" to "com.android.chrome",
            "instagram" to "com.instagram.android"
        )
        val pkg = map.entries.firstOrNull { name.contains(it.key) }?.value
        val intent = pkg?.let { context.packageManager.getLaunchIntentForPackage(it) }
        return if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            "✅ '$name' ખોલ્યું."
        } else "❌ '$name' મળ્યું નહીં."
    }

    private fun askAi(text: String): String {
        var reply = ""
        val t = Thread {
            try {
                val body = JSONObject().put("message", "આ સ્ક્રીનનો ટૂંકો ગુજરાતી સારાંશ આપો:\n${text.take(2500)}").put("chatId", "screen")
                val conn = (URL("$SERVER_URL/chat").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    connectTimeout = 20000; readTimeout = 20000; doOutput = true
                }
                OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }
                val st = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                val res = BufferedReader(InputStreamReader(st)).use { it.readText() }
                reply = JSONObject(res).optString("reply", res)
            } catch (e: Exception) { reply = "⚠️ એરર: ${e.message}" }
        }
        t.start(); t.join(22000)
        return "🧠 AI સ્ક્રીન સારાંશ:\n\n$reply"
    }
}