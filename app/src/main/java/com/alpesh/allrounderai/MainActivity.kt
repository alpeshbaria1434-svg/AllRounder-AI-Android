package com.alpesh.allrounderai

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : AppCompatActivity() {

    private val serverUrl = "https://allrounder-ai-servers.onrender.com"
    private lateinit var chatContainer: LinearLayout
    private lateinit var scrollView: ScrollView
    private lateinit var inputBox: EditText
    private lateinit var sendBtn: Button
    private lateinit var modeSpinner: Spinner

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#FFFFFF"))
        }

        // Top Bar
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F8F9FA"))
            setPadding(36, 48, 36, 24)
        }

        val title = TextView(this).apply {
            text = "All-Rounder AI"
            textSize = 22f
            setTextColor(Color.parseColor("#1F1F1F"))
            setTypeface(null, android.graphics.Typeface.BOLD)
        }

        val modes = arrayOf(
            "💬 Personal Chat",
            "🔍 Live Google Search",
            "🏛️ Top 5 AI Council",
            "🌐 Web Summarizer (URL)"
        )
        modeSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, modes)
        }

        header.addView(title)
        header.addView(modeSpinner)
        root.addView(header)

        // Chat Scroll Area
        scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
        }
        chatContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
        }
        scrollView.addView(chatContainer)
        root.addView(scrollView)

        // Bottom Input Bar
        val inputBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(20, 16, 20, 24)
            setBackgroundColor(Color.parseColor("#F1F3F4"))
            gravity = Gravity.CENTER_VERTICAL
        }

        inputBox = EditText(this).apply {
            hint = "તમારો સવાલ અથવા URL લખો..."
            textSize = 16f
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(20, 16, 20, 16)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        sendBtn = Button(this).apply {
            text = "મોકલો"
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1A73E8"))
                cornerRadius = 40f
            }
        }

        inputBar.addView(inputBox)
        inputBar.addView(sendBtn)
        root.addView(inputBar)

        setContentView(root)

        addBubble("નમસ્તે અલ્પેશ! તમારી અસલી Android AI એપ તૈયાર છે. ઉપરથી મોડ પસંદ કરીને સવાલ પૂછો.", false)

        sendBtn.setOnClickListener {
            val text = inputBox.text.toString().trim()
            if (text.isNotEmpty()) {
                inputBox.setText("")
                addBubble(text, true)
                sendToServer(text, modeSpinner.selectedItemPosition)
            }
        }
    }

    private fun addBubble(message: String, isUser: Boolean): TextView {
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = if (isUser) Gravity.END else Gravity.START
            setPadding(0, 10, 0, 10)
        }

        val tv = TextView(this).apply {
            text = message
            textSize = 15.5f
            setTextColor(if (isUser) Color.parseColor("#0D47A1") else Color.parseColor("#202124"))
            setPadding(32, 24, 32, 24)
            setTextIsSelectable(true)
            background = GradientDrawable().apply {
                setColor(if (isUser) Color.parseColor("#E8F0FE") else Color.parseColor("#F1F3F4"))
                cornerRadius = 36f
            }
        }

        wrapper.addView(tv)
        chatContainer.addView(wrapper)
        scrollView.post { scrollView.fullScroll(View.FOCUS_DOWN) }
        return tv
    }

    private fun sendToServer(userText: String, modeIndex: Int) {
        val loadingBubble = addBubble("⏳ વિચારી રહ્યું છું... (પહેલી વાર સર્વર જાગતા 30-50 સેકન્ડ લાગી શકે)", false)
        sendBtn.isEnabled = false

        Thread {
            try {
                val (endpoint, jsonBody) = when (modeIndex) {
                    1 -> "/chat" to JSONObject().apply {
                        put("message", userText)
                        put("use_search", true)
                    }
                    2 -> "/council" to JSONObject().apply {
                        put("question", userText)
                    }
                    3 -> "/read-web" to JSONObject().apply {
                        put("url", userText)
                    }
                    else -> "/chat" to JSONObject().apply {
                        put("message", userText)
                        put("use_search", false)
                    }
                }

                val url = URL(serverUrl + endpoint)
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                conn.connectTimeout = 90000
                conn.readTimeout = 90000
                conn.doOutput = true

                OutputStreamWriter(conn.outputStream).use { it.write(jsonBody.toString()) }

                val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                val responseText = BufferedReader(InputStreamReader(stream)).use { it.readText() }
                val jsonResp = JSONObject(responseText)

                val finalReply = when (modeIndex) {
                    2 -> "👑 Master Judge નિર્ણય:\n\n" + jsonResp.optString("master_verdict", responseText)
                    3 -> "🌐 વેબસાઈટ સારાંશ:\n\n" + jsonResp.optString("summary", responseText)
                    else -> jsonResp.optString("reply", responseText)
                }

                runOnUiThread {
                    loadingBubble.text = finalReply
                    sendBtn.isEnabled = true
                    scrollView.post { scrollView.fullScroll(View.FOCUS_DOWN) }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    loadingBubble.text = "⚠️ કનેક્શન એરર: ${e.message}"
                    sendBtn.isEnabled = true
                }
            }
        }.start()
    }
}
