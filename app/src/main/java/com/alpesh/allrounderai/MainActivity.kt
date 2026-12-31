package com.alpesh.allrounderai

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.util.Base64
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import java.util.UUID

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private val serverUrl = "https://allrounder-ai-servers.onrender.com"
    private val VOICE_REQ_CODE = 101
    private val FILE_REQ_CODE = 102

    private lateinit var rootLayout: LinearLayout
    private lateinit var headerLayout: LinearLayout
    private lateinit var titleText: TextView
    private lateinit var chatContainer: LinearLayout
    private lateinit var scrollView: ScrollView
    private lateinit var attachmentBar: LinearLayout
    private lateinit var attachmentLabel: TextView
    private lateinit var inputBar: LinearLayout
    private lateinit var inputBox: EditText
    private lateinit var sendBtn: Button
    private lateinit var attachBtn: Button
    private lateinit var micBtn: Button
    private lateinit var toolsBtn: Button
    private lateinit var themeBtn: Button
    private lateinit var memoryBtn: Button
    private lateinit var clearBtn: Button
    private lateinit var chatsBtn: Button
    private lateinit var newChatBtn: Button
    private lateinit var modeSpinner: Spinner
    private lateinit var geminiWebView: WebView

    private lateinit var tts: TextToSpeech
    private var isDarkMode = false
    private val chatHistory = JSONArray()

    private var currentChatId: String = ""
    private var cloudChatId: String? = null
    private var currentChatTitle: String = "નવી ચેટ"

    private var selectedFileBase64: String? = null
    private var selectedFileMime: String? = null
    private var selectedFileName: String? = null
     private var selectedFileUri: Uri? = null

    private val dynamicModesMap = mutableMapOf<String, String>()
    private val staticModesCount = 13

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

        val prefs = getSharedPreferences("AllRounderPrefs", Context.MODE_PRIVATE)
        isDarkMode = prefs.getBoolean("dark_mode", false)
        tts = TextToSpeech(this, this)

        initCurrentChat()
        buildUIWithSplash()
        loadHistory()
        applyTheme()
        fetchDynamicModes()
    }

    private fun initCurrentChat() {
        val prefs = getSharedPreferences("AllRounderPrefs", Context.MODE_PRIVATE)
        currentChatId = prefs.getString("current_chat_id", "") ?: ""
        if (currentChatId.isEmpty()) {
            currentChatId = UUID.randomUUID().toString()
            currentChatTitle = "નવી ચેટ"
            prefs.edit().putString("current_chat_id", currentChatId).apply()
        } else {
            val sessionsArr = getAllChatSessions()
            var foundTitle = ""
            for (i in 0 until sessionsArr.length()) {
                val sObj = sessionsArr.getJSONObject(i)
                if (sObj.optString("chatId") == currentChatId) {
                    foundTitle = sObj.optString("title", "નવી ચેટ")
                    break
                }
            }
            currentChatTitle = if (foundTitle.isNotEmpty()) foundTitle else "નવી ચેટ"
        }
    }
        private fun getAllChatSessions(): JSONArray {
        val prefs = getSharedPreferences("AllRounderPrefs", Context.MODE_PRIVATE)
        val raw = prefs.getString("all_chat_sessions", "[]") ?: "[]"
        val arr = JSONArray(raw)
        val cleaned = JSONArray()
        for (i in 0 until arr.length()) {
            val sObj = arr.optJSONObject(i) ?: continue
            val msgs = sObj.optJSONArray("messages")
            var hasUserMsg = false
            if (msgs != null) {
                for (j in 0 until msgs.length()) {
                    if (msgs.optJSONObject(j)?.optBoolean("user", false) == true) {
                        hasUserMsg = true
                        break
                    }
                }
            }
            if (hasUserMsg) cleaned.put(sObj)
        }
        return cleaned
    }

    private fun saveAllChatSessions(sessions: JSONArray) {
        val prefs = getSharedPreferences("AllRounderPrefs", Context.MODE_PRIVATE)
        prefs.edit().putString("all_chat_sessions", sessions.toString()).apply()
    }

    private fun updateCurrentSessionInStorage() {
        var hasUserMsg = false
        for (i in 0 until chatHistory.length()) {
            val obj = chatHistory.optJSONObject(i)
            if (obj != null && obj.optBoolean("user", false)) {
                hasUserMsg = true
                if (currentChatTitle == "નવી ચેટ" || currentChatTitle.isEmpty()) {
                    val msgText = obj.optString("msg", "").trim()
                    if (msgText.isNotEmpty()) {
                        currentChatTitle = if (msgText.length > 25) msgText.substring(0, 25) + "..." else msgText
                    }
                }
                break
            }
        }

        // જ્યાં સુધી યુઝર પહેલો મેસેજ ન મોકલે ત્યાં સુધી ખાલી ચેટ સેવ નહીં થાય
        if (!hasUserMsg) return

        val sessions = getAllChatSessions()
        val newSessions = JSONArray()
        var found = false

        for (i in 0 until sessions.length()) {
            val sObj = sessions.getJSONObject(i)
            if (sObj.optString("chatId") == currentChatId) {
                sObj.put("title", currentChatTitle)
                sObj.put("messages", JSONArray(chatHistory.toString()))
                newSessions.put(sObj)
                found = true
            } else {
                newSessions.put(sObj)
            }
        }

        if (!found) {
            val newObj = JSONObject().apply {
                put("chatId", currentChatId)
                put("title", currentChatTitle)
                put("messages", JSONArray(chatHistory.toString()))
            }
            newSessions.put(newObj)
        }
        saveAllChatSessions(newSessions)
    }

    private fun createNewChat() {
        currentChatId = UUID.randomUUID().toString()
        currentChatTitle = "નવી ચેટ"
        val prefs = getSharedPreferences("AllRounderPrefs", Context.MODE_PRIVATE)
        prefs.edit().putString("current_chat_id", currentChatId).apply()

        while (chatHistory.length() > 0) chatHistory.remove(0)
        chatContainer.removeAllViews()
        addBubble(
            "નવી ચેટ શરૂ! હવે AURA Brain (Plan, 8-Agent Council, Research, Self-Heal) પણ લાઈવ છે.",
            false,
            false
        )
    }



    private fun switchChat(targetChatId: String) {
        val sessions = getAllChatSessions()
        for (i in 0 until sessions.length()) {
            val sObj = sessions.getJSONObject(i)
            if (sObj.optString("chatId") == targetChatId) {
                currentChatId = targetChatId
                currentChatTitle = sObj.optString("title", "નવી ચેટ")
                val prefs = getSharedPreferences("AllRounderPrefs", Context.MODE_PRIVATE)
                prefs.edit().putString("current_chat_id", currentChatId).apply()

                while (chatHistory.length() > 0) chatHistory.remove(0)
                val msgs = sObj.optJSONArray("messages") ?: JSONArray()
                for (j in 0 until msgs.length()) {
                    chatHistory.put(msgs.getJSONObject(j))
                }
                rebuildChatBubbles()
                break
            }
        }
    }

    private fun deleteSingleChat(targetChatId: String) {
        val sessions = getAllChatSessions()
        val newSessions = JSONArray()
        for (i in 0 until sessions.length()) {
            val sObj = sessions.getJSONObject(i)
            if (sObj.optString("chatId") != targetChatId) {
                newSessions.put(sObj)
            }
        }
        saveAllChatSessions(newSessions)

        if (currentChatId == targetChatId) {
            if (newSessions.length() > 0) {
                val first = newSessions.getJSONObject(0)
                switchChat(first.optString("chatId"))
            } else {
                createNewChat()
            }
        }
    }

    private fun showChatsDialog() {
        val sessions = getAllChatSessions()
        if (sessions.length() == 0) {
            createNewChat()
        }

        val updatedSessions = getAllChatSessions()
        val count = updatedSessions.length()
        val titles = Array(count) { i -> updatedSessions.getJSONObject(i).optString("title", "ચેટ") }

        val builder = AlertDialog.Builder(this)
        builder.setTitle("☰ બધી ચેટ્સ ($count)")

        if (count == 0) {
            builder.setMessage("કોઈ સેવ કરેલી ચેટ નથી.")
            builder.setPositiveButton("બંધ કરો", null)
            builder.show()
            return
        }

        val listLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 16, 16, 16)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val listView = ListView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, titles) {
            override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup): View {
                val view = super.getView(position, convertView, parent)
                val tv = view.findViewById<TextView>(android.R.id.text1)
                tv.textSize = 15f
                tv.setTextColor(if (isDarkMode) Color.parseColor("#E3E3E3") else Color.parseColor("#1F1F1F"))
                return view
            }
        }
        listView.adapter = adapter

        val dialogHolder = arrayOf<AlertDialog?>(null)

        listView.setOnItemClickListener { _, _, position, _ ->
            val sObj = updatedSessions.getJSONObject(position)
            val chatId = sObj.optString("chatId")
            switchChat(chatId)
            dialogHolder[0]?.dismiss()
        }

        listView.setOnItemLongClickListener { _, _, position, _ ->
            val sObj = updatedSessions.getJSONObject(position)
            val chatId = sObj.optString("chatId")
            val chatTitle = sObj.optString("title", "ચેટ")
            AlertDialog.Builder(this)
                .setTitle("ડિલીટ કરો?")
                .setMessage("શું તમે '$chatTitle' ડિલીટ કરવા માંગો છો?")
                .setPositiveButton("હા") { _, _ ->
                    deleteSingleChat(chatId)
                    dialogHolder[0]?.dismiss()
                    showChatsDialog()
                }
                .setNegativeButton("ના", null)
                .show()
            true
        }

        listLayout.addView(TextView(this).apply {
            text = "ટિપ: કોઈ પણ ચેટ ખોલવા માટે ક્લિક કરો. ડિલીટ કરવા માટે લાંબો સમય દબાવો (Long Press) અથવા નીચે બટન વાપરો."
            textSize = 12.5f
            setTextColor(Color.parseColor("#5F6368"))
            setPadding(0, 0, 0, 12)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        })
        listLayout.addView(listView)

        builder.setView(listLayout)
        builder.setPositiveButton("બંધ કરો", null)
        builder.setNegativeButton("➕ નવી ચેટ") { _, _ -> createNewChat() }

                builder.setNeutralButton("☁️ Cloud Chats") { _, _ ->
            Toast.makeText(this, "☁️ ક્લાઉડ ચેટ્સ લોડ થઈ રહી છે...", Toast.LENGTH_SHORT).show()
            CloudSyncHelper.fetchCloudChats { chatsArr ->
                runOnUiThread {
                    if (chatsArr.length() == 0) {
                        Toast.makeText(this, "ક્લાઉડમાં હજી કોઈ ચેટ નથી.", Toast.LENGTH_SHORT).show()
                        return@runOnUiThread
                    }
                    val cTitles = Array(chatsArr.length()) { i ->
                        "☁️ " + chatsArr.getJSONObject(i).optString("title", "Cloud Chat")
                    }
                    AlertDialog.Builder(this)
                        .setTitle("☁️ Supabase Cloud Chats (${chatsArr.length()})")
                        .setItems(cTitles) { _, which ->
                            val cId = chatsArr.getJSONObject(which).optString("chat_id")
                            cloudChatId = cId
                            CloudSyncHelper.fetchCloudMessages(cId) { msgsArr ->
                                runOnUiThread {
                                    while (chatHistory.length() > 0) chatHistory.remove(0)
                                    for (m in 0 until msgsArr.length()) {
                                        val mObj = msgsArr.getJSONObject(m)
                                        chatHistory.put(JSONObject().apply {
                                            put("msg", mObj.optString("content"))
                                            put("user", mObj.optString("role") == "user")
                                        })
                                    }
                                    rebuildChatBubbles()
                                }
                            }
                        }
                        .setNegativeButton("બંધ કરો", null)
                        .show()
                }
            }
        }

        val dialog = builder.create()
        dialogHolder[0] = dialog
        dialog.show()
    }

    private fun fetchDynamicModes() {
        Thread {
            try {
                val url = URL("https://allrounder-ai-servers.onrender.com/aura/dynamic-modes")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "GET"
                conn.connectTimeout = 10000
                conn.readTimeout = 10000

                if (conn.responseCode in 200..299) {
                    val responseText = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                    val jsonObj = JSONObject(responseText)
                    val modesArr = jsonObj.optJSONArray("modes")
                    if (modesArr != null) {
                        val newNames = mutableListOf<String>()
                        for (i in 0 until modesArr.length()) {
                            val item = modesArr.getJSONObject(i)
                            val name = item.optString("name")
                            val id = item.optString("id")
                            if (name.isNotEmpty() && id.isNotEmpty()) {
                                dynamicModesMap[name] = id
                                newNames.add(name)
                            }
                        }
                        if (newNames.isNotEmpty()) {
                            runOnUiThread {
                                val currentAdapter = modeSpinner.adapter as? ArrayAdapter<String>
                                if (currentAdapter != null) {
                                    for (name in newNames) {
                                        currentAdapter.add(name)
                                    }
                                    currentAdapter.notifyDataSetChanged()
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                // Fail silently
            }
        }.start()
    }

    private fun buildUIWithSplash() {
        val frameRoot = FrameLayout(this)

        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val fixedHeaderHeight = (56 * resources.displayMetrics.density).toInt()
        headerLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 8, 16, 8)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                fixedHeaderHeight,
                0f
            )
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT,
                0f
            )
        }

        titleText = TextView(this).apply {
            text = "All-Rounder AI v6 (AURA)"
            textSize = 18.5f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        chatsBtn = makeTextIconBtn("☰ Chats") { showChatsDialog() }
        newChatBtn = makeTextIconBtn("➕ New Chat") { createNewChat() }
        toolsBtn = makeIconBtn("🛠️") { showSavedToolsDialog() }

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
                .setMessage("શું આ ચેટની હિસ્ટ્રી ડિલીટ કરવી છે?")
                .setPositiveButton("હા") { _, _ ->
                    while (chatHistory.length() > 0) chatHistory.remove(0)
                    updateCurrentSessionInStorage()
                    chatContainer.removeAllViews()
                    addBubble("નવી ચેટ શરૂ! હવે AURA Brain (Plan, 8-Agent Council, Research, Self-Heal) પણ લાઈવ છે.", false, true)
                }
                .setNegativeButton("ના", null)
                .show()
        }

        topRow.addView(titleText)
        topRow.addView(chatsBtn)
        topRow.addView(newChatBtn)
        topRow.addView(toolsBtn)
        topRow.addView(themeBtn)
        topRow.addView(memoryBtn)
        topRow.addView(clearBtn)

        headerLayout.addView(topRow)
        rootLayout.addView(headerLayout)

        val modes = mutableListOf(
            "🤖 AI Agent (Auto-Action)",
            "🧩 Mini-Tool Builder (Widgets)",
            "💬 Personal Chat",
            "🔍 Live Google Search",
            "🏛️ Top 5 AI Council (+GPT-4o)",
            "🌐 Web Summarizer (URL)",
            "🧠 AURA Plan & Simulate",
            "⚖️ AURA 8-Agent Council",
            "🔬 AURA AI Research",
            "🛠️ AURA Self-Heal (Error Fix)",
            "📜 AURA Cloud Memory",
            "💻 Dev Agent",
            "✨ Official Gemini (Web)"
        )

        modeSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, modes)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (48 * resources.displayMetrics.density).toInt()
            )
            visibility = View.VISIBLE
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    val selectedName = modes.getOrNull(position) ?: ""
                    if (selectedName == "✨ Official Gemini (Web)") {
                        scrollView.visibility = View.GONE
                        inputBar.visibility = View.GONE
                        attachmentBar.visibility = View.GONE
                        geminiWebView.visibility = View.VISIBLE
                    } else {
                        geminiWebView.visibility = View.GONE
                        scrollView.visibility = View.VISIBLE
                        inputBar.visibility = View.VISIBLE
                    }
                }

                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
        }

        rootLayout.addView(modeSpinner)

        val contentFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        scrollView = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        chatContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 12, 16, 12)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        scrollView.addView(chatContainer)
        contentFrame.addView(scrollView)

        geminiWebView = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            visibility = View.GONE
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                loadsImagesAutomatically = true
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                userAgentString = "Mozilla/5.0 (Linux; Android 10; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
            }
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(this, true)
            webViewClient = WebViewClient()
            loadUrl("https://gemini.google.com")
        }
 contentFrame.addView(geminiWebView)

        rootLayout.addView(contentFrame)

        attachmentBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(16, 8, 16, 8)
            setBackgroundColor(Color.parseColor("#E8F0FE"))
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        attachmentLabel = TextView(this).apply {
            textSize = 13.5f
            setTextColor(Color.parseColor("#1A73E8"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val removeAttachBtn = TextView(this).apply {
            text = "✖"
            textSize = 16f
            setTextColor(Color.parseColor("#D93025"))
            setPadding(16, 4, 8, 4)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener { clearAttachment() }
        }
        attachmentBar.addView(attachmentLabel)
        attachmentBar.addView(removeAttachBtn)
        rootLayout.addView(attachmentBar)

        inputBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(12, 8, 12, 12)
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        attachBtn = makeIconBtn("📎") { pickFile() }
        micBtn = makeIconBtn("🎙️") { startVoiceInput() }

        inputBox = EditText(this).apply {
            hint = "આદેશ આપો અથવા AURA ને કામ સોંપો..."
            textSize = 15.5f
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(12, 8, 12, 8)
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
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                width = 115
                height = 105
            }
        }

        inputBar.addView(attachBtn)
        inputBar.addView(micBtn)
        inputBar.addView(inputBox)
        inputBar.addView(sendBtn)
        rootLayout.addView(inputBar)

        val splashLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(if (isDarkMode) Color.parseColor("#131314") else Color.parseColor("#FFFFFF"))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        val logoView = ImageView(this).apply {
            setImageResource(R.drawable.ic_app_logo)
            layoutParams = LinearLayout.LayoutParams(240, 240)
        }
        val splashTitle = TextView(this).apply {
            text = "All-Rounder AI"
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(if (isDarkMode) Color.WHITE else Color.parseColor("#1A73E8"))
            setPadding(0, 32, 0, 8)
        }
        val splashSub = TextView(this).apply {
            text = "AURA Brain + Mini-Tool Studio v6"
            textSize = 14f
            setTextColor(Color.parseColor("#5F6368"))
        }
        splashLayout.addView(logoView)
        splashLayout.addView(splashTitle)
        splashLayout.addView(splashSub)

        frameRoot.addView(rootLayout)
        frameRoot.addView(splashLayout)
        setContentView(frameRoot)

        Handler(Looper.getMainLooper()).postDelayed({
            splashLayout.animate().alpha(0f).setDuration(450).withEndAction {
                splashLayout.visibility = View.GONE
            }.start()
        }, 1200)

        sendBtn.setOnClickListener {
            val text = inputBox.text.toString().trim()
            val selectedPos = modeSpinner.selectedItemPosition
            if (selectedPos == 10) {
                inputBox.setText("")
                addBubble("📜 AURA Cloud Memory લોડ કરો", true, true)
                sendToServer("load", 10)
            } else if (text.isNotEmpty() || selectedFileBase64 != null) {
                inputBox.setText("")
                handleUserMessage(text)
            }
        }
    }

    private fun makeIconBtn(label: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            textSize = 15.5f
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(4, 4, 4, 4)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                width = 86
                height = 86
            }
            setOnClickListener { onClick() }
        }
    }

    private fun makeTextIconBtn(label: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            textSize = 12.5f
            setTextColor(Color.parseColor("#1A73E8"))
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(6, 4, 6, 4)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                height = 86
            }
            setOnClickListener { onClick() }
        }
    }

    private fun getSavedTools(): JSONArray {
        val raw = getSharedPreferences("AllRounderPrefs", Context.MODE_PRIVATE)
            .getString("saved_mini_tools", "[]") ?: "[]"
        return JSONArray(raw)
    }

    private fun saveMiniTool(title: String, html: String) {
        val arr = getSavedTools()
        arr.put(JSONObject().apply {
            put("title", title)
            put("html", html)
        })
        getSharedPreferences("AllRounderPrefs", Context.MODE_PRIVATE)
            .edit().putString("saved_mini_tools", arr.toString()).apply()
    }

    private fun openMiniToolWebView(title: String, html: String) {
        val webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (resources.displayMetrics.heightPixels * 0.72).toInt()
            )
            loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
        }
        AlertDialog.Builder(this)
            .setTitle("🧩 $title")
            .setView(webView)
            .setPositiveButton("બંધ કરો", null)
            .show()
    }

    private fun showSavedToolsDialog() {
        val arr = getSavedTools()
        if (arr.length() == 0) {
            AlertDialog.Builder(this)
                .setTitle("🛠️ મારા Mini-Tools")
                .setMessage("હજી કોઈ ટૂલ બનાવેલું નથી.\n\nઉપરથી '🧩 Mini-Tool Builder' મોડ પસંદ કરો અને લખો: 'મારા માટે કસરત ટ્રેકર બનાવો' — તરત જ ટૂલ બનીને અહીં સેવ થઈ જશે!")
                .setPositiveButton("સમજાઈ ગયું", null)
                .show()
            return
        }

        val names = Array(arr.length()) { i -> "🧩 " + arr.getJSONObject(i).getString("title") }
        AlertDialog.Builder(this)
            .setTitle("🛠️ મારા Saved Mini-Tools (${arr.length()})")
            .setItems(names) { _, which ->
                val obj = arr.getJSONObject(which)
                openMiniToolWebView(obj.getString("title"), obj.getString("html"))
            }
            .setNeutralButton("બધા ડિલીટ કરો") { _, _ ->
                getSharedPreferences("AllRounderPrefs", Context.MODE_PRIVATE)
                    .edit().putString("saved_mini_tools", "[]").apply()
                Toast.makeText(this, "બધા Mini-Tools ડિલીટ થઈ ગયા.", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("બંધ કરો", null)
            .show()
    }

    private fun pickFile() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "application/pdf"))
            addCategory(Intent.CATEGORY_OPENABLE)
        }
        startActivityForResult(Intent.createChooser(intent, "Photo અથવા PDF પસંદ કરો"), FILE_REQ_CODE)
    }

    private fun clearAttachment() {
        selectedFileBase64 = null
        selectedFileMime = null
        selectedFileName = null
        selectedFileUri = null

        attachmentBar.visibility = View.GONE
    }

    private fun getFileName(uri: Uri): String {
        var name = "selected_file"
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && idx >= 0) name = cursor.getString(idx)
        }
        return name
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
                if (selectedFileBase64 != null) {
            val prompt = if (text.isEmpty()) "આ ફોટો/PDF ને ગુજરાતીમાં વિગતવાર સમજાવો." else text
            val imgUriStr = if (selectedFileMime?.startsWith("image") == true) selectedFileUri?.toString() else null
            val fileTag = if (imgUriStr != null) prompt else "📎 [${selectedFileName ?: "File"}]\n$prompt"
            addBubble(fileTag, true, true, imgUriStr)
            val b64 = selectedFileBase64!!
            val mime = selectedFileMime ?: "image/jpeg"
            clearAttachment()
            sendFileToServer(b64, mime, prompt)
            return
        }


        if (text.startsWith("યાદ રાખ:") || text.startsWith("યાદ રાખ :")) {
            val fact = text.substringAfter(":").trim()
            if (fact.isNotEmpty()) {
                val prefs = getSharedPreferences("AllRounderPrefs", Context.MODE_PRIVATE)
                val oldMem = prefs.getString("permanent_memory", "") ?: ""
                val newMem = if (oldMem.isEmpty()) fact else "$oldMem\n• $fact"
                prefs.edit().putString("permanent_memory", newMem).apply()
                 CloudSyncHelper.saveCloudMemory(fact) {}
                addBubble(text, true, true)
                addBubble("🧠 મેમરીમાં કાયમ માટે સેવ થઈ ગયું:\n$fact", false, true)
                return
            }
        }
        addBubble(text, true, true)
        
                if (DirectUpgradeHelper.isPushCommand(text)) {
            val loadingBubble = addBubble("🚀 1-Click Upgrade ચાલુ છે (GitHub પર કોડ મોકલી રહ્યું છું)...", false, false)
            DirectUpgradeHelper.executePush(serverUrl, text) { resultMsg ->
                runOnUiThread {
                    loadingBubble.text = resultMsg
                    scrollView.post { scrollView.fullScroll(View.FOCUS_DOWN) }
                }
            }
            return
        }

        val controlReply = PhoneControlHelper.handleCommand(this, text)
        if (controlReply != null) {
            addBubble(controlReply, false, true)
            return
        }

        val selectedPos = modeSpinner.selectedItemPosition


        val selectedName = modeSpinner.selectedItem?.toString() ?: ""
        
        if (selectedPos == 0) {
            val lowerText = text.lowercase()
            if (lowerText.contains("ખોલો") || lowerText.contains("open")) {
                val appName = lowerText.replace("ખોલો", "")
                    .replace("open", "")
                    .replace("એપ", "")
                    .replace("app", "")
                    .trim()
                openInstalledApp(appName)
                return
            }
        }

        if (selectedPos >= staticModesCount && dynamicModesMap.containsKey(selectedName)) {
            val modeId = dynamicModesMap[selectedName] ?: ""
            sendDynamicRunToServer(modeId, text)
        } else {
            sendToServer(text, selectedPos)
        }
    }

    private fun sendDynamicRunToServer(modeId: String, userMessage: String) {
        val loadingBubble = addBubble("🤖 ડાયનામિક મોડ એજન્ટ કામ કરી રહ્યો છે...", false, false)
        sendBtn.isEnabled = false

        Thread {
            try {
                val jsonBody = JSONObject().apply {
                    put("mode", modeId)
                    put("message", userMessage)
                }

                val url = URL("https://allrounder-ai-servers.onrender.com/aura/dynamic-run")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Content-Type", "application/json")
                conn.connectTimeout = 60000
                conn.readTimeout = 60000
                conn.doOutput = true

                conn.outputStream.use { os ->
                    os.write(jsonBody.toString().toByteArray(Charsets.UTF_8))
                }

                val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                val responseText = BufferedReader(InputStreamReader(stream)).use { it.readText() }
                val jsonResp = JSONObject(responseText)
                val reply = jsonResp.optString("reply", responseText)

                runOnUiThread {
                    loadingBubble.text = reply
                    chatHistory.put(JSONObject().apply {
                        put("msg", reply)
                        put("user", false)
                    })
                    updateCurrentSessionInStorage()
                    sendBtn.isEnabled = true
                    scrollView.post { scrollView.fullScroll(View.FOCUS_DOWN) }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    loadingBubble.text = "⚠️ ડાયનામિક રન એરર: ${e.message}"
                    sendBtn.isEnabled = true
                }
            }
        }.start()
    }

    private fun openInstalledApp(appName: String) {
        val lowerName = appName.lowercase().trim()
        
        val pkgMap = mapOf(
            "youtube" to "com.google.android.youtube",
            "whatsapp" to "com.whatsapp",
            "chrome" to "com.android.chrome",
            "instagram" to "com.instagram.android"
        )

        if (lowerName.contains("settings") || lowerName.contains("સેટિંગ્સ")) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS))
                addBubble("settings ખોલી રહ્યો છું...", false, true)
            } catch (e: Exception) {
                addBubble("એપ મળી નથી", false, true)
            }
            return
        }

        var pkg = pkgMap[lowerName]
        for ((key, value) in pkgMap) {
            if (lowerName.contains(key)) {
                pkg = value
                break
            }
        }

        if (pkg != null) {
            try {
                val intent = packageManager.getLaunchIntentForPackage(pkg)
                if (intent != null) {
                    startActivity(intent)
                    val displayAppName = pkgMap.entries.find { it.value == pkg }?.key?.capitalize() ?: appName
                    addBubble("$displayAppName ખોલી રહ્યો છું...", false, true)
                    return
                }
            } catch (e: Exception) {
                // Continue to search fallback
            }
        }

        try {
            val installedApps = packageManager.getInstalledApplications(0)
            for (appInfo in installedApps) {
                val label = packageManager.getApplicationLabel(appInfo).toString().lowercase()
                if (label.contains(lowerName)) {
                    val launchIntent = packageManager.getLaunchIntentForPackage(appInfo.packageName)
                    if (launchIntent != null) {
                        startActivity(launchIntent)
                        val foundLabel = packageManager.getApplicationLabel(appInfo).toString()
                        addBubble("$foundLabel ખોલી રહ્યો છું...", false, true)
                        return
                    }
                }
            }
        } catch (e: Exception) {
            // Fallback
        }

        if (lowerName.contains("youtube") || lowerName.contains("યુટ્યુબ")) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com"))
                startActivity(intent)
                addBubble("YouTube ખોલી રહ્યો છું...", false, true)
                return
            } catch (e: Exception) {
                // Fallback to app not found
            }
        }

        addBubble("એપ મળી નથી", false, true)
    }

    private fun executeAgentAction(jsonResp: JSONObject): String {
        val action = jsonResp.optString("action", "chat")
        val target = jsonResp.optString("target", "").trim()
        val extra = jsonResp.optString("extra", "").trim()
        val reply = jsonResp.optString("reply", "કામ થઈ ગયું છે.")

        return try {
            when (action) {
                "open_youtube" -> {
                    val uri = Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(target))
                    startActivity(Intent(Intent.ACTION_VIEW, uri))
                    "▶️ YouTube પર '$target' ખોલી રહ્યું છું...\n\n$reply"
                }
                "set_alarm" -> {
                    val parts = target.split(":")
                    val hour = parts.getOrNull(0)?.toIntOrNull() ?: 7
                    val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0
                    val alarmIntent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                        putExtra(AlarmClock.EXTRA_HOUR, hour)
                        putExtra(AlarmClock.EXTRA_MINUTES, minute)
                        putExtra(AlarmClock.EXTRA_MESSAGE, extra.ifEmpty { "All-Rounder AI Alarm" })
                        putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    }
                    startActivity(alarmIntent)
                    "⏰ $target નો એલાર્મ સેટ કરી રહ્યું છું...\n\n$reply"
                }
                "open_whatsapp" -> {
                    if (target.isNotEmpty() && (target.any { it.isDigit() } || target.startsWith("+"))) {
                        val uri = Uri.parse("https://api.whatsapp.com/send?phone=" + Uri.encode(target) + "&text=" + Uri.encode(extra))
                        startActivity(Intent(Intent.ACTION_VIEW, uri))
                        "💬 WhatsApp પર મેસેજ મોકલી રહ્યો છું...\n\n$reply"
                    } else {
                        openInstalledApp("whatsapp")
                        "💬 WhatsApp ખોલી રહ્યું છું...\n\n$reply"
                    }
                }
                "open_url" -> {
                    val cleanUrl = if (target.startsWith("http")) target else "https://$target"
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)))
                    "🌐 વેબસાઈટ ખોલી રહ્યું છું: $cleanUrl\n\n$reply"
                }
                "dial_number" -> {
                    startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$target")))
                    "📞 ડાયલર ખોલી રહ્યું છું: $target\n\n$reply"
                }
                "open_app" -> {
                    openInstalledApp(target)
                    "📱 '$target' એપ ખોલી રહ્યું છું...\n\n$reply"
                }
                else -> reply
            }
        } catch (e: Exception) {
            "$reply\n\n⚠️ (નોંધ: ફોનમાં આ એક્શન ખોલવામાં મુશ્કેલી આવી: ${e.message})"
        }
    }

    private fun sendFileToServer(base64Data: String, mimeType: String, prompt: String) {
        val loadingBubble = addBubble("⏳ ફાઈલ/ફોટો એનાલાઈઝ કરી રહ્યું છું...", false, false)
        sendBtn.isEnabled = false

        val memory = getSharedPreferences("AllRounderPrefs", Context.MODE_PRIVATE)
            .getString("permanent_memory", "") ?: ""

        Thread {
            try {
                val jsonBody = JSONObject().apply {
                    put("file_base64", base64Data)
                     put("image_base64", base64Data)
                    put("mime_type", mimeType)
                    put("prompt", prompt)
                    put("memory_context", memory)
                }

                val url = URL("$serverUrl/analyze-file")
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
                val finalReply = jsonResp.optString("reply", responseText)

                runOnUiThread {
                    loadingBubble.text = finalReply
                    chatHistory.put(JSONObject().apply {
                        put("msg", finalReply)
                        put("user", false)
                    })
                    updateCurrentSessionInStorage()
                    sendBtn.isEnabled = true
                    scrollView.post { scrollView.fullScroll(View.FOCUS_DOWN) }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    loadingBubble.text = "⚠️ ફાઈલ અપલોડ એરર: ${e.message}"
                    sendBtn.isEnabled = true
                }
            }
        }.start()
    }
    private fun addBubble(message: String, isUser: Boolean, save: Boolean, imageUriStr: String? = null): TextView {

        if (save) {
            chatHistory.put(JSONObject().apply {
                put("msg", message)
                put("user", isUser)
             if (!imageUriStr.isNullOrEmpty()) put("imgUri", imageUriStr)
            })
            updateCurrentSessionInStorage()
        }

        val messageIndex = chatHistory.length() - 1

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = if (isUser) Gravity.END else Gravity.START
            setPadding(0, 10, 0, 10)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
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
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bubbleBg))
                cornerRadius = 34f
            }
        }
                if (!imageUriStr.isNullOrEmpty()) {
            try {
                val imgView = ImageChatHelper.createChatImageView(this, Uri.parse(imageUriStr))
                container.addView(imgView)
            } catch (_: Exception) {}
        }

        container.addView(tv)

        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(8, 4, 0, 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        if (!isUser) {
            val copyBtn = TextView(this).apply {
                text = "📋 કોપી"
                textSize = 12.5f
                setTextColor(Color.parseColor("#1A73E8"))
                setPadding(12, 6, 24, 6)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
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
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                setOnClickListener {
                    tts.speak(tv.text.toString(), TextToSpeech.QUEUE_FLUSH, null, null)
                }
            }
            actionRow.addView(copyBtn)
            actionRow.addView(speakBtn)
        }

        val editBtn = TextView(this).apply {
            text = "✏️ Edit"
            textSize = 12.5f
            setTextColor(Color.parseColor("#1A73E8"))
            setPadding(12, 6, 20, 6)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener {
                val editInput = EditText(this@MainActivity).apply {
                    setText(tv.text.toString())
                    setPadding(30, 20, 30, 20)
                    textSize = 15f
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                }
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("✏️ મેસેજ સુધારો")
                    .setView(editInput)
                    .setPositiveButton("Save & Resend") { _, _ ->
                        val newText = editInput.text.toString().trim()
                        if (newText.isNotEmpty()) {
                            var targetIdx = -1
                            for (k in 0 until chatHistory.length()) {
                                val itemObj = chatHistory.optJSONObject(k)
                                if (itemObj != null && itemObj.optString("msg") == tv.text.toString() && itemObj.optBoolean("user", false) == isUser) {
                                    targetIdx = k
                                    break
                                }
                            }
                            if (targetIdx != -1) {
                                chatHistory.remove(targetIdx)
                            }
                            rebuildChatBubbles()
                            handleUserMessage(newText)
                        }
                    }
                    .setNegativeButton("કેન્સલ", null)
                    .show()
            }
        }

        val deleteBtn = TextView(this).apply {
            text = "🗑️ Delete"
            textSize = 12.5f
            setTextColor(Color.parseColor("#D93025"))
            setPadding(12, 6, 12, 6)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("🗑️ મેસેજ ડિલીટ કરો?")
                    .setMessage("શું તમે આ મેસેજ ચેટમાંથી ડિલીટ કરવા માંગો છો?")
                    .setPositiveButton("હા") { _, _ ->
                        var targetIdx = -1
                        for (k in 0 until chatHistory.length()) {
                            val itemObj = chatHistory.optJSONObject(k)
                            if (itemObj != null && itemObj.optString("msg") == tv.text.toString() && itemObj.optBoolean("user", false) == isUser) {
                                targetIdx = k
                                break
                            }
                        }
                        if (targetIdx != -1) {
                            chatHistory.remove(targetIdx)
                            updateCurrentSessionInStorage()
                        }
                        rebuildChatBubbles()
                        Toast.makeText(this@MainActivity, "મેસેજ ડિલીટ થઈ ગયો.", Toast.LENGTH_SHORT).show()
                    }
                    .setNegativeButton("ના", null)
                    .show()
            }
        }

        actionRow.addView(editBtn)
        actionRow.addView(deleteBtn)
        container.addView(actionRow)

        chatContainer.addView(container)
        scrollView.post { scrollView.fullScroll(View.FOCUS_DOWN) }
        return tv
    }

    private fun sendToServer(userText: String, modeIndex: Int) {
        val loadingMsg = when (modeIndex) {
            1 -> "🧩 તમારું Mini-Tool બનાવી રહ્યું છું..."
            6 -> "🧠 AURA AST Analysis અને Multi-Possibility પ્લાન બનાવી રહ્યું છે..."
            7 -> "⚖️ AURA 8-Agent Expert Council ચર્ચા કરી રહી છે..."
            8 -> "🔬 AURA AI Research ચાલુ છે..."
            9 -> "🛠️ AURA Self-Healing Engine એરરનું મૂળ કારણ શોધી રહ્યું છે..."
            10 -> "📜 Supabase Cloud Memory લોડ થઈ રહી છે..."
            11 -> "💻 Dev Agent કામ કરી રહ્યો છે..."
            else -> "🤖 એજન્ટ વિચારી રહ્યો છે..."
        }
        val loadingBubble = addBubble(loadingMsg, false, false)
        sendBtn.isEnabled = false
                if (modeIndex == 2) {
            CloudSyncHelper.sendCloudChat(cloudChatId, userText, "personal_chat") { _, newChatId, reply ->
                runOnUiThread {
                    if (!newChatId.isNullOrBlank()) cloudChatId = newChatId
                    loadingBubble.text = reply
                    chatHistory.put(JSONObject().apply {
                        put("msg", reply)
                        put("user", false)
                    })
                    updateCurrentSessionInStorage()
                    sendBtn.isEnabled = true
                    scrollView.post { scrollView.fullScroll(View.FOCUS_DOWN) }
                }
            }
            return
        }


        val memory = getSharedPreferences("AllRounderPrefs", Context.MODE_PRIVATE)
            .getString("permanent_memory", "") ?: ""

        Thread {
            try {
                val (endpoint, jsonBody) = when (modeIndex) {
                    0 -> "/agent" to JSONObject().apply {
                        put("command", userText)
                        put("memory_context", memory)
                    }
                    1 -> "/build-tool" to JSONObject().apply {
                        put("prompt", userText)
                        put("memory_context", memory)
                    }
                    3 -> "/chat" to JSONObject().apply {
                        put("message", userText)
                        put("memory_context", memory)
                        put("use_search", true)
                    }
                    4 -> "/council" to JSONObject().apply {
                        put("question", userText)
                        put("memory_context", memory)
                    }
                    5 -> "/read-web" to JSONObject().apply {
                        put("url", userText)
                    }
                    6 -> "/aura/plan" to JSONObject().apply {
                        put("command", userText)
                        put("file_path", "main.py")
                    }
                    7 -> "/aura/council" to JSONObject().apply {
                        put("task", userText)
                    }
                    8 -> "/aura/research" to JSONObject().apply {
                        put("topic", userText)
                    }
                    9 -> "/aura/heal" to JSONObject().apply {
                        put("error_log", userText)
                        put("file_path", "main.py")
                    }
                    10 -> "/aura/memory" to JSONObject()
                    11 -> "/aura/dev-agent" to JSONObject().apply {
                        put("command", userText)
                        put("repo", if (userText.contains("server", ignoreCase = true)) "AllRounder-AI-Servers" else "AllRounder-AI-Android")
                        put("file_path", "")
                    }
                    else -> "/chat" to JSONObject().apply {
                        put("message", userText)
                        put("memory_context", memory)
                        put("use_search", false)
                    }
                }

                val url = URL(serverUrl + endpoint)
                val conn = url.openConnection() as HttpURLConnection
                conn.connectTimeout = 150000
                conn.readTimeout = 150000

                if (modeIndex == 10) {
                    conn.requestMethod = "GET"
                } else {
                    conn.requestMethod = "POST"
                    conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    conn.doOutput = true
                    OutputStreamWriter(conn.outputStream).use { it.write(jsonBody.toString()) }
                }

                val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                val responseText = BufferedReader(InputStreamReader(stream)).use { it.readText() }
                val jsonResp = JSONObject(responseText)

                runOnUiThread {
                    val finalReply = when (modeIndex) {
                        0 -> executeAgentAction(jsonResp)
                        1 -> {
                            val tTitle = jsonResp.optString("title", "Mini-Tool")
                            val tHtml = jsonResp.optString("html", "")
                            if (tHtml.isNotEmpty()) {
                                saveMiniTool(tTitle, tHtml)
                                openMiniToolWebView(tTitle, tHtml)
                                "✅ Mini-Tool તૈયાર થઈને સેવ થઈ ગયું છે: '$tTitle'\n(તમે ઉપર 🛠️ બટનથી ગમે ત્યારે ઓફલાઈન ખોલી શકશો!)"
                            } else {
                                "⚠️ ટૂલ બનાવવામાં ભૂલ આવી: $responseText"
                            }
                        }
                        4 -> "👑 Master Judge નિર્ણય:\n\n" + jsonResp.optString("master_verdict", responseText)
                        5 -> "🌐 વેબસાઈટ સારાંશ:\n\n" + jsonResp.optString("summary", responseText)
                        6 -> {
                            val sim = jsonResp.optJSONObject("simulation")
                            "🧠 AURA Plan & Simulation:\n\n" + (sim?.optString("response", responseText) ?: responseText)
                        }
                        7 -> "⚖️ AURA 8-Agent Judge નિર્ણય:\n\n" + jsonResp.optString("final_verdict", responseText)
                        8 -> "🔬 AURA Research રિપોર્ટ:\n\n" + jsonResp.optString("response", responseText)
                        9 -> "🛠️ AURA Self-Heal ફિક્સ:\n\n" + jsonResp.optString("response", responseText)
                        10 -> {
                            val logs = jsonResp.optJSONArray("logs")
                            if (logs == null || logs.length() == 0) {
                                "📜 Supabase Cloud Memory ખાલી છે. પહેલાં AURA Plan કે Council ચલાવો."
                            } else {
                                val sb = StringBuilder("📜 AURA Supabase Memory (તાજેતરના ${logs.length()} લોગ્સ):\n\n")
                                for (i in 0 until logs.length()) {
                                    val item = logs.getJSONObject(i)
                                    sb.append("• [${item.optString("category").uppercase()}] ${item.optString("title")}\n")
                                    sb.append("  Model: ${item.optString("model_used")}\n\n")
                                }
                                sb.toString().trim()
                            }
                        }
                        11 -> {
                            val status = jsonResp.optString("status", "success")
                            val action = jsonResp.optString("action", "none")
                            val path = jsonResp.optString("path", "none")
                            val summary = jsonResp.optString("summary", responseText)
                            "💻 Dev Agent Response:\n\nStatus: $status\nAction: $action\nPath: $path\nSummary: $summary"
                        }
                        else -> jsonResp.optString("reply", responseText)
                    }
                    loadingBubble.text = finalReply
                    chatHistory.put(JSONObject().apply {
                        put("msg", finalReply)
                        put("user", false)
                    })
                    updateCurrentSessionInStorage()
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
            putExtra(RecognizerIntent.EXTRA_PROMPT, "ગુજરાતીમાં આદેશ આપો...")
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
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrEmpty()) inputBox.setText(spoken)
        } else if (requestCode == FILE_REQ_CODE && resultCode == Activity.RESULT_OK) {
            val uri = data?.data ?: return
            try {
                val bytes = contentResolver.openInputStream(uri)?.readBytes() ?: return
                if (bytes.size > 8 * 1024 * 1024) {
                    Toast.makeText(this, "ફાઈલ 8MB થી નાની પસંદ કરો.", Toast.LENGTH_LONG).show()
                    return
                }
                                selectedFileUri = uri
                selectedFileMime = contentResolver.getType(uri) ?: "image/jpeg"
                selectedFileBase64 = if (selectedFileMime!!.startsWith("image")) {
                    ImageChatHelper.uriToBase64(this, uri) ?: Base64.encodeToString(bytes, Base64.NO_WRAP)
                } else {
                    Base64.encodeToString(bytes, Base64.NO_WRAP)
                }

                selectedFileName = getFileName(uri)
                attachmentLabel.text = "📎 $selectedFileName"
                attachmentBar.visibility = View.VISIBLE
            } catch (e: Exception) {
                Toast.makeText(this, "ફાઈલ વાંચવામાં ભૂલ: ${e.message}", Toast.LENGTH_SHORT).show()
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
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        AlertDialog.Builder(this)
            .setTitle("🧠 Permanent Memory")
            .setView(edit)
            .setPositiveButton("સેવ કરો") { _, _ ->
                prefs.edit().putString("permanent_memory", edit.text.toString().trim()).apply()
                Toast.makeText(this, "મેમરી સેવ થઈ ગઈ!", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("☁️ AURA Cloud Memory") { _, _ ->
                addBubble("📜 AURA Cloud Memory લોડ કરો", true, true)
                sendToServer("load", 10)
            }
            .setNegativeButton("બંધ કરો", null)
            .show()
    }

    private fun loadHistory() {
        val sessions = getAllChatSessions()
        var foundMessages: JSONArray? = null
        for (i in 0 until sessions.length()) {
            val sObj = sessions.getJSONObject(i)
            if (sObj.optString("chatId") == currentChatId) {
                foundMessages = sObj.optJSONArray("messages")
                break
            }
        }

        if (foundMessages != null) {
            for (i in 0 until foundMessages.length()) {
                chatHistory.put(foundMessages.getJSONObject(i))
            }
        }

        if (chatHistory.length() == 0) {
            addBubble("નમસ્તે અલ્પેશ! All-Rounder AI v6 (AURA) તૈયાર છે. હવે તમે AURA Plan, 8-Agent Council, Research, Self-Heal અને Supabase Memory સીધા એપમાંથી વાપરી શકો છો!", false, false)
        } else {
            rebuildChatBubbles()
        }
    }

    private fun rebuildChatBubbles() {
        chatContainer.removeAllViews()
        for (i in 0 until chatHistory.length()) {
            val obj = chatHistory.getJSONObject(i)
                        val imgUri = obj.optString("imgUri", "").ifEmpty { null }
            addBubble(obj.getString("msg"), obj.getBoolean("user"), false, imgUri)

        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val res = tts.setLanguage(Locale("gu", "IN"))
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(Locale(
                    "hi",
                    "IN"
                ))
            }
        }
    }

    override fun onDestroy() {
        tts.stop()
        tts.shutdown()
        super.onDestroy()
    }
}
