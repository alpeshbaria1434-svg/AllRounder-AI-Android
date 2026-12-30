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
     * જો યુઝરનો મેસેજ ફોન કંટ્રોલ કમાન્ડ હોય તો તેને એક્ઝિક્યુટ કરીને રિઝલ્ટ આપે છે.
     * જો નોર્મલ ચેટ મેસેજ હોય તો null રિટર્ન કરે છે.
     */
    fun handleCommand(context: Context, input: String): String? {
        val cmd = input.trim()
        val lower = cmd.lowercase()

        if (lower == "/control" || lower == "/enable-control") {
            openAccessibilitySettings(context)
            return "Accessibility Settings ખોલી દીધા છે. ત્યાંથી 'AURA Phone Control' ચાલુ (ON) કરી દો."
        }

        val isControlCmd = lower == "/back" ||
                lower == "/home" ||
                lower == "/recents" ||
                lower == "/notif" ||
                lower == "/screen" ||
                lower.startsWith("/click ") ||
                lower.startsWith("/type ")

        if (!isControlCmd) return null

        val service = AuraAccessibilityService.instance
        if (service == null) {
            openAccessibilitySettings(context)
            return "⚠️ AURA Phone Control બંધ છે! મેં Settings ખોલી દીધા છે, પહેલા 'AURA Phone Control' ચાલુ કરો અને પછી ફરી કમાન્ડ આપો."
        }

        return when {
            lower == "/back" -> if (service.performBack()) "✅ Back દબાવ્યું." else "❌ Back ના થઈ શક્યું."
            lower == "/home" -> if (service.performHome()) "✅ Home સ્ક્રીન પર ગયા." else "❌ Home ના થઈ શક્યું."
            lower == "/recents" -> if (service.performRecents()) "✅ Recent Apps ખોલ્યા." else "❌ Recent Apps ના ખૂલ્યા."
            lower == "/notif" -> if (service.openNotifications()) "✅ Notification પેનલ ખોલી." else "❌ Notification ના ખૂલ્યું."
            lower == "/screen" -> {
                val text = service.getScreenText()
                if (text.isBlank()) "સ્ક્રીન પર કોઈ ટેક્સ્ટ મળ્યું નથી." else "📱 સ્ક્રીન પરનું લખાણ:\n$text"
            }
            lower.startsWith("/click ") -> {
                val target = cmd.substring(7).trim()
                if (service.clickByText(target)) "✅ '$target' પર ક્લિક કર્યું." else "❌ સ્ક્રીન પર '$target' મળ્યું નહીં."
            }
            lower.startsWith("/type ") -> {
                val textToType = cmd.substring(6).trim()
                if (service.typeText(textToType)) "✅ '$textToType' ટાઈપ કર્યું." else "❌ ટાઈપ કરવા માટે કોઈ બોક્સ મળ્યું નહીં."
            }
            else -> null
        }
    }
}
