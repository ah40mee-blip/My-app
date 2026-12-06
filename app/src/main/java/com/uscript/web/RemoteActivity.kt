package com.uscript.web

import android.app.AlertDialog
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.net.HttpURLConnection
import java.net.URL

/**
 * RemoteActivity - ريموت مستقل لوحده زي البانل بالظبط
 *
 * - كل زراير الريموت (أرقام - تنقل - ألوان - صوت - قنوات - ميديا)
 * - زرار 📷 لقطة + شاشة صغيرة بتعرض اللقطة اللي اتلقطت
 * - دوس على الصورة الصغيرة تفتح كبيرة
 * - للـ 4K: بنطلب الصورة 720p من الرسيفر نفسه (r=720)
 *   فمش بتيجي صورة 4K كاملة وتتقّل التطبيق
 *
 * التشغيل من أي شاشة:
 *   startActivity(Intent(this, RemoteActivity::class.java).putExtra("ip", ip))
 *
 * وفي AndroidManifest.xml:
 *   <activity android:name=".RemoteActivity" android:exported="false" />
 */
class RemoteActivity : AppCompatActivity() {

    private var ip = "192.168.1.45"
    private val port = 8080
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var statusDot: View
    private lateinit var statusText: TextView
    private lateinit var startServerBtn: Button
    private lateinit var shotView: ImageView
    private var lastShot: android.graphics.Bitmap? = null

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    // زرار جلوسي أسود - نفس ستايل الكيبورد والبانل
    private fun glossyKey(text: CharSequence, textColor: Int = Color.WHITE, onClick: () -> Unit): Button {
        return Button(this).apply {
            this.text = text
            setTextColor(textColor)
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            isAllCaps = false
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#3A3A3A"), Color.parseColor("#0A0A0A"), Color.parseColor("#000000"))
            ).apply {
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#222222"))
            }
            setOnClickListener { onClick() }
        }
    }

    // زرار مميز بحد ملوّن خفيف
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ip = intent.getStringExtra("ip")?.takeIf { it.isNotEmpty() } ?: "192.168.1.45"

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        setContentView(root)

        // ===== الهيدر: رجوع + Remote + الحالة =====
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val backBtn = glossyKey("◀") { finish() }.apply {
            textSize = 18f
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
        }
        val title = TextView(this).apply {
            text = "Remote Control"
            textSize = 20f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = dp(8)
            }
        }
        statusDot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { rightMargin = dp(6) }
        }
        statusText = TextView(this).apply {
            text = "Connecting..."
            textSize = 12f
            setTextColor(Color.parseColor("#AAAAAA"))
        }
        header.addView(backBtn); header.addView(title); header.addView(statusDot); header.addView(statusText)
        root.addView(header)

        // ===== زرار تشغيل السيرفر (بيظهر لو السيرفر واقف) =====
        startServerBtn = glossyKey("Start Server") { startServer() }.apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48)).apply {
                topMargin = dp(8); bottomMargin = dp(4)
            }
        }
        root.addView(startServerBtn)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(col)
        root.addView(scroll)

        // ===== شاشة اللقطة الصغيرة + زرار 📷 =====
        val shotCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#1A1A1A"), Color.parseColor("#0A0A0A"))
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.parseColor("#44FFFFFF"))
            }
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8); bottomMargin = dp(8)
            }
        }
        shotView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.parseColor("#111111"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(190))
            setOnClickListener { showShotFull() }
        }
        val shotRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            }
        }
        val shotBtn = specialKey("📷 لقطة الشاشة", Color.parseColor("#44FF88")) { takeScreenshot() }.apply {
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply { rightMargin = dp(6) }
        }
        val shotHint = TextView(this).apply {
            text = "دوس 📷 للقطة • دوس على الصورة للتكبير"
            textSize = 11f
            setTextColor(Color.parseColor("#888888"))
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        shotRow.addView(shotBtn); shotRow.addView(shotHint)
        shotCard.addView(shotView); shotCard.addView(shotRow)
        col.addView(shotCard)

        // ===== صف الباور والكتم =====
        col.addView(remoteRow(listOf(
            Triple("⏻ Power", Color.parseColor("#FF6666"), Color.parseColor("#FF4444")),
            Triple("🔇 كتم", Color.WHITE, Color.parseColor("#888888"))
        ), "POWER", "MUTE"))

        // ===== الأرقام 1-9 + 0 =====
        col.addView(remoteRow(listOf(
            Triple("1", Color.WHITE, Color.parseColor("#555555")),
            Triple("2", Color.WHITE, Color.parseColor("#555555")),
            Triple("3", Color.WHITE, Color.parseColor("#555555"))
        ), "1", "2", "3"))
        col.addView(remoteRow(listOf(
            Triple("4", Color.WHITE, Color.parseColor("#555555")),
            Triple("5", Color.WHITE, Color.parseColor("#555555")),
            Triple("6", Color.WHITE, Color.parseColor("#555555"))
        ), "4", "5", "6"))
        col.addView(remoteRow(listOf(
            Triple("7", Color.WHITE, Color.parseColor("#555555")),
            Triple("8", Color.WHITE, Color.parseColor("#555555")),
            Triple("9", Color.WHITE, Color.parseColor("#555555"))
        ), "7", "8", "9"))
        col.addView(remoteRow(listOf(
            Triple("0", Color.WHITE, Color.parseColor("#555555")),
            Triple("INFO", Color.parseColor("#8FBFFF"), Color.parseColor("#5B9BFF")),
            Triple("EPG", Color.parseColor("#8FBFFF"), Color.parseColor("#5B9BFF"))
        ), "0", "INFO", "EPG"))

        // ===== التنقل: Menu / أسهم / OK / Exit =====
        col.addView(remoteRow(listOf(
            Triple("Menu", Color.WHITE, Color.parseColor("#888888")),
            Triple("▲", Color.parseColor("#8FBFFF"), Color.parseColor("#5B9BFF")),
            Triple("Exit", Color.parseColor("#FF9999"), Color.parseColor("#FF6666"))
        ), "MENU", "UP", "EXIT"))
        col.addView(remoteRow(listOf(
            Triple("◀", Color.parseColor("#8FBFFF"), Color.parseColor("#5B9BFF")),
            Triple("OK", Color.parseColor("#FFDD55"), Color.parseColor("#FFDD55")),
            Triple("▶", Color.parseColor("#8FBFFF"), Color.parseColor("#5B9BFF"))
        ), "LEFT", "OK", "RIGHT"))
        col.addView(remoteRow(listOf(
            Triple("Back", Color.WHITE, Color.parseColor("#888888")),
            Triple("▼", Color.parseColor("#8FBFFF"), Color.parseColor("#5B9BFF")),
            Triple("Help", Color.parseColor("#8FBFFF"), Color.parseColor("#5B9BFF"))
        ), "BACK", "DOWN", "HELP"))

        // ===== الألوان =====
        col.addView(remoteRow(listOf(
            Triple("R", Color.parseColor("#FF4444"), Color.parseColor("#FF4444")),
            Triple("G", Color.parseColor("#44FF66"), Color.parseColor("#44FF66")),
            Triple("B", Color.parseColor("#44AAFF"), Color.parseColor("#44AAFF")),
            Triple("Y", Color.parseColor("#FFDD00"), Color.parseColor("#FFDD00"))
        ), "RED", "GREEN", "BLUE", "YELLOW"))

        // ===== صوت وقنوات =====
        col.addView(remoteRow(listOf(
            Triple("Vol +", Color.WHITE, Color.parseColor("#555555")),
            Triple("Ch +", Color.WHITE, Color.parseColor("#555555"))
        ), "VOLUMEUP", "CHANNELUP"))
        col.addView(remoteRow(listOf(
            Triple("Vol −", Color.WHITE, Color.parseColor("#555555")),
            Triple("Ch −", Color.WHITE, Color.parseColor("#555555"))
        ), "VOLUMEDOWN", "CHANNELDOWN"))

        // ===== ميديا ووظايف =====
        col.addView(remoteRow(listOf(
            Triple("⏮", Color.WHITE, Color.parseColor("#555555")),
            Triple("▶ ⏸", Color.parseColor("#FFDD55"), Color.parseColor("#FFDD55")),
            Triple("⏹", Color.parseColor("#FF6666"), Color.parseColor("#FF6666")),
            Triple("⏭", Color.WHITE, Color.parseColor("#555555"))
        ), "PREVIOUS", "PLAYPAUSE", "STOP", "NEXT"))
        col.addView(remoteRow(listOf(
            Triple("● تسجيل", Color.parseColor("#FF6666"), Color.parseColor("#FF4444")),
            Triple("Audio", Color.parseColor("#8FBFFF"), Color.parseColor("#5B9BFF")),
            Triple("ترجمة", Color.parseColor("#8FBFFF"), Color.parseColor("#5B9BFF")),
            Triple("Text", Color.parseColor("#8FBFFF"), Color.parseColor("#5B9BFF"))
        ), "RECORD", "AUDIO", "SUBTITLE", "TEXT"))

        // ===== لوجو Enigma2 تحت =====
        val logo = TextView(this).apply {
            text = "Enigma2"
            textSize = 22f
            setTextColor(Color.parseColor("#888888"))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12); bottomMargin = dp(8)
            }
        }
        root.addView(logo)

        checkServer()
    }

    // صف زراير ريموت - كل زرار بيبعت كود الـ RC بتاعه
    private fun remoteRow(keys: List<Triple<String, Int, Int>>, vararg codes: String): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(3); bottomMargin = dp(3)
            }
        }
        for (i in keys.indices) {
            val (label, textColor, border) = keys[i]
            val code = codes.getOrNull(i) ?: label
            val btn = glossyKey(label, textColor) { sendRc(code) }.apply {
                background = tintedBg(border)
                layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply {
                    rightMargin = dp(3); leftMargin = dp(3)
                }
            }
            row.addView(btn)
        }
        return row
    }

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

    // ===== لقطة الشاشة زي البانل بالظبط =====
    // من WebIF بتاع الرسيفر (بورت 80) - r=720: الرسيفر بيصغّر الصورة لـ 720p
    // فبتشتغل على الـ 4K من غير ما تيجي صورة 4K كاملة وتتقّل التطبيق
    private fun takeScreenshot() {
        Toast.makeText(this, "جارٍ التقاط صورة الشاشة...", Toast.LENGTH_SHORT).show()
        Thread {
            try {
                val c = URL("http://$ip/web/grab?format=jpg&mode=all&r=720").openConnection() as HttpURLConnection
                c.connectTimeout = 8000; c.readTimeout = 15000; c.requestMethod = "GET"
                val bmp = BitmapFactory.decodeStream(c.inputStream)
                c.disconnect()
                handler.post {
                    if (bmp != null) {
                        lastShot = bmp
                        shotView.setImageBitmap(bmp)
                        Toast.makeText(this, "تم التقاط صورة الشاشة ✅", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this, "الرسيفر مرجعش صورة - اتأكد إن WebIF شغال", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                handler.post { Toast.makeText(this, "فشل التقاط الصورة: ${e.message}", Toast.LENGTH_LONG).show() }
            }
        }.start()
    }

    // دوس على الصورة الصغيرة تفتح كبيرة
    private fun showShotFull() {
        val bmp = lastShot ?: run {
            Toast.makeText(this, "دوس 📷 الأول عشان تلقط صورة", Toast.LENGTH_SHORT).show()
            return
        }
        val full = ImageView(this).apply {
            setImageBitmap(bmp)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.BLACK)
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        AlertDialog.Builder(this)
            .setView(full)
            .setPositiveButton("إغلاق", null)
            .setNeutralButton("📷 لقطة جديدة") { _, _ -> takeScreenshot() }
            .show()
    }

    private fun isUPanelOn(): Boolean {
        return try {
            val c = URL("http://$ip:$port/").openConnection() as HttpURLConnection
            c.connectTimeout = 1500; c.readTimeout = 1500; c.requestMethod = "GET"
            val ok = c.responseCode == 200
            c.disconnect()
            ok
        } catch (e: Exception) { false }
    }

    private fun checkServer() {
        statusText.text = "Connecting..."
        Thread {
            val up = isUPanelOn()
            handler.post {
                if (up) {
                    statusDot.background = android.graphics.drawable.GradientDrawable().apply {
                        shape = android.graphics.drawable.GradientDrawable.OVAL
                        setColor(Color.parseColor("#22FF88"))
                    }
                    statusText.text = "Connected $ip"
                    statusText.setTextColor(Color.parseColor("#22FF88"))
                    startServerBtn.visibility = View.GONE
                } else {
                    statusDot.background = android.graphics.drawable.GradientDrawable().apply {
                        shape = android.graphics.drawable.GradientDrawable.OVAL
                        setColor(Color.parseColor("#FF4444"))
                    }
                    statusText.text = "Disconnected"
                    statusText.setTextColor(Color.parseColor("#FF4444"))
                    startServerBtn.visibility = View.VISIBLE
                }
            }
        }.start()
    }

    private fun startServer() {
        startServerBtn.visibility = View.GONE
        Thread {
            val pw = getSharedPreferences("uscript_prefs", MODE_PRIVATE).getString("root_pw", "root") ?: "root"
            val (ok, err) = ScriptInstaller.restartServer(this, ip, pw)
            handler.post {
                if (!ok) {
                    Toast.makeText(this, "فشل تشغيل السيرفر: $err", Toast.LENGTH_LONG).show()
                    startServerBtn.visibility = View.VISIBLE
                }
            }
            for (t in 0 until 40) { if (isUPanelOn()) break; Thread.sleep(150) }
            handler.post { checkServer() }
        }.start()
    }
}
