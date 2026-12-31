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
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun handleCommand(context: Context, input: String): String? {
        val cmd = input.trim()
        val lower = cmd.lowercase()

        // Accessibility Settings ખોલવા
        if (lower == "/control" || lower == "/enable-control" ||
            lower.contains("કંટ્રોલ ચાલુ") || lower.contains("enable control")
        ) {
            openAccessibilitySettings(context)
            return "Accessibility Settings ખોલી દીધા છે. ત્યાંથી 'AURA Phone Control' ચાલુ (ON) કરી દો."
        }

        // Skydive અટકાવવા
        if (lower == "/stop" || lower == "stop skydive" || lower == "સ્ટોપ સ્કાયડાઈવ") {
            SkydiveHelper.stop()
            return "🛑 Skydive અટકાવવાનો આદેશ આપી દીધો છે."
        }

        // Skydive Auto-Operator ('સ્કાયડાઈવ ...' અથવા '/skydive ...')
        val skydiveGoal: String? = when {
            lower.startsWith("/skydive ") -> cmd.substring(9).trim()
            lower.startsWith("skydive ") -> cmd.substring(8).trim()
            lower.startsWith("સ્કાયડાઈવ ") -> cmd.substring(10).trim()
            else -> null
        }
        if (!skydiveGoal.isNullOrBlank()) {
            return SkydiveHelper.startAsync(context, goal = skydiveGoal, mode = "act")
        }

        // Teacher Mode ('શીખવ ...' અથવા '/teach ...')
        val teachGoal: String? = when {
            lower.startsWith("/teach ") -> cmd.substring(7).trim()
            lower.startsWith("teach ") -> cmd.substring(6).trim()
            lower.startsWith("શીખવ ") -> cmd.substring(5).trim()
            lower.startsWith("શીખવાડ ") -> cmd.substring(7).trim()
            else -> null
        }
        if (!teachGoal.isNullOrBlank()) {
            return SkydiveHelper.startAsync(context, goal = teachGoal, mode = "teach")
        }

        // સ્ક્રીન પરનું લખાણ AI ને મોકલીને સમજાવવું
        val isAiScreen = lower == "/ai-screen" ||
                lower.contains("સ્ક્રીન સમજાવ") ||
                lower.contains("સ્ક્રીન વિશે બતાવ") ||
                lower.contains("આ પેજ સમજાવ") ||
                lower.contains("explain screen") ||
                lower.contains("summarize screen")

        if (isAiScreen) {
            val service = AuraAccessibilityService.instance
            if (service == null) {
                openAccessibilitySettings(context)
                return "⚠️ AURA Phone Control બંધ છે! મેં Settings ખોલી દીધા છે, પહેલા 'AURA Phone Control' ચાલુ કરો."
            }
            val screenText = service.getScreenText()
            if (screenText.isBlank()) {
                return "સ્ક્રીન પર કોઈ ટેક્સ્ટ મળ્યું નથી."
            }
            return askAiAboutScreen(screenText)
        }

        // મલ્ટી-સ્ટેપ કમાન્ડ ચેક
        val steps = splitMultiSteps(cmd)
        if (steps.size > 1) {
            val results = mutableListOf<String>()
            var anyMatched = false
            for (step in steps) {
                val res = executeSingleStep(context, step)
                if (res != null) {
                    anyMatched = true
                    results.add("• $step → $res")
                } else {
                    results.add("• $step → (ઓળખાયું નથી)")
                }
            }
            if (anyMatched) {
                return "🤖 મલ્ટી-સ્ટેપ ઓટોમેશન રિઝલ્ટ:\n" + results.joinToString("\n")
            }
        }

        return executeSingleStep(context, cmd)
    }

    private fun splitMultiSteps(input: String): List<String> {
        val rawSteps = input.split(
            Regex("\\s+(?:અને\\s+પછી|પછી|then)\\s+|\\n+", RegexOption.IGNORE_CASE)
        )
        return rawSteps.map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun executeSingleStep(context: Context, rawStep: String): String? {
        val cmd = rawStep.trim()
        val lower = cmd.lowercase()

        val isBack = lower == "/back" || lower == "back" || lower.contains("પાછળ જા") || lower.contains("બેક જા") || lower.contains("બેક કર")
        val isHome = lower == "/home" || lower == "home" || lower.contains("હોમ પર જા") || lower.contains("હોમ સ્ક્રીન") || lower.contains("go home")
        val isRecents = lower == "/recents" || lower.contains("રીસન્ટ એપ") || lower.contains("recent apps")
        val isNotif = lower == "/notif" || lower.contains("નોટિફિકેશન ખોલ") || lower.contains("open notification") || lower.contains("show notification")
        val isScreenRead = lower == "/screen" || lower.contains("સ્ક્રીન વાંચ") || lower.contains("સ્ક્રીન પર શું છે") || lower.contains("read screen") || lower.contains("what is on screen")

        val clickTarget: String? = when {
            lower.startsWith("/click ") -> cmd.substring(7).trim()
            lower.startsWith("click ") -> cmd.substring(6).trim()
            lower.startsWith("ક્લિક કર ") -> cmd.substring(9).trim()
            lower.startsWith("ક્લિક ") -> cmd.substring(6).trim()
            else -> null
        }

        val typeContent: String? = when {
            lower.startsWith("/type ") -> cmd.substring(6).trim()
            lower.startsWith("type ") -> cmd.substring(5).trim()
            lower.startsWith("ટાઈપ કર ") -> cmd.substring(8).trim()
            lower.startsWith("લખ ") -> cmd.substring(3).trim()
            else -> null
        }

        val openAppName: String? = when {
            lower.startsWith("open ") -> cmd.substring(5).trim()
            lower.endsWith(" ખોલો") -> cmd.removeSuffix(" ખોલો").trim()
            lower.endsWith(" ખોલ") -> cmd.removeSuffix(" ખોલ").trim()
            else -> null
        }

        val isControlCmd = isBack || isHome || isRecents || isNotif || isScreenRead ||
                !clickTarget.isNullOrBlank() || !typeContent.isNullOrBlank()

        if (!isControlCmd && !openAppName.isNullOrBlank()) {
            return openAppByName(context, openAppName)
        }

        if (!isControlCmd) return null

        val service = AuraAccessibilityService.instance
        if (service == null) {
            openAccessibilitySettings(context)
            return "⚠️ AURA Phone Control બંધ છે! મેં Settings ખોલી દીધા છે, પહેલા 'AURA Phone Control' ચાલુ કરો અને પછી ફરી કમાન્ડ આપો."
        }

        return when {
            isBack -> if (service.performBack()) "✅ Back દબાવ્યું." else "❌ Back ના થઈ શક્યું."
            isHome -> if (service.performHome()) "✅ Home સ્ક્રીન પર ગયા." else "❌ Home ના થઈ શક્યું."
            isRecents -> if (service.performRecents()) "✅ Recent Apps ખોલ્યા." else "❌ Recent Apps ના ખૂલ્યા."
            isNotif -> if (service.openNotifications()) "✅ Notification પેનલ ખોલી." else "❌ Notification