package com.uscript.web

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

// شاشة Enigma UI: اختيار واحد بيضم الكيبورد والريموت
// من الرئيسية بتدوس Enigma UI -> تيجي هنا -> تختار كيبورد أو ريموت
class EnigmaUIActivity : AppCompatActivity() {

    private var ip = "192.168.1.45"

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    // زرار زجاجي أسود لامع - نفس ستايل باقي التطبيق
    private fun glassBtn(label: String, onClick: () -> Unit): FrameLayout {
        val btn = TextView(this).apply {
            text = label
            textSize = 20f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            isAllCaps = true
            setPadding(dp(16), dp(22), dp(16), dp(22))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        }
        val wrap = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#3A3A3A"), Color.parseColor("#000000"))).apply {
                cornerRadius = dp(28).toFloat()
                setStroke(dp(1), Color.parseColor("#66FFFFFF"))
            }
            setPadding(dp(2), dp(2), dp(2), dp(2))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10); bottomMargin = dp(10)
            }
            setOnClickListener { onClick() }
        }
        wrap.addView(btn)
        return wrap
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // الـ IP: اللي جاي من الشاشة اللي فاتت الأول، ولو مجاش يتجاب من المحفوظ
        val prefs = getSharedPreferences("uscript_prefs", MODE_PRIVATE)
        ip = intent.getStringExtra("ip")?.takeIf { it.isNotEmpty() }
            ?: prefs.getString("ip", null)?.takeIf { it.isNotEmpty() }
            ?: prefs.getString("last_ip", null)?.takeIf { it.isNotEmpty() }
            ?: prefs.getString("device_ip", null)?.takeIf { it.isNotEmpty() }
            ?: prefs.getString("receiver_ip", null)?.takeIf { it.isNotEmpty() }
            ?: "192.168.1.45"

        // الخلفية: أسود سادة - من غير تمويجة
        val root = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#000000")) }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(20), dp(20), dp(20))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }

        // العنوان
        col.addView(TextView(this).apply {
            text = "Enigma UI"
            textSize = 28f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(0, dp(20), 0, dp(30))
        })

        // الكيبورد
        col.addView(glassBtn("⌨️  Keyboard") {
            val i = Intent(this, KeyboardActivity::class.java); i.putExtra("ip", ip); startActivity(i)
        })
        // الريموت
        col.addView(glassBtn("🎮  Remote") {
            val i = Intent(this, RemoteActivity::class.java); i.putExtra("ip", ip); startActivity(i)
        })

        // الـ IP اللي هيتوصل عليه - عشان تتأكد انه نفس IP الرسيفر
        col.addView(TextView(this).apply {
            text = ip
            textSize = 14f
            setTextColor(Color.parseColor("#88FFFFFF"))
            gravity = Gravity.CENTER
            setPadding(0, dp(30), 0, 0)
        })

        root.addView(col)
        setContentView(root)
    }
}
