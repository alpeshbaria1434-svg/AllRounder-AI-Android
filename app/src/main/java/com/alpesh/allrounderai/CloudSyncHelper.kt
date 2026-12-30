package com.alpesh.allrounderai

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object CloudSyncHelper {

    const val V2_SERVER_URL = "https://allrounder-core-v2.onrender.com"
    const val DEFAULT_USER_ID = "alpesh_main"

    fun sendCloudChat(
        chatId: String?,
        message: String,
        mode: String = "personal_chat",
        onResult: (success: Boolean, newChatId: String?, reply: String) -> Unit
    ) {
        Thread {
            try {
                val body = JSONObject().apply {
                    put("user_id", DEFAULT_USER_ID)
                    if (!chatId.isNullOrBlank()) put("chat_id", chatId)
                    put("message", message)
                    put("mode", mode)
                }
                val resp = postJson("$V2_SERVER_URL/chat", body)
                val status = resp.optString("status", "")
                val returnedChatId = resp.optString("chat_id", chatId ?: "")
                val reply = resp.optString("reply", resp.toString())
                onResult(status == "ok" || reply.isNotBlank(), returnedChatId.ifBlank { null }, reply)
            } catch (e: Exception) {
                onResult(false, chatId, "⚠️ Cloud V2 એરર: ${e.message}")
            }
        }.start()
    }

    fun fetchCloudChats(onResult: (JSONArray) -> Unit) {
        Thread {
            try {
                val resp = getJson("$V2_SERVER_URL/chats/$DEFAULT_USER_ID")
                val chats = resp.optJSONArray("chats") ?: JSONArray()
                onResult(chats)
            } catch (e: Exception) {
                onResult(JSONArray())
            }
        }.start()
    }

    fun fetchCloudMessages(chatId: String, onResult: (JSONArray) -> Unit) {
        Thread {
            try {
                val resp = getJson("$V2_SERVER_URL/messages/$chatId")
                val msgs = resp.optJSONArray("messages") ?: JSONArray()
                onResult(msgs)
            } catch (e: Exception) {
                onResult(JSONArray())
            }
        }.start()
    }

    fun saveCloudMemory(content: String, category: String = "general", onResult: (Boolean) -> Unit) {
        Thread {
            try {
                val body = JSONObject().apply {
                    put("user_id", DEFAULT_USER_ID)
                    put("content", content)
                    put("category", category)
                }
                val resp = postJson("$V2_SERVER_URL/memory", body)
                onResult(resp.optString("status") == "ok")
            } catch (e: Exception) {
                onResult(false)
            }
        }.start()
    }

    fun fetchCloudMemories(onResult: (JSONArray) -> Unit) {
        Thread {
            try {
                val resp = getJson("$V2_SERVER_URL/memory/$DEFAULT_USER_ID")
                val memories = resp.optJSONArray("memories") ?: JSONArray()
                onResult(memories)
            } catch (e: Exception) {
                onResult(JSONArray())
            }
        }.start()
    }

    private fun postJson(urlStr: String, body: JSONObject): JSONObject {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            connectTimeout = 60000
            readTimeout = 60000
            doOutput = true
        }
        OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        val text = BufferedReader(InputStreamReader(stream)).use { it.readText() }
        return JSONObject(text)
    }

    private fun getJson(urlStr: String): JSONObject {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 45000
            readTimeout = 45000
        }
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        val text = BufferedReader(InputStreamReader(stream)).use { it.readText() }
        return JSONObject(text)
    }
}