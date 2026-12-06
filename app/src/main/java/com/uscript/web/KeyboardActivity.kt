package com.uscript.web

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONArray

/**
 * KeyboardActivity - كيبورد مستقل بره البانل - بتشتغل على أي صورة إنيجما
 * (OpenATV / OpenViX / Egami / أي صورة) - لأنها بتتكلم مع سيرفر U-Panel مش مع الصورة
 *
 * 4 لغات: EN-GB - EN-AU - عربي - فرنسي (AZERTY)
 * 4 محركات بحث: Google - Bing - elCinema - TDMb
 * وانت بتكتب بيظهر صف توقعات من محرك البحث اللي اخترته - دوس على التوقع يكمله على الرسيفر
 */
class KeyboardActivity : AppCompatActivity() {

    private var ip = "192.168.1.45"
    private val port = 8080
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var statusDot: View
    private lateinit var statusText: TextView
    private lateinit var startServerBtn: Button
    private lateinit var keysBox: LinearLayout
    private lateinit var predictRow: LinearLayout
    private lateinit var engineRow: LinearLayout

    // اللغة الحالية: EN-GB | EN-AU | AR | FR
    private var lang = "EN-GB"
    private var shift = false
    // محرك البحث الحالي: GOOGLE | BING | ELCINEMA | TDMB
    private var engine = "GOOGLE"
    // النص اللي اتكتب لحد دلوقتي - عشان التوقعات وعشان تكملة التوقع
    private val typedBuffer = StringBuilder()
    private var fetchRunnable: Runnable? = null

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    // زر جلوسي أسود - نفس ستايل الريموت
    private fun glossyKey(text: String, textColor: Int = Color.WHITE, onClick: () -> Unit): Button {
        return Button(this).apply {
            this.text = text
            setTextColor(textColor)
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            isAllCaps = false
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            setPadding(dp(4), dp(2), dp(4), dp(2))
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#3A3A3A"), Color.parseColor("#0A0A0A"), Color.parseColor("#000000"))
            ).apply {
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#222222"))
            }
            stateListAnimator = null
            setOnClickListener { onClick() }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ip = intent.getStringExtra("ip")?.takeIf { it.isNotEmpty() } ?: "192.168.1.45"

        val root = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#000000")) }

        // الخلفية الموحدة: أسود غالب + تمويجة هادية بالعرض
        val waveBand = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(420)).apply { gravity = Gravity.CENTER_VERTICAL }
        }
        waveBand.addView(View(this).apply {
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#00FF2E9A"), Color.parseColor("#4DFF2E9A"), Color.parseColor("#4D87CEEB"), Color.parseColor("#4D2563EB"), Color.parseColor("#002563EB"))
            )
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        })
        root.addView(waveBand)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }

        // ===== الهيدر: رجوع + Keyboard + حالة الاتصال =====
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val backBtn = glossyKey("‹") { finish() }.apply { textSize = 22f }
        val title = TextView(this).apply {
            text = "Keyboard"; textSize = 20f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        statusDot = View(this).apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(Color.parseColor("#FF4444"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply { rightMargin = dp(6) }
        }
        statusText = TextView(this).apply { text = "Connecting..."; textSize = 12f; setTextColor(Color.parseColor("#CCCCCC")) }
        header.addView(backBtn); header.addView(title); header.addView(statusDot); header.addView(statusText)
        col.addView(header)

        startServerBtn = glossyKey("Start Server") { startServer() }.apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
        }
        col.addView(startServerBtn)

        col.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f) })

        // ===== صف محركات البحث: Google - Bing - elCinema - TDMb =====
        val engineLabel = TextView(this).apply { text = "Search Engine:"; textSize = 12f; setTextColor(Color.parseColor("#AAAAAA")) }
        col.addView(engineLabel)
        engineRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
        }
        col.addView(engineRow)
        rebuildEngineRow()

        // ===== صف التوقعات: بيظهر وانت بتكتب - دوس على التوقع يكمله =====
        val predictScroll = HorizontalScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
        }
        predictRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        predictScroll.addView(predictRow)
        col.addView(predictScroll)

        // ===== صف الريموت =====
        val remoteScroll = HorizontalScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
        }
        val remoteRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        fun remoteKey(label: String, color: Int = Color.WHITE, action: () -> Unit) {
            remoteRow.addView(glossyKey(label, color) { action() }.apply {
                layoutParams = LinearLayout.LayoutParams(dp(56), dp(48)).apply { rightMargin = dp(6) }
            })
        }
        remoteKey("Menu") { sendRc("MENU") }
        remoteKey("◀") { sendRc("LEFT") }
        remoteKey("▲") { sendRc("UP") }
        remoteKey("OK") { sendRc("OK") }
        remoteKey("▼") { sendRc("DOWN") }
        remoteKey("▶") { sendRc("RIGHT") }
        remoteKey("Exit") { sendRc("EXIT") }
        remoteKey("R", Color.parseColor("#FF4444")) { sendRc("RED") }
        remoteKey("G", Color.parseColor("#44FF66")) { sendRc("GREEN") }
        remoteKey("B", Color.parseColor("#44AAFF")) { sendRc("BLUE") }
        remoteKey("Y", Color.parseColor("#FFDD00")) { sendRc("YELLOW") }
        remoteScroll.addView(remoteRow)
        col.addView(remoteScroll)

        // ===== الكيبورد نفسه =====
        keysBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(keysBox)
        rebuildKeys()

        val scroll = ScrollView(this).apply { addView(col) }
        root.addView(scroll)
        setContentView(root)

        checkServer()
    }

    // ===== صف محركات البحث - اللي اخترته بيبان بحد فوشيا =====
    private fun rebuildEngineRow() {
        engineRow.removeAllViews()
        val engines = listOf(
            "GOOGLE" to "Google",
            "BING" to "Bing",
            "ELCINEMA" to "elCinema",
            "TDMB" to "TDMb"
        )
        for ((code, label) in engines) {
            val btn = glossyKey(label) {
                engine = code
                rebuildEngineRow()
                scheduleFetch() // جيب توقعات من المحرك الجديد لنفس النص اللي اتكتب
            }.apply {
                textSize = 13f
                if (code == engine) {
                    background = android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                        intArrayOf(Color.parseColor("#3A3A3A"), Color.parseColor("#0A0A0A"), Color.parseColor("#000000"))
                    ).apply { cornerRadius = dp(16).toFloat(); setStroke(dp(2), Color.parseColor("#FF2E9A")) }
                }
                layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply { rightMargin = dp(3); leftMargin = dp(3) }
            }
            engineRow.addView(btn)
        }
    }

    // ===== بناء صفوف الكيبورد حسب اللغة والـ Shift =====
    private fun rebuildKeys() {
        keysBox.removeAllViews()
        val rows: List<List<String>> = when (lang) {
            "AR" -> listOf(
                listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج", "د"),
                listOf("ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م", "ك", "ط"),
                listOf("⇧", "ئ", "ء", "ؤ", "ر", "لا", "ى", "ة", "و", "ز", "ظ", "⌫")
            )
            "FR" -> if (!shift) listOf(
                // فرنسي AZERTY
                listOf("a", "z", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("q", "s", "d", "f", "g", "h", "j", "k", "l", "m"),
                listOf("⇧", "w", "x", "c", "v", "b", "n", "é", "è", "⌫")
            ) else listOf(
                listOf("A", "Z", "E", "R", "T", "Y", "U", "I", "O", "P"),
                listOf("Q", "S", "D", "F", "G", "H", "J", "K", "L", "M"),
                listOf("⇧", "W", "X", "C", "V", "B", "N", "ê", "à", "⌫")
            )
            else -> listOf(
                // EN-GB و EN-AU: نفس تخطيط QWERTY
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
                listOf("⇧", "z", "x", "c", "v", "b", "n", "m", "⌫")
            )
        }
        for (row in rows) {
            val rowView = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
            }
            for (key in row) {
                val isShiftKey = key == "⇧"
                val isDel = key == "⌫"
                val label = when {
                    isShiftKey -> "⇧"
                    isDel -> "⌫"
                    lang != "AR" && lang != "FR" && shift -> key.uppercase()
                    else -> key
                }
                val btn = glossyKey(label) {
                    when {
                        isShiftKey -> { shift = !shift; rebuildKeys() }
                        isDel -> {
                            if (typedBuffer.isNotEmpty()) typedBuffer.deleteCharAt(typedBuffer.length - 1)
                            sendRc("BACKSPACE")
                            scheduleFetch()
                        }
                        else -> {
                            sendText(label)
                            typedBuffer.append(label)
                            if (shift && lang != "AR") { shift = false; rebuildKeys() }
                            scheduleFetch()
                        }
                    }
                }.apply {
                    textSize = if (shift && lang != "AR") 21f else 17f
                    if (isShiftKey && shift) {
                        background = android.graphics.drawable.GradientDrawable(
                            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                            intArrayOf(Color.parseColor("#3A3A3A"), Color.parseColor("#0A0A0A"), Color.parseColor("#000000"))
                        ).apply { cornerRadius = dp(16).toFloat(); setStroke(dp(2), Color.parseColor("#FF2E9A")) }
                    }
                    layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(3); leftMargin = dp(3) }
                }
                rowView.addView(btn)
            }
            keysBox.addView(rowView)
        }
        // الصف الأخير: تبديل اللغة + رموز + مسافة + Enter
        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        val langBtn = glossyKey(lang) {
            // EN-GB -> EN-AU -> عربي -> فرنسي -> EN-GB
            lang = when (lang) { "EN-GB" -> "EN-AU"; "EN-AU" -> "AR"; "AR" -> "FR"; else -> "EN-GB" }
            shift = false
            rebuildKeys()
        }.apply {
            textSize = 13f
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(3) }
        }
        val symBtn = glossyKey("?123") {
            // الرموز موجودة في كل لغة - هنا بنبدل لصف الرموز
            showSymbolRows()
        }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(3); leftMargin = dp(3) } }
        val spaceBtn = glossyKey("Space") {
            sendText(" ")
            typedBuffer.append(" ")
            scheduleFetch()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 2f).apply { rightMargin = dp(3); leftMargin = dp(3) }
        }
        val enterBtn = glossyKey("⏎") {
            sendRc("ENTER")
            typedBuffer.clear()
            showPredictions(emptyList())
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { leftMargin = dp(3) }
        }
        bottomRow.addView(langBtn); bottomRow.addView(symBtn); bottomRow.addView(spaceBtn); bottomRow.addView(enterBtn)
        keysBox.addView(bottomRow)
    }

    // صف الرموز - بيحل محل صفوف الحروف مؤقتاً، وزرار ABC بيرجع للحروف
    private fun showSymbolRows() {
        keysBox.removeAllViews()
        val rows = listOf(
            listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
            listOf("-", "/", ":", ";", "(", ")", "$", "&", "@", "\""),
            listOf(".", ",", "?", "!", "'", "+", "=", "%", "_", "⌫")
        )
        for (row in rows) {
            val rowView = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
            }
            for (key in row) {
                val btn = glossyKey(key) {
                    if (key == "⌫") {
                        if (typedBuffer.isNotEmpty()) typedBuffer.deleteCharAt(typedBuffer.length - 1)
                        sendRc("BACKSPACE")
                    } else {
                        sendText(key)
                        typedBuffer.append(key)
                    }
                    scheduleFetch()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(3); leftMargin = dp(3) }
                }
                rowView.addView(btn)
            }
            keysBox.addView(rowView)
        }
        val backRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        val abcBtn = glossyKey("ABC") { rebuildKeys() }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(3) }
        }
        val spaceBtn = glossyKey("Space") {
            sendText(" ")
            typedBuffer.append(" ")
            scheduleFetch()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 2f).apply { rightMargin = dp(3); leftMargin = dp(3) }
        }
        val enterBtn = glossyKey("⏎") {
            sendRc("ENTER")
            typedBuffer.clear()
            showPredictions(emptyList())
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { leftMargin = dp(3) }
        }
        backRow.addView(abcBtn); backRow.addView(spaceBtn); backRow.addView(enterBtn)
        keysBox.addView(backRow)
    }

    // ===== التوقعات: بعد 300ms من آخر حرف - لو النص أقل من حرفين متجيبش =====
    private fun scheduleFetch() {
        fetchRunnable?.let { handler.removeCallbacks(it) }
        val q = typedBuffer.toString().trim()
        if (q.length < 2) { showPredictions(emptyList()); return }
        val r = Runnable { fetchSuggestions(q) }
        fetchRunnable = r
        handler.postDelayed(r, 300)
    }

    // جيب توقعات من محرك البحث اللي اخترته
    private fun fetchSuggestions(query: String) {
        Thread {
            val list = try {
                when (engine) {
                    "BING" -> fetchJsonSuggestions("https://api.bing.com/osjson.aspx?query=" + URLEncoder.encode(query, "UTF-8"))
                    "ELCINEMA" -> fetchElcinemaSuggestions(query)
                    "TDMB" -> fetchTdmbSuggestions(query)
                    else -> fetchJsonSuggestions("https://suggestqueries.google.com/complete/search?client=firefox&hl=en&q=" + URLEncoder.encode(query, "UTF-8"))
                }
            } catch (e: Exception) { emptyList() }
            handler.post { showPredictions(list) }
        }.start()
    }

    // Google و Bing: بيرجعوا JSON على شكل [النص، [توقعات]]
    private fun fetchJsonSuggestions(url: String): List<String> {
        val body = httpGet(url) ?: return emptyList()
        val arr = JSONArray(body)
        if (arr.length() < 2) return emptyList()
        val sug = arr.getJSONArray(1)
        val out = ArrayList<String>()
        for (i in 0 until minOf(sug.length(), 8)) {
            val s = sug.optString(i)
            if (s.isNotEmpty()) out.add(s)
        }
        return out
    }

    // elCinema: مفيش API رسمي للتوقعات - بنجيب صفحة البحث وناخد عناوين النتايج
    private fun fetchElcinemaSuggestions(query: String): List<String> {
        val body = httpGet("https://www.elcinema.com/search/?q=" + URLEncoder.encode(query, "UTF-8")) ?: return emptyList()
        return parseTitles(body, query)
    }

    // TDMb: مفيش API رسمي للتوقعات - بنجيب صفحة البحث وناخد عناوين النتايج
    private fun fetchTdmbSuggestions(query: String): List<String> {
        val body = httpGet("https://tdmb.to/search?q=" + URLEncoder.encode(query, "UTF-8")) ?: return emptyList()
        return parseTitles(body, query)
    }

    // طلّع عناوين من روابط صفحة البحث - فلتر على اللي ليه علاقة بالنص
    private fun parseTitles(html: String, query: String): List<String> {
        val out = ArrayList<String>()
        val seen = HashSet<String>()
        val re = Regex("<a[^>]+>([^<]{2,60})</a>")
        for (m in re.findAll(html)) {
            val t = m.groupValues[1].trim()
                .replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'")
            if (t.length < 2 || t.length > 60) continue
            if (!t.contains(query, ignoreCase = true) && !query.contains(t, ignoreCase = true)) continue
            if (seen.add(t)) out.add(t)
            if (out.size >= 8) break
        }
        return out
    }

    private fun httpGet(url: String): String? {
        return try {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 2500; c.readTimeout = 2500; c.requestMethod = "GET"
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) U-Panel")
            if (c.responseCode !in 200..299) return null
            c.inputStream.bufferedReader().use { it.readText().take(100000) }
        } catch (e: Exception) { null }
    }

    // ===== عرض التوقعات - دوس على التوقع يكمل الكلمة على الرسيفر =====
    private fun showPredictions(list: List<String>) {
        predictRow.removeAllViews()
        if (list.isEmpty()) return
        for (s in list) {
            val chip = glossyKey(s) { applyPrediction(s) }.apply {
                textSize = 13f
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(44)).apply { rightMargin = dp(6) }
                setPadding(dp(14), dp(2), dp(14), dp(2))
            }
            predictRow.addView(chip)
        }
    }

    // دوس على التوقع: لو بيكمل النص اللي اتكتب بنبعت الباقي بس - لو غيره بنبعته كله
    private fun applyPrediction(suggestion: String) {
        val typed = typedBuffer.toString()
        if (suggestion.startsWith(typed, ignoreCase = true) && suggestion.length > typed.length) {
            val rest = suggestion.substring(typed.length)
            sendText(rest)
            typedBuffer.append(rest)
        } else {
            sendText(suggestion)
            typedBuffer.clear()
            typedBuffer.append(suggestion)
        }
        showPredictions(emptyList())
        scheduleFetch()
    }

    // ===== إرسال حرف للرسيفر =====
    private fun sendText(text: String) {
        Thread {
            try {
                val enc = URLEncoder.encode(text, "UTF-8")
                val c = URL("http://$ip:$port/key?text=$enc").openConnection() as HttpURLConnection
                c.connectTimeout = 2000; c.readTimeout = 2000; c.requestMethod = "GET"
                c.responseCode
                c.disconnect()
            } catch (e: Exception) { handler.post { statusText.text = "Disconnected" } }
        }.start()
    }

    // ===== إرسال أمر ريموت للرسيفر =====
    private fun sendRc(code: String) {
        Thread {
            try {
                val c = URL("http://$ip:$port/rc?key=$code").openConnection() as HttpURLConnection
                c.connectTimeout = 2000; c.readTimeout = 2000; c.requestMethod = "GET"
                c.responseCode
                c.disconnect()
            } catch (e: Exception) { handler.post { statusText.text = "Disconnected" } }
        }.start()
    }

    private fun checkServer() {
        statusText.text = "Connecting..."
        Thread {
            val up = isUPanelOn()
            handler.post {
                if (up) {
                    statusDot.background = android.graphics.drawable.GradientDrawable().apply {
                        shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(Color.parseColor("#22FF88"))
                    }
                    statusText.text = "Connected $ip"
                    startServerBtn.visibility = View.GONE
                } else {
                    statusDot.background = android.graphics.drawable.GradientDrawable().apply {
                        shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(Color.parseColor("#FF4444"))
                    }
                    statusText.text = "Server Off"
                    startServerBtn.visibility = View.VISIBLE
                }
            }
        }.start()
    }

    private fun isUPanelOn(): Boolean {
        return try {
            val c = URL("http://$ip:$port").openConnection() as HttpURLConnection
            c.connectTimeout = 1500; c.readTimeout = 1500; c.instanceFollowRedirects = true
            if (c.responseCode !in 200..499) return false
            val body = try { c.inputStream.bufferedReader().use { it.readText().take(8192) } } catch (e: Exception) { "" }
            body.contains("U-Panel", true) || body.contains("U-Script", true) || body.contains("U Panel", true) || body.contains("upanel", true)
        } catch (e: Exception) { false }
    }

    private fun startServer() {
        statusText.text = "Starting Server..."
        startServerBtn.visibility = View.GONE
        Thread {
            val pw = getSharedPreferences("uscript_prefs", MODE_PRIVATE).getString("root_pw", "root") ?: "root"
            val (ok, err) = ScriptInstaller.restartServer(this, ip, pw)
            handler.post {
                if (!ok) {
                    Toast.makeText(this, err, Toast.LENGTH_LONG).show()
                    statusText.text = "Server Off"
                    startServerBtn.visibility = View.VISIBLE
                    return@post
                }
                Thread {
                    for (t in 0 until 40) { if (isUPanelOn()) break; Thread.sleep(150) }
                    handler.post { checkServer() }
                }.start()
            }
        }.start()
    }
}
