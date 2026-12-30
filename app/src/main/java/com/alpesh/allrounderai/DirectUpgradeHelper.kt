package com.alpesh.allrounderai

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object DirectUpgradeHelper {

    fun isPushCommand(text: String): Boolean {
        return text.trim().startsWith("///AURA_PUSH")
    }

    fun executePush(
        serverUrl: String,
        rawText: String,
        onResult: (String) -> Unit
    ) {
        Thread {
            try {
                val lines = rawText.trim().lines()
                var repo = "AllRounder-AI-Android"
                var filePath = ""
                var commitMsg = "AURA 1-Click Upgrade"
                val codeBuilder = StringBuilder()
                var inCode = false

                for (line in lines) {
                    if (inCode) {
                        codeBuilder.append(line).append("\n")
                    } else {
                        val trimmed = line.trim()
                        when {
                            trimmed.startsWith("REPO:") -> repo = trimmed.substringAfter("REPO:").trim()
                            trimmed.startsWith("PATH:") -> filePath = trimmed.substringAfter("PATH:").trim()
                            trimmed.startsWith("MSG:") -> commitMsg = trimmed.substringAfter("MSG:").trim()
                            trimmed.startsWith("CODE:") -> inCode = true
                        }
                    }
                }

                val code = codeBuilder.toString().trimEnd()
                if (filePath.isEmpty() || code.isEmpty()) {
                    onResult("⚠️ ફોર્મેટમાં ભૂલ છે: PATH અથવા CODE ખાલી છે.")
                    return@Thread
                }

                val jsonBody = JSONObject().apply {
                    put("repo", repo)
                    put("file_path", filePath)
                    put("content", code)
                    put("commit_message", commitMsg)
                }

                val url = URL("$serverUrl/aura/direct-push")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                conn.connectTimeout = 60000
                conn.readTimeout = 60000
                conn.doOutput = true

                OutputStreamWriter(conn.outputStream).use { it.write(jsonBody.toString()) }

                val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                val responseText = BufferedReader(InputStreamReader(stream)).use { it.readText() }
                val jsonResp = JSONObject(responseText)

                if (jsonResp.optString("status") == "success") {
                    onResult("🚀 1-Click Upgrade સફળ!\n\nRepo: $repo\nFile: $filePath\n\nGitHub પર કોડ અપડેટ થઈ ગયો છે અને બિલ્ડ/ડિપ્લોય શરૂ થઈ ગયું છે!")
                } else {
                    onResult("❌ Upgrade ફેઈલ થયું:\n${jsonResp.optString("message", responseText)}")
                }
            } catch (e: Exception) {
                onResult("⚠️ Direct Push એરર: ${e.message}")
            }
        }.start()
    }
}
