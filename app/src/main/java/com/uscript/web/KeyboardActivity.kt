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
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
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
 * توزيع الشاشة بالأوزان - المجموع 3:
 *  البانر 0.3 + مربع الكتابة 0.7 + الزراير الإضافية 0.7
 *  + الكيبورد 1.0 = تلت الشاشة بالظبط + اللوجو 0.3 تحته
 *  من غير ScrollView - الشاشة كلها بتبان مرة واحدة
 *
 * 4 لغات: EN-GB - EN-AU - عربي - فرنسي (AZERTY)
 * Caps Lock (ثابت) + Shift (حرف واحد) - زرارين منفصلين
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
    private lateinit var typedTextView: TextView

    // محاولة تشغيل السيرفر أوتوماتيك مرة واحدة لما الشاشة تتفتح (V5)
    private var autoStartTried = false
    // محاولة تانية بعد 4 ثواني لو الأولى فشلت (ممكن السيرفر لسه بيقوم)
    private var autoRetryTried = false
    // لو /key رجّع 404: السيرفر اللي على الرسيفر قديم ومفيهوش الكتابة - ريستارت مرة واحدة بس
    private var keyRestartTried = false

    // اللغة: EN-GB | EN-AU | AR | FR
    private var lang = "EN-GB"
    private var shift = false
    private var capsLock = false
    // وضع الكيبورد: LETTERS | SYMBOLS | EMOJI
    private var mode = "LETTERS"
    private var symPage = 1
    // محرك البحث: GOOGLE | BING | ELCINEMA | TDMB
    private var engine = "GOOGLE"
    // النص اللي اتكتب - بيظهر في مربع الكتابة وبيتبعت للرسيفر
    private val typedBuffer = StringBuilder()
    private var fetchRunnable: Runnable? = null

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    // زر جلوسي أسود - نفس ستايل الريموت
    private fun glossyKey(text: CharSequence, textColor: Int = Color.WHITE, onClick: () -> Unit): Button {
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
            background = glossyBg()
            stateListAnimator = null
            setOnClickListener { onClick() }
        }
    }

    private fun glossyBg(): android.graphics.drawable.GradientDrawable {
        return android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#3A3A3A"), Color.parseColor("#0A0A0A"), Color.parseColor("#000000"))
        ).apply {
            cornerRadius = dp(16).toFloat()
            setStroke(dp(1), Color.parseColor("#222222"))
        }
    }

    // زرار شغال (Caps / Shift / المحرك المختار) - بيبان بحد فوشيا
    private fun activeBg(): android.graphics.drawable.GradientDrawable {
        return android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#3A3A3A"), Color.parseColor("#0A0A0A"), Color.parseColor("#000000"))
        ).apply {
            cornerRadius = dp(16).toFloat()
            setStroke(dp(2), Color.parseColor("#FF2E9A"))
        }
    }

    // زرار مميز بحد ملوّن خفيف (CAPS فوشيا - Shift أزرق - Enter أخضر - مسح أحمر...)
    private fun tintedBg(border: Int): android.graphics.drawable.GradientDrawable {
        return android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#3A3A3A"), Color.parseColor("#0A0A0A"), Color.parseColor("#000000"))
        ).apply {
            cornerRadius = dp(16).toFloat()
            setStroke(dp(2), border)
        }
    }

    private fun specialKey(text: String, border: Int, onClick: () -> Unit): Button {
        return glossyKey(text, border) { onClick() }.apply { background = tintedBg(border) }
    }

    // لوجو محرك البحث بألوانه الحقيقية (من غير صور)
    private fun engineLogo(code: String): SpannableString {
        val text = when (code) { "BING" -> "bing"; "ELCINEMA" -> "elCinema"; "TDMB" -> "TDMb"; else -> "Google" }
        val s = SpannableString(text)
        val colors: List<Int> = when (code) {
            // Google: أزرق - أحمر - أصفر - أزرق - أخضر - أحمر
            "GOOGLE" -> listOf(0xFF4285F4.toInt(), 0xFFEA4335.toInt(), 0xFFFBBC05.toInt(), 0xFF4285F4.toInt(), 0xFF34A853.toInt(), 0xFFEA4335.toInt())
            "BING" -> listOf(0xFF00A4EF.toInt(), 0xFF00A4EF.toInt(), 0xFF00A4EF.toInt(), 0xFF00A4EF.toInt())
            "ELCINEMA" -> listOf(0xFFFF6A00.toInt(), 0xFFFF6A00.toInt(), 0xFFFF6A00.toInt(), 0xFFFF6A00.toInt(), 0xFFFF6A00.toInt(), 0xFFFF6A00.toInt(), 0xFFFF6A00.toInt(), 0xFFFF6A00.toInt())
            else -> listOf(0xFFFFFFFF.toInt(), 0xFF4CC9F0.toInt(), 0xFFFF2E9A.toInt(), 0xFFFFDD00.toInt())
        }
        for (i in text.indices) {
            s.setSpan(ForegroundColorSpan(colors[i % colors.size]), i, i + 1, SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return s
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // الـ IP: اللي جاي من الشاشة اللي فاتت الأول، ولو مجاش يتجاب من المحفوظ عند التطبيق
        // عشان لو التطبيق واصل للرسيفر الكيبورد يوصل لنفس الـ IP مش الافتراضي
        val prefs = getSharedPreferences("uscript_prefs", MODE_PRIVATE)
        ip = intent.getStringExtra("ip")?.takeIf { it.isNotEmpty() }
            ?: prefs.getString("ip", null)?.takeIf { it.isNotEmpty() }
            ?: prefs.getString("last_ip", null)?.takeIf { it.isNotEmpty() }
            ?: prefs.getString("device_ip", null)?.takeIf { it.isNotEmpty() }
            ?: prefs.getString("receiver_ip", null)?.takeIf { it.isNotEmpty() }
            ?: "192.168.1.45"

        // الخلفية: أسود سادة - من غير تمويجة
        val root = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#000000")) }

        // توزيع الشاشة بالأوزان - المجموع 3: الكيبورد وزن 1 = تلت الشاشة بالظبط
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            weightSum = 3f
        }

        // ===== 1) البانر: رجوع + Keyboard + حالة الاتصال - وزن 0.3 =====
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.3f)
        }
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

        // ===== 2) مربع الكتابة: اللي بتكتبه بيظهر هنا + زرار مسح - وزن 0.7 =====
        val typedBox = FrameLayout(this).apply {
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#22FFFFFF"), Color.parseColor("#08FFFFFF"))
            ).apply {
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#44FFFFFF"))
            }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.7f).apply {
                topMargin = dp(8); bottomMargin = dp(8)
            }
        }
        val typedRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(18), dp(10), dp(18))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        typedTextView = TextView(this).apply {
            text = "اكتب هنا..."; textSize = 22f; setTextColor(Color.parseColor("#888888"))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setSingleLine(false)
        }
        val clearBtn = glossyKey("✕") { clearTyped() }.apply {
            textSize = 18f
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
        }
        typedRow.addView(typedTextView); typedRow.addView(clearBtn)
        typedBox.addView(typedRow)
        col.addView(typedBox)

        // ===== المستطيل الزجاجي الدارك: زراير إضافية فوق (محركات + توقعات) - وزن 0.5 (صغّر) =====
        // زجاجي دارك زي كارت الاختيارات: تدرج أبيض بهتان + حد أبيض بهتان
        val buttonsGlass = FrameLayout(this).apply {
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#22FFFFFF"), Color.parseColor("#08FFFFFF"))
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.parseColor("#44FFFFFF"))
            }
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.5f).apply {
                bottomMargin = dp(8)
            }
        }
        // زراير المستطيل اللي فوق هتتضاف جوه buttonsCol مش جوه col
        val buttonsCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        buttonsGlass.addView(buttonsCol)
        col.addView(buttonsGlass)

        // ===== 3) محركات البحث: Google - Bing - elCinema - TDMb =====
        val engineLabel = TextView(this).apply { text = "Search Engine:"; textSize = 12f; setTextColor(Color.parseColor("#AAAAAA")) }
        buttonsCol.addView(engineLabel)
        engineRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(4) }
        }
        buttonsCol.addView(engineRow)
        rebuildEngineRow()

        // ===== 4) صف التوقعات: بيظهر وانت بتكتب =====
        val predictScroll = HorizontalScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(4) }
        }
        predictRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        predictScroll.addView(predictRow)
        buttonsCol.addView(predictScroll)

        // الريموت اتنقل جوه مربع الكيبورد (صفين فوق بعض) - شوف buildRemoteRows() تحت

        // ===== 6) الكيبورد - خلفية باهتة رمادي بنفسجي تكسر الأسود - وزن 1.2 (كبّر) =====
        val keysGlass = FrameLayout(this).apply {
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#2A2438"), Color.parseColor("#14111F"))
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.parseColor("#44FFFFFF"))
            }
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.2f).apply {
                bottomMargin = dp(8)
            }
        }
        keysBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        keysGlass.addView(keysBox)
        col.addView(keysGlass)
        rebuildKeys()

        // ===== 7) لوجو Enigma2 تحت الكيبورد - 95dp - نفس اللوجو في باقي الشاشات - وزن 0.3 =====
        val logoBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.3f)
        }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.enigma2_logo)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(95), dp(95)).apply { gravity = Gravity.CENTER }
        }
        logoBox.addView(logo)
        col.addView(logoBox)

        // من غير ScrollView: الشاشة كلها متوزعة بالأوزان وبتتبان مرة واحدة
        root.addView(col)
        setContentView(root)

        checkServer()
    }

    // ===== مربع الكتابة: حدّث النص اللي ظاهر =====
    private fun refreshTypedBox() {
        if (typedBuffer.isEmpty()) {
            typedTextView.text = "اكتب هنا..."
            typedTextView.setTextColor(Color.parseColor("#888888"))
        } else {
            typedTextView.text = typedBuffer.toString() + "▍"
            typedTextView.setTextColor(Color.WHITE)
        }
    }

    // زرار المسح ✕: بيمسح من الرسيفر كمان (باك سبيس بعدد الحروف) ومن المربع
    private fun clearTyped() {
        val n = typedBuffer.length
        if (n == 0) return
        Thread {
            for (i in 0 until n) {
                try {
                    val c = URL("http://$ip:$port/rc?key=BACKSPACE").openConnection() as HttpURLConnection
                    c.connectTimeout = 2000; c.readTimeout = 2000; c.requestMethod = "GET"
                    c.responseCode; c.disconnect()
                    Thread.sleep(30)
                } catch (e: Exception) { }
            }
        }.start()
        typedBuffer.clear()
        refreshTypedBox()
        showPredictions(emptyList())
    }

    // مسح حرف واحد - من المربع ومن الرسيفر
    private fun deleteOne() {
        if (typedBuffer.isNotEmpty()) typedBuffer.deleteCharAt(typedBuffer.length - 1)
        sendRc("BACKSPACE")
        refreshTypedBox()
        scheduleFetch()
    }

    // إرسال حرف - للمربع وللرسيفر
    private fun typeChar(ch: String) {
        sendText(ch)
        typedBuffer.append(ch)
        refreshTypedBox()
        scheduleFetch()
    }

    // ===== صف محركات البحث =====
    private fun rebuildEngineRow() {
        engineRow.removeAllViews()
        val engines = listOf("GOOGLE" to "Google", "BING" to "Bing", "ELCINEMA" to "elCinema", "TDMB" to "TDMb")
        for ((code, label) in engines) {
            val btn = glossyKey(engineLogo(code)) {
                engine = code
                rebuildEngineRow()
                scheduleFetch()
            }.apply {
                textSize = 15f
                if (code == engine) background = activeBg()
                layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply { rightMargin = dp(3); leftMargin = dp(3) }
            }
            engineRow.addView(btn)
        }
    }

    // ===== بناء الكيبورد حسب الوضع =====
    // أول صفين في مربع الكيبورد هما زراير الريموت (فوق بعض) وبعدهم الحروف
    private fun rebuildKeys() {
        keysBox.removeAllViews()
        keysBox.addView(remoteKeysRow(listOf(
            Triple("Menu", Color.WHITE, "MENU"),
            Triple("◀", Color.parseColor("#8FBFFF"), "LEFT"),
            Triple("▲", Color.parseColor("#8FBFFF"), "UP"),
            Triple("▼", Color.parseColor("#8FBFFF"), "DOWN"),
            Triple("▶", Color.parseColor("#8FBFFF"), "RIGHT"),
            Triple("OK", Color.parseColor("#FFDD55"), "OK")
        )))
        keysBox.addView(remoteKeysRow(listOf(
            Triple("Exit", Color.parseColor("#FF9999"), "EXIT"),
            Triple("R", Color.parseColor("#FF4444"), "RED"),
            Triple("G", Color.parseColor("#44FF66"), "GREEN"),
            Triple("B", Color.parseColor("#44AAFF"), "BLUE"),
            Triple("Y", Color.parseColor("#FFDD00"), "YELLOW")
        )))
        when (mode) {
            "EMOJI" -> buildEmojiKeys()
            "SYMBOLS" -> buildSymbolKeys()
            else -> buildLetterKeys()
        }
    }

    // صف زراير ريموت جوه الكيبورد - أصغر من صف الحروف (وزن 0.7) + لمسة ألوان
    private fun remoteKeysRow(items: List<Triple<String, Int, String>>): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.7f).apply { bottomMargin = dp(3) }
        }
        for ((label, textColor, code) in items) {
            val border = when (code) {
                "MENU" -> Color.parseColor("#888888")
                "OK" -> Color.parseColor("#FFDD55")
                "EXIT" -> Color.parseColor("#FF6666")
                "UP", "DOWN", "LEFT", "RIGHT" -> Color.parseColor("#5B9BFF")
                else -> textColor
            }
            val btn = glossyKey(label, textColor) { sendRc(code) }.apply {
                background = tintedBg(border)
                textSize = 15f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                    rightMargin = dp(3); leftMargin = dp(3)
                }
            }
            row.addView(btn)
        }
        return row
    }

    // الصف بيمدّد زرايره عشان تملا ارتفاعه
    private fun stretchRow(row: LinearLayout) {
        for (i in 0 until row.childCount) {
            val lp = row.getChildAt(i).layoutParams as LinearLayout.LayoutParams
            lp.height = LinearLayout.LayoutParams.MATCH_PARENT
        }
    }

    // ----- صف زراير: توزيع متساوي بمسافات صغيرة بين الصفوف - الصف بيتمدد ويملا التلت -----
    private fun keyRow(keys: List<View>): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply { bottomMargin = dp(3) }
        }
        for (k in keys) row.addView(k)
        stretchRow(row)
        return row
    }

    private fun letterBtn(label: String, onPress: () -> Unit): Button {
        return glossyKey(label) { onPress() }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(3); leftMargin = dp(3) }
        }
    }

    // ----- حروف: 3 صفوف + صف تحكم -----
    private fun buildLetterKeys() {
        val upper = capsLock || shift
        val rows: List<List<String>> = when (lang) {
            "AR" -> listOf(
                listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج", "د"),
                listOf("ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م", "ك", "ط"),
                listOf("ئ", "ء", "ؤ", "ر", "لا", "ى", "ة", "و", "ز", "ظ")
            )
            "FR" -> if (!upper) listOf(
                // فرنسي AZERTY
                listOf("a", "z", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("q", "s", "d", "f", "g", "h", "j", "k", "l", "m"),
                listOf("w", "x", "c", "v", "b", "n", "é", "è", "ç", "à")
            ) else listOf(
                listOf("A", "Z", "E", "R", "T", "Y", "U", "I", "O", "P"),
                listOf("Q", "S", "D", "F", "G", "H", "J", "K", "L", "M"),
                listOf("W", "X", "C", "V", "B", "N", "É", "È", "Ç", "À")
            )
            else -> if (!upper) listOf(
                // EN-GB و EN-AU: QWERTY
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
                listOf("z", "x", "c", "v", "b", "n", "m")
            ) else listOf(
                listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P"),
                listOf("A", "S", "D", "F", "G", "H", "J", "K", "L"),
                listOf("Z", "X", "C", "V", "B", "N", "M")
            )
        }
        for (row in rows) {
            val views = row.map { ch ->
                letterBtn(ch) {
                    typeChar(ch)
                    if (shift && !capsLock) { shift = false; rebuildKeys() }
                }
            }
            keysBox.addView(keyRow(views))
        }
        keysBox.addView(controlRow())
    }

    // ----- صف التحكم: لغة + كابس + شيفت + رموز + إيموجي + مسافة + مسح + Enter - بيتمدد زي باقي الصفوف -----
    private fun controlRow(): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        // اللغة: EN-GB -> EN-AU -> عربي -> فرنسي - حد أصفر
        val langBtn = specialKey(lang, Color.parseColor("#FFDD00")) {
            lang = when (lang) { "EN-GB" -> "EN-AU"; "EN-AU" -> "AR"; "AR" -> "FR"; else -> "EN-GB" }
            shift = false
            rebuildKeys()
        }.apply {
            textSize = 12f
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(3) }
        }
        // Caps Lock - ثابت لحد ما تدوسه تاني - حد فوشيا
        val capsBtn = specialKey("CAPS", Color.parseColor("#FF7AC0")) {
            capsLock = !capsLock
            shift = false
            rebuildKeys()
        }.apply {
            textSize = 12f
            if (capsLock) background = activeBg()
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(3); leftMargin = dp(3) }
        }
        // Shift - حرف واحد بس ويرجع لوحده - حد أزرق
        val shiftBtn = specialKey("⇧", Color.parseColor("#44AAFF")) {
            shift = !shift
            rebuildKeys()
        }.apply {
            if (shift) background = activeBg()
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(3); leftMargin = dp(3) }
        }
        // رموز - حد بنفسجي
        val symBtn = specialKey("?123", Color.parseColor("#AA88FF")) { mode = "SYMBOLS"; symPage = 1; rebuildKeys() }.apply {
            textSize = 13f
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(3); leftMargin = dp(3) }
        }
        // إيموجي - عشان الفيس من الرسيفر
        val emojiBtn = glossyKey("😀") { mode = "EMOJI"; rebuildKeys() }.apply {
            textSize = 20f
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(3); leftMargin = dp(3) }
        }
        // مسافة - حد رمادي مزرق
        val spaceBtn = specialKey("Space", Color.parseColor("#7788AA")) { typeChar(" ") }.apply {
            textSize = 13f
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 2f).apply { rightMargin = dp(3); leftMargin = dp(3) }
        }
        // مسح حرف - حد أحمر
        val delBtn = specialKey("⌫", Color.parseColor("#FF6666")) { deleteOne() }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(3); leftMargin = dp(3) }
        }
        // Enter - حد أخضر
        val enterBtn = specialKey("⏎", Color.parseColor("#44FF88")) {
            sendRc("ENTER")
            typedBuffer.clear()
            refreshTypedBox()
            showPredictions(emptyList())
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { leftMargin = dp(3) }
        }
        row.addView(langBtn); row.addView(capsBtn); row.addView(shiftBtn); row.addView(symBtn)
        row.addView(emojiBtn); row.addView(spaceBtn); row.addView(delBtn); row.addView(enterBtn)
        stretchRow(row)
        return row
    }

    // ----- رموز: صفحتين -----
    private fun buildSymbolKeys() {
        val rows: List<List<String>> = if (symPage == 1) listOf(
            listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
            listOf("-", "/", ":", ";", "(", ")", "$", "&", "@", "\""),
            listOf(".", ",", "?", "!", "'", "+", "=", "%", "_", "⌫")
        ) else listOf(
            listOf("~", "`", "|", "\\", "{", "}", "[", "]", "<", ">"),
            listOf("^", "#", "€", "£", "¥", "¢", "§", "°", "±", "×"),
            listOf("÷", "•", "…", "←", "→", "↑", "↓", "★", "☆", "⌫")
        )
        for (row in rows) {
            val views = row.map { ch ->
                letterBtn(ch) { if (ch == "⌫") deleteOne() else typeChar(ch) }
            }
            keysBox.addView(keyRow(views))
        }
        // صف تحكم الرموز: رجوع حروف + قلب الصفحة + مسافة + مسح + Enter
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val abcBtn = specialKey("ABC", Color.parseColor("#AA88FF")) { mode = "LETTERS"; rebuildKeys() }.apply {
            textSize = 13f
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(3) }
        }
        val pageBtn = specialKey(if (symPage == 1) "2/2" else "1/2", Color.parseColor("#AA88FF")) {
            symPage = if (symPage == 1) 2 else 1
            rebuildKeys()
        }.apply {
            textSize = 13f
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(3); leftMargin = dp(3) }
        }
        val emojiBtn = glossyKey("😀") { mode = "EMOJI"; rebuildKeys() }.apply {
            textSize = 20f
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(3); leftMargin = dp(3) }
        }
        val spaceBtn = specialKey("Space", Color.parseColor("#7788AA")) { typeChar(" ") }.apply {
            textSize = 13f
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 2f).apply { rightMargin = dp(3); leftMargin = dp(3) }
        }
        val delBtn = specialKey("⌫", Color.parseColor("#FF6666")) { deleteOne() }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(3); leftMargin = dp(3) }
        }
        val enterBtn = specialKey("⏎", Color.parseColor("#44FF88")) {
            sendRc("ENTER")
            typedBuffer.clear()
            refreshTypedBox()
            showPredictions(emptyList())
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { leftMargin = dp(3) }
        }
        row.addView(abcBtn); row.addView(pageBtn); row.addView(emojiBtn)
        row.addView(spaceBtn); row.addView(delBtn); row.addView(enterBtn)
        stretchRow(row)
        keysBox.addView(row)
    }

    // ----- إيموجي: عشان الفيس من الرسيفر -----
    private fun buildEmojiKeys() {
        val emojis = listOf(
            listOf("😀", "😁", "😂", "🤣", "😊", "😍", "😘", "😎"),
            listOf("😭", "😡", "👍", "👎", "🙏", "🔥", "❤️", "💔"),
            listOf("💯", "🎉", "⚽", "🏆", "🎬", "🎵", "📺", "🎮"),
            listOf("😴", "🤔", "😇", "🥰", "😜", "🤯", "😈", "👏")
        )
        for (row in emojis) {
            val views = row.map { e ->
                letterBtn(e) { typeChar(e) }.apply { textSize = 22f }
            }
            keysBox.addView(keyRow(views))
        }
        // صف تحكم الإيموجي: رجوع حروف + رموز + مسافة + مسح + Enter
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val abcBtn = specialKey("ABC", Color.parseColor("#AA88FF")) { mode = "LETTERS"; rebuildKeys() }.apply {
            textSize = 13f
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(3) }
        }
        val symBtn = specialKey("?123", Color.parseColor("#AA88FF")) { mode = "SYMBOLS"; symPage = 1; rebuildKeys() }.apply {
            textSize = 13f
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(3); leftMargin = dp(3) }
        }
        val spaceBtn = specialKey("Space", Color.parseColor("#7788AA")) { typeChar(" ") }.apply {
            textSize = 13f
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 2f).apply { rightMargin = dp(3); leftMargin = dp(3) }
        }
        val delBtn = specialKey("⌫", Color.parseColor("#FF6666")) { deleteOne() }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(3); leftMargin = dp(3) }
        }
        val enterBtn = specialKey("⏎", Color.parseColor("#44FF88")) {
            sendRc("ENTER")
            typedBuffer.clear()
            refreshTypedBox()
            showPredictions(emptyList())
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { leftMargin = dp(3) }
        }
        row.addView(abcBtn); row.addView(symBtn); row.addView(spaceBtn); row.addView(delBtn); row.addView(enterBtn)
        stretchRow(row)
        keysBox.addView(row)
    }

    // ===== التوقعات =====
    private fun scheduleFetch() {
        fetchRunnable?.let { handler.removeCallbacks(it) }
        val q = typedBuffer.toString().trim()
        if (q.length < 2) { showPredictions(emptyList()); return }
        val r = Runnable { fetchSuggestions(q) }
        fetchRunnable = r
        handler.postDelayed(r, 300)
    }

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

    private fun fetchElcinemaSuggestions(query: String): List<String> {
        val body = httpGet("https://www.elcinema.com/search/?q=" + URLEncoder.encode(query, "UTF-8")) ?: return emptyList()
        return parseTitles(body, query)
    }

    private fun fetchTdmbSuggestions(query: String): List<String> {
        val body = httpGet("https://tdmb.to/search?q=" + URLEncoder.encode(query, "UTF-8")) ?: return emptyList()
        return parseTitles(body, query)
    }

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
        refreshTypedBox()
        showPredictions(emptyList())
        scheduleFetch()
    }

    // ===== إرسال للرسيفر =====
    private fun sendText(text: String) {
        Thread {
            try {
                val enc = URLEncoder.encode(text, "UTF-8")
                val c = URL("http://$ip:$port/key?text=$enc").openConnection() as HttpURLConnection
                c.connectTimeout = 2000; c.readTimeout = 2000; c.requestMethod = "GET"
                val code = c.responseCode
                c.disconnect()
                // 404 معناه السيرفر اللي شغال على الرسيفر قديم ومفيهوش مسار /key
                // فالكتابة مش هتوصل أبدًا - اعمل ريستارت مرة واحدة عشان يزرع السيرفر الجديد
                if (code == 404 && !keyRestartTried) {
                    keyRestartTried = true
                    handler.post {
                        statusText.text = "Old server - restarting..."
                        startServer()
                    }
                }
            } catch (e: Exception) { handler.post { statusText.text = "Disconnected" } }
        }.start()
    }

    private fun sendRc(code: String) {
        Thread {
            try {
                val c = URL("http://$ip:$port/rc?key=$code").openConnection() as HttpURLConnection
                c.connectTimeout = 2000; c.readTimeout = 2000; c.requestMethod = "GET"
                c.responseCode
                c.disconnect()
            } catch (e: Exception) {
                handler.post {
                    statusText.text = "Disconnected"
                    // حاول تفحص الاتصال تاني لوحده (هيشغّل السيرفر لو لسه مشتغلش)
                    checkServer()
                }
            }
        }.start()
    }

    private fun checkServer() {
        // اعرض الـ IP اللي بنحاول عليه - عشان تقارنه بالـ IP اللي شغال في المتصفح
        statusText.text = "Connecting... $ip"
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
                    statusText.text = "Server Off ($ip)"
                    startServerBtn.visibility = View.VISIBLE
                    // أول مرة السيرفر يطلع واقف: حاول تشغّله أوتوماتيك بدل ما تستنى الزرار
                    if (!autoStartTried) {
                        autoStartTried = true
                        statusText.text = "Starting Server..."
                        startServer()
                    }
                }
            }
        }.start()
    }

    private fun isUPanelOn(): Boolean {
        return try {
            val c = URL("http://$ip:$port").openConnection() as HttpURLConnection
            c.connectTimeout = 1500; c.readTimeout = 1500; c.instanceFollowRedirects = true
            val code = c.responseCode
            c.disconnect()
            // أي رد من بورت 8080 معناه السيرفر شغال - قبل كده كان بيشترط كلمة U-Panel في الصفحة
            // فكان بيقول Server Off غلط حتى والسيرفر شغال
            code in 200..499
        } catch (e: Exception) { false }
    }

    private fun startServer() {
        statusText.text = "Starting Server..."
        startServerBtn.visibility = View.GONE
        Thread {
            // الباسورد: جرّب كل المفاتيح اللي ممكن التطبيق يكون حافظ بيها باسورد الروت
            // عشان لو المفتاح مختلف كان بيدخل باسورد غلط و SSH بيفشل من غير ما نعرف
            val pwPrefs = getSharedPreferences("uscript_prefs", MODE_PRIVATE)
            val pw = pwPrefs.getString("root_pw", null)?.takeIf { it.isNotEmpty() }
                ?: pwPrefs.getString("password", null)?.takeIf { it.isNotEmpty() }
                ?: pwPrefs.getString("pass", null)?.takeIf { it.isNotEmpty() }
                ?: pwPrefs.getString("ssh_pw", null)?.takeIf { it.isNotEmpty() }
                ?: pwPrefs.getString("root_password", null)?.takeIf { it.isNotEmpty() }
                ?: "root"
            val (ok, err) = ScriptInstaller.restartServer(this, ip, pw)
            handler.post {
                if (!ok) {
                    Toast.makeText(this, err, Toast.LENGTH_LONG).show()
                    // سبب الفشل يفضل ظاهر في الشاشة بدل "Server Off" بس - صوّره وابعتها
                    statusText.text = "Server Off: ${err.take(40)} | $ip"
                    startServerBtn.visibility = View.VISIBLE
                    // محاولة تانية بعد 4 ثواني (ممكن السيرفر كان لسه بيقوم)
                    if (!autoRetryTried) {
                        autoRetryTried = true
                        handler.postDelayed({ startServer() }, 4000)
                    }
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
