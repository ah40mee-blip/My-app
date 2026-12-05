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

/**
 * KeyboardActivity - كيبورد مستقل بره البانل خالص، زي الفايل مانجر والترمينال
 * بتتفتح من شاشة الاختيارات - بتتصل بالرسيفر مباشرة على IP:8080
 * كل حرف بيتبعت لسيرفر U-Panel اللي على الرسيفر - من غير صفحة ويب ولا WebView
 * لو السيرفر مش شغال - الكيبورد بتشغّله لوحدها بـ ScriptInstaller.restartServer - من غير ريستارت للرسيفر
 */
class KeyboardActivity : AppCompatActivity() {

    private var ip = "192.168.1.45"
    private val port = 8080
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var statusDot: View
    private lateinit var statusText: TextView
    private lateinit var startServerBtn: Button
    private lateinit var keysBox: LinearLayout

    private var mode = "EN" // EN | AR | SYM
    private var shift = false

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    // زر جلوسي أسود - نفس ستايل زراير الريموت: كبسولة لماعة - حواف سوداء - ظل أسود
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

        // الخلفية الموحدة: أسود غالب + تمويجة هادية بالعرض (فوشيا × لبني × أزرق)
        val waveBand = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(420)).apply { gravity = Gravity.CENTER_VERTICAL }
        }
        val waveColors = View(this).apply {
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#00FF2E9A"), Color.parseColor("#4DFF2E9A"), Color.parseColor("#4D87CEEB"), Color.parseColor("#4D2563EB"), Color.parseColor("#002563EB"))
            )
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        waveBand.addView(waveColors)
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

        // ===== زرار تشغيل السيرفر - بيظهر بس لو السيرفر مش شغال =====
        startServerBtn = glossyKey("Start Server") { startServer() }.apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
        }
        col.addView(startServerBtn)

        // مسافة مرنة تدفع الكيبورد لتحت - الريموت والكيبورد تحت في الشاشة
        col.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f) })

        // ===== صف الريموت: Menu + أسهم + OK + Exit + الألوان =====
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

    // ===== بناء صفوف الكيبورد حسب اللغة والـ Shift =====
    private fun rebuildKeys() {
        keysBox.removeAllViews()
        val rows: List<List<String>> = when (mode) {
            "AR" -> listOf(
                listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج", "د"),
                listOf("ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م", "ك", "ط"),
                listOf("⇧", "ئ", "ء", "ؤ", "ر", "لا", "ى", "ة", "و", "ز", "ظ", "⌫")
            )
            "SYM" -> listOf(
                listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
                listOf("-", "/", ":", ";", "(", ")", "$", "&", "@", "\""),
                listOf("⇧", ".", ",", "?", "!", "'", "+", "=", "%", "_", "⌫")
            )
            else -> listOf(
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
                    mode == "EN" && shift -> key.uppercase()
                    else -> key
                }
                val btn = glossyKey(label) {
                    when {
                        isShiftKey -> { shift = !shift; rebuildKeys() }
                        isDel -> sendRc("BACKSPACE")
                        else -> {
                            sendText(label)
                            if (shift && mode == "EN") { shift = false; rebuildKeys() }
                        }
                    }
                }.apply {
                    // Shift بيكبّر الحروف - لو Shift شغال الحروف أكبر
                    textSize = if (shift && mode == "EN") 21f else 17f
                    // زرار Shift الشغال بيبان بحد فوشيا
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
        // الصف الأخير: تبديل اللغة + مسافة + Enter
        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        val langLabel = when (mode) { "AR" -> "EN"; "SYM" -> "ABC"; else -> "عربي" }
        val langBtn = glossyKey(langLabel) {
            mode = when (mode) { "AR" -> "EN"; "SYM" -> "EN"; else -> "AR" }
            shift = false
            rebuildKeys()
        }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(3) } }
        val symBtn = glossyKey(if (mode == "SYM") "ABC" else "?123") {
            mode = if (mode == "SYM") "EN" else "SYM"
            shift = false
            rebuildKeys()
        }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { rightMargin = dp(3); leftMargin = dp(3) } }
        val spaceBtn = glossyKey("Space") { sendText(" ") }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 2f).apply { rightMargin = dp(3); leftMargin = dp(3) }
        }
        val enterBtn = glossyKey("⏎") { sendRc("ENTER") }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { leftMargin = dp(3) }
        }
        bottomRow.addView(langBtn); bottomRow.addView(symBtn); bottomRow.addView(spaceBtn); bottomRow.addView(enterBtn)
        keysBox.addView(bottomRow)
    }

    // ===== إرسال حرف للرسيفر: HTTP لسيرفر U-Panel - من غير صفحة ويب =====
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

    // ===== فحص السيرفر: الصفحة نفسها لازم تقول U-Panel - مش أي صفحة بترد 200 =====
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

    // ===== تشغيل السيرفر لو مش شغال - نفس منطق Enter U-Panel - من غير ريستارت للرسيفر =====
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
