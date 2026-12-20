package com.allrounder.ai

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
    }

    fun openAppByName(appName: String) {
        val lowerAppName = appName.lowercase().trim()
        
        // Explicit package handling for WhatsApp, Chrome, YouTube, Instagram
        val packageName = when {
            lowerAppName.contains("whatsapp") -> "com.whatsapp"
            lowerAppName.contains("chrome") -> "com.android.chrome"
            lowerAppName.contains("youtube") -> "com.google.android.youtube"
            lowerAppName.contains("instagram") -> "com.instagram.android"
            else -> null
        }

        if (packageName != null) {
            val intent = packageManager.getLaunchIntentForPackage(packageName)
            if (intent != null) {
                startActivity(intent)
                return
            }
        }

        // For other apps, search through installed apps on the phone
        // Prevent opening api.whatsapp.com or generic Settings unless explicitly requested properly
        if (lowerAppName.contains("api.whatsapp.com") || (lowerAppName.contains("setting") && !lowerAppName.contains("settings"))) {
            Toast.makeText(this, "આ એપ ખોલવાની મંજૂરી નથી.", Toast.LENGTH_SHORT).show()
            return
        }

        val installedApps = packageManager.getInstalledApplications(0)
        val foundApp = installedApps.find { app ->
            val label = packageManager.getApplicationLabel(app).toString().lowercase()
            label.contains(lowerAppName)
        }

        if (foundApp != null) {
            val intent = packageManager.getLaunchIntentForPackage(foundApp.packageName)
            if (intent != null) {
                startActivity(intent)
                return
            }
        }

        Toast.makeText(this, "$appName એપ મળી નથી.", Toast.LENGTH_SHORT).show()
    }
}