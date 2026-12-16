package com.alpesh.allrounderai

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private val serverUrl = "https://allrounder-ai-servers.onrender.com"
    private val VOICE_REQ_CODE = 101

    private lateinit var rootLayout: LinearLayout
    private lateinit var headerLayout: LinearLayout
    private lateinit var titleText: TextView
    private lateinit var chatContainer: LinearLayout
    private lateinit var scrollView: ScrollView
    private lateinit var inputBar: LinearLayout
    private lateinit var inputBox: EditText
    private lateinit var sendBtn: Button
    private lateinit var micBtn: Button
    private lateinit var themeBtn: Button
    private lateinit var memoryBtn: Button
    private lateinit var clearBtn: Button
    private lateinit var modeSpinner: Spinner

    private lateinit var tts: TextToSpeech
    private var isDarkMode = false
    private val chatHistory = JSONArray()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("AllRounderPrefs", Context.MODE_PRIVATE)
        isDarkMode = prefs.getBoolean("dark_mode", false)
        tts = TextToSpeech(this, this)

        buildUI()
        loadHistory()
        applyTheme()
    }

    private fun buildUI() {
        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        // Top Bar
        headerLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 42, 32, 20)
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        titleText = TextView(this).apply {
            text = "All-Rounder AI v2"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        themeBtn = makeIconBtn("🌙") {
            isDarkMode = !isDarkMode
            getSharedPreferences("AllRounderPrefs", Context.MODE_PRIVATE)
                .edit().putBoolean("dark_mode", isDarkMode).apply()
            applyTheme()
            rebuildChatBubbles()
        }

        memoryBtn = makeIconBtn("🧠") { showMemoryDialog() }

        clearBtn = makeIconBtn("🗑️") {
            AlertDialog.Builder(this)
                .setTitle("ચેટ સાફ કરો?")
                .setMessage("શું બધી જૂની ચેટ હિસ્ટ્રી ડિલીટ કરવી છે?")
                .setPositiveButton("હા") { _, _ ->
                    while (chatHistory.length() > 0) chatHistory.remove(0)
                    saveHistory()
                    chatContainer.removeAllViews()
                    addBubble("નવી ચેટ શરૂ થઈ ગઈ છે! સવાલ પૂછો અથવા 'યાદ રાખ: ...' લખો.", false, false)
                }
                .setNegativeButton("ના", null)
                .show()
        }

        topRow.addView(titleText)
        topRow.addView(themeBtn)
        topRow.addView(memoryBtn)
        topRow.addView(clearBtn)

        val modes = arrayOf(
            "💬 Personal Chat",
            "🔍 Live Google Search",
            "🏛️ Top 5 AI Council (+GPT-4o)",
            "🌐 Web Summarizer (URL)"
        )
        modeSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, modes)
        }

        headerLayout.addView(topRow)
        headerLayout.addView(modeSpinner)
        rootLayout.addView(headerLayout)

        // Chat Scroll Area
        scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        chatContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 20, 24, 20)
        }
        scrollView.addView(chatContainer)
        rootLayout.addView(scrollView)

        // Bottom Input Bar
        inputBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(16, 14, 16, 20)
            gravity = Gravity.CENTER_VERTICAL
        }

        micBtn = makeIconBtn("🎙️") { startVoiceInput() }

        inputBox = EditText(this).apply {
            hint = "સવાલ પૂછો અથવા 'યાદ રાખ: ...'"
            textSize = 15.5f
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(16, 14, 16, 14)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        sendBtn = Button(this).apply {
            text = "➤"
            textSize = 18f
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1A73E8"))
                cornerRadius = 50f
            }
            layoutParams = LinearLayout.LayoutParams(120, 110)
        }

        inputBar.addView(micBtn)
        inputBar.addView(inputBox)
        inputBar.addView(sendBtn)
        rootLayout.addView(inputBar)

        setContentView(rootLayout)

        sendBtn.setOnClickListener {
            val text = inputBox.text.toString().trim()
            if (text.isNotEmpty()) {
                inputBox.setText("")
                handleUserMessage(text)
            }
        }
    }

    private fun makeIconBtn(label: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            textSize = 16f
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(8, 8, 8, 8)
            layoutParams = LinearLayout.LayoutParams(105, 105)
            setOnClickListener { onClick() }
        }
    }

    private fun applyTheme() {
        val bg = if (isDarkMode) "#131314" else "#FFFFFF"
        val headerBg = if (isDarkMode) "#1E1F20" else "#F8F9FA"
        val inputBg = if (isDarkMode) "#1E1F20" else "#F1F3F4"
        val textCol = if (isDarkMode) "#E3E3E3" else "#1F1F1F"
        val hintCol = if (isDarkMode) "#9AA0A6" else "#5F6368"

        rootLayout.setBackgroundColor(Color.parseColor(bg))
        headerLayout.setBackgroundColor(Color.parseColor(headerBg))
        inputBar.setBackgroundColor(Color.parseColor(inputBg))
        titleText.setTextColor(Color.parseColor(textCol))
        inputBox.setTextColor(Color.parseColor(textCol))
        inputBox.setHintTextColor(Color.parseColor(hintCol))
        themeBtn.text = if (isDarkMode) "☀️" else "🌙"
    }

    private fun handleUserMessage(text: String) {
        if (text.startsWith("યાદ રાખ:") || text.startsWith("યાદ રાખ :")) {
            val fact = text.substringAfter(":").trim()
            if (fact.isNotEmpty()) {
                val prefs = getSharedPreferences("AllRounderPrefs", Context.MODE_PRIVATE)
                val oldMem = prefs.getString("permanent_memory", "") ?: ""
                val newMem = if (oldMem.isEmpty()) fact else "$oldMem\n• $fact"
                prefs.edit().putString("permanent_memory", newMem).apply()
                addBubble(text, true, true)
                addBubble("🧠 મેમરીમાં કાયમ માટે સેવ થઈ ગયું:\n$fact", false, true)
                return
            }
        }
        addBubble(text, true, true)
        sendToServer(text, modeSpinner.selectedItemPosition)
    }

    private fun addBubble(message: String, isUser: Boolean, save: Boolean): TextView {
        if (save) {
            chatHistory.put(JSONObject().apply {
                put("msg", message)
                put("user", isUser)
            })
            saveHistory()
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = if (isUser) Gravity.END else Gravity.START
            setPadding(0, 10, 0, 10)
        }

        val bubbleBg = when {
            isUser && isDarkMode -> "#004A77"
            isUser && !isDarkMode -> "#E8F0FE"
            !isUser && isDarkMode -> "#282A2C"
            else -> "#F1F3F4"
        }
        val textCol = when {
            isUser && isDarkMode -> "#C2E7FF"
            isUser && !isDarkMode -> "#0D47A1"
            !isUser && isDarkMode -> "#E3E3E3"
            else -> "#202124"
        }

        val tv = TextView(this).apply {
            text = message
            textSize = 15.5f
            setTextColor(Color.parseColor(textCol))
            setPadding(30, 22, 30, 22)
            setTextIsSelectable(true)
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bubbleBg))
                cornerRadius = 34f
            }
        }
        container.addView(tv)

        if (!isUser) {
            val actionRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(8, 4, 0, 0)
            }
            val copyBtn = TextView(this).apply {
                text = "📋 કોપી"
                textSize = 12.5f
                setTextColor(Color.parseColor("#1A73E8"))
                setPadding(12, 6, 24, 6)
                setOnClickListener {
                    val cb = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cb.setPrimaryClip(ClipData.newPlainText("AI Reply", tv.text))
                    Toast.makeText(this@MainActivity, "કોપી થઈ ગયું!", Toast.LENGTH_SHORT).show()
                }
            }
            val speakBtn = TextView(this).apply {
                text = "🔊 સાંભળો"
                textSize = 12.5f
                setTextColor(Color.parseColor("#1A73E8"))
                setPadding(12, 6, 12, 6)
                setOnClickListener {
                    tts.speak(tv.text.toString(), TextToSpeech.QUEUE_FLUSH, null, null)
                }
            }
            actionRow.addView(copyBtn)
            actionRow.addView(speakBtn)
            container.addView(actionRow)
        }

        chatContainer.addView(container)
        scrollView.post { scrollView.fullScroll(View.FOCUS_DOWN) }
        return tv
    }

    private fun sendToServer(userText: String, modeIndex: Int) {
        val loadingBubble = addBubble("⏳ વિચારી રહ્યું છું...", false, false)
        sendBtn.isEnabled = false

        val memory = getSharedPreferences("AllRounderPrefs", Context.MODE_PRIVATE)
            .getString("permanent_memory", "") ?: ""

        Thread {
            try {
                val (endpoint, jsonBody) = when (modeIndex) {
                    1 -> "/chat" to JSONObject().apply {
                        put("message", userText)
                        put("memory_context", memory)
                        put("use_search", true)
                    }
                    2 -> "/council" to JSONObject().apply {
                        put("question", userText)
                        put("memory_context", memory)
                    }
                    3 -> "/read-web" to JSONObject().apply {
                        put("url", userText)
                    }
                    else -> "/chat" to JSONObject().apply {
                        put("message", userText)
                        put("memory_context", memory)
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
                    chatHistory.put(JSONObject().apply {
                        put("msg", finalReply)
                        put("user", false)
                    })
                    saveHistory()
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

    private fun startVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "gu-IN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "ગુજરાતીમાં બોલો...")
        }
        try {
            startActivityForResult(intent, VOICE_REQ_CODE)
        } catch (e: Exception) {
            Toast.makeText(this, "આ ફોનમાં વોઈસ ઈનપુટ સપોર્ટ નથી.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == VOICE_REQ_CODE && resultCode == Activity.RESULT_OK) {
            val results = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = results?.firstOrNull()
            if (!spoken.isNullOrEmpty()) {
                inputBox.setText(spoken)
            }
        }
    }

    private fun showMemoryDialog() {
        val prefs = getSharedPreferences("AllRounderPrefs", Context.MODE_PRIVATE)
        val mem = prefs.getString("permanent_memory", "") ?: ""
        val edit = EditText(this).apply {
            setText(mem)
            hint = "તમારી યાદ રાખવા જેવી વાતો અહીં લખો..."
            setPadding(40, 30, 40, 30)
        }
        AlertDialog.Builder(this)
            .setTitle("🧠 Permanent Memory")
            .setView(edit)
            .setPositiveButton("સેવ કરો") { _, _ ->
                prefs.edit().putString("permanent_memory", edit.text.toString().trim()).apply()
                Toast.makeText(this, "મેમરી સેવ થઈ ગઈ!", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("બંધ કરો", null)
            .show()
    }

    private fun saveHistory() {
        val trimmed = JSONArray()
        val start = maxOf(0, chatHistory.length() - 40)
        for (i in start until chatHistory.length()) {
            trimmed.put(chatHistory.getJSONObject(i))
        }
        getSharedPreferences("AllRounderPrefs", Context.MODE_PRIVATE)
            .edit().putString("chat_history", trimmed.toString()).apply()
    }

    private fun loadHistory() {
        val saved = getSharedPreferences("AllRounderPrefs", Context.MODE_PRIVATE)
            .getString("chat_history", "[]") ?: "[]"
        val arr = JSONArray(saved)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            chatHistory.put(obj)
        }
        if (chatHistory.length() == 0) {
            addBubble("નમસ્તે અલ્પેશ! All-Rounder AI v2 તૈયાર છે. હવે Dark Mode, Memory, Copy અને Voice બધું ચાલુ છે.", false, false)
        } else {
            rebuildChatBubbles()
        }
    }

    private fun rebuildChatBubbles() {
        chatContainer.removeAllViews()
        for (i in 0 until chatHistory.length()) {
            val obj = chatHistory.getJSONObject(i)
            addBubble(obj.getString("msg"), obj.getBoolean("user"), false)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val res = tts.setLanguage(Locale("gu", "IN"))
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(Locale("hi", "IN"))
            }
        }
    }

    override fun onDestroy() {
        tts.stop()
        tts.shutdown()
        super.onDestroy()
    }
}
