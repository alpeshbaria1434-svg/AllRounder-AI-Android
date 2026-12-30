package com.alpesh.allrounderai

import android.content.Context
import android.content.Intent
import android.provider.Settings

object PhoneControlHelper {

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    /**
     * જૂના સ્લેશ કમાન્ડ (/home, /click) અને સાદી ગુજરાતી/અંગ્રેજી ભાષા બંનેને સમજીને
     * AccessibilityService દ્વારા ફોન કંટ્રોલ અને સ્ક્રીન રીડિંગ કરે છે.
     */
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

        // કમાન્ડ ઓળખવો (સ્લેશ + નેચરલ લેંગ્વેજ)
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

        val isControlCmd = isBack || isHome || isRecents || isNotif || isScreenRead ||
                !clickTarget.isNullOrBlank() || !typeContent.isNullOrBlank()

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
            isNotif -> if (service.openNotifications()) "✅ Notification પેનલ ખોલી." else "❌ Notification ના ખૂલ્યું."
            isScreenRead -> {
                val text = service.getScreenText()
                if (text.isBlank()) {
                    "સ્ક્રીન પર કોઈ ટેક્સ્ટ મળ્યું નથી."
                } else {
                    "📱 સ્ક્રીન પરનું લખાણ:\n$text"
                }
            }
            !clickTarget.isNullOrBlank() -> {
                if (service.clickByText(clickTarget)) "✅ '$clickTarget' પર ક્લિક કર્યું." else "❌ સ્ક્રીન પર '$clickTarget' મળ્યું નહીં."
            }
            !typeContent.isNullOrBlank() -> {
                if (service.typeText(typeContent)) "✅ '$typeContent' ટાઈપ કર્યું." else "❌ ટાઈપ કરવા માટે કોઈ બોક્સ મળ્યું નહીં."
            }
            else -> null
        }
    }
}