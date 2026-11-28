// U-Panel Control Ur Enigma - الشاشات الجديدة بالكامل
// 1) Splash: لوجو U + دايرتين + بيضاوي + By Eng Ahmed Abdel Moaty تحت خالص
// 2) بحث عن الجهاز: قايمة زجاجية + تعليم زجاجي لامع + Connect + 3 زراير
// 3) Enter U-Panel: يزرع السكريبت + يشغله + يشغل سيرفر الويب + Connecting بار جلوسي اسود + Fade In لوجو + Enjoy + دخول البانل
package com.uscript.web

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.wifi.WifiManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.animation.AlphaAnimation
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import java.net.InetSocketAddress
import java.net.Socket

class MainActivity : AppCompatActivity() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var root: FrameLayout
    private lateinit var splashView: View
    private lateinit var searchView: LinearLayout
    private lateinit var connectingView: LinearLayout
    private lateinit var enjoyView: LinearLayout
    private lateinit var webView: WebView
    private lateinit var btnSearch: Button
    private lateinit var resultsBox: LinearLayout
    private lateinit var resultsScroll: ScrollView
    private lateinit var btnConnect: Button
    private lateinit var threeBtns: LinearLayout
    private lateinit var connectingText: TextView
    private lateinit var barFill: View
    private lateinit var logoForFade: LinearLayout
    private var selectedIp: String? = null
    private var selectedCard: LinearLayout? = null
    private var ip = ""
    private var barAnim: android.animation.ValueAnimator? = null
    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun glassBox(): GradientDrawable = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#3A3A3A"), Color.parseColor("#111111"), Color.parseColor("#000000"))).apply { cornerRadius = dp(18).toFloat(); setStroke(dp(1), Color.parseColor("#E8E8E8")) }
    private fun glassSelected(): GradientDrawable = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#6A6A6A"), Color.parseColor("#2A2A2A"), Color.parseColor("#000000"))).apply { cornerRadius = dp(18).toFloat(); setStroke(dp(3), Color.parseColor("#FFFFFF")) }
    private fun glassBtn(text: String, onClick: () -> Unit): Button = Button(this).apply {
        this.text = text; textSize = 16f; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        background = glassBox(); setPadding(dp(12), dp(16), dp(12), dp(16))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8); bottomMargin = dp(8) }
        setOnClickListener { onClick() }
    }
    // اللوجو: دايرتين رفيعين + بيضاوي رمادي + U مضيء - زي السكرين بالظبط
    private fun logoView(big: Boolean = true): LinearLayout {
        val size = if (big) dp(220) else dp(160)
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        val circleOuter = FrameLayout(this).apply { layoutParams = LinearLayout.LayoutParams(size, size) }
        val ring1 = View(this).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setStroke(dp(1), Color.parseColor("#555555")); setColor(Color.TRANSPARENT) }; layoutParams = FrameLayout.LayoutParams(size, size) }
        val ring2 = View(this).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setStroke(dp(1), Color.parseColor("#333333")); setColor(Color.TRANSPARENT) }; layoutParams = FrameLayout.LayoutParams(size - dp(24), size - dp(24)).apply { gravity = Gravity.CENTER } }
        val oval = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#6A6A6A"), Color.parseColor("#222222"), Color.parseColor("#000000"))).apply { shape = GradientDrawable.OVAL; setStroke(dp(1), Color.parseColor("#999999")) }; layoutParams = FrameLayout.LayoutParams(size - dp(70), (size - dp(70)) * 2 / 3).apply { gravity = Gravity.CENTER } }
        val u = TextView(this).apply { text = "U"; textSize = if (big) 90f else 64f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT) }
        circleOuter.addView(ring1); circleOuter.addView(ring2); circleOuter.addView(oval); circleOuter.addView(u)
        wrap.addView(circleOuter)
        val t1 = TextView(this).apply { text = "U-Panel"; textSize = if (big) 42f else 32f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; setPadding(0, dp(16), 0, 0) }
        val t2 = TextView(this).apply { text = "Control Ur Enigma"; textSize = if (big) 18f else 15f; setTextColor(Color.parseColor("#BBBBBB")); gravity = Gravity.CENTER }
        wrap.addView(t1); wrap.addView(t2)
        return wrap
    }
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#050505")) }
        // ===== 1) Splash: أول شاشة =====
        splashView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setBackgroundColor(Color.parseColor("#050505")); setPadding(dp(16), dp(16), dp(16), dp(16)) }.also { splash ->
            val center = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f) }
            center.addView(logoView(true)); splash.addView(center)
            val credit = TextView(this).apply { text = "By Eng Ahmed Abdel Moaty"; textSize = 15f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; background = glassBox(); setPadding(dp(12), dp(14), dp(12), dp(14)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT) }
            splash.addView(credit)
        }
        // ===== 2) شاشة البحث =====
        searchView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setBackgroundColor(Color.parseColor("#050505")); setPadding(dp(16), dp(16), dp(16), dp(16)); visibility = View.GONE }.also { sv ->
            sv.addView(logoView(false))
            btnSearch = glassBtn("🔍  بحث عن الجهاز") { startSearch() }
            sv.addView(btnSearch)
            // قايمة النتايج الزجاجية
            resultsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), dp(10), dp(10), dp(10)) }
            resultsScroll = ScrollView(this).apply { addView(resultsBox); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = dp(10) }; visibility = View.GONE }
            // القايمة نفسها في مربع زجاجي
            val resultsOuter = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = glassBox(); setPadding(dp(4), dp(4), dp(4), dp(4)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = dp(10) }; visibility = View.GONE }
            resultsOuter.addView(resultsScroll)
            sv.addView(resultsOuter)
            // زراير النتايج تتحط جوه resultsOuter عن طريق tag
            resultsOuter.tag = "resultsOuter"
            btnConnect = glassBtn("Connect to Enigma 2 device") { onConnectPressed() }.apply { visibility = View.GONE }
            sv.addView(btnConnect)
            threeBtns = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
            val b1 = glassBtn("Enter U-Panel") { onEnterPanel() }
            val b2 = glassBtn("Share Files with Ur Device") { openFileManager() }
            val b3 = glassBtn("Enter Terminal") { openTerminal() }
            threeBtns.addView(b1); threeBtns.addView(b2); threeBtns.addView(b3)
            sv.addView(threeBtns)
        }
        // ===== 3) شاشة Connecting: مستطيل زجاجي + connecting واضح + بار جلوسي اسود لامع =====
        connectingView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setBackgroundColor(Color.parseColor("#050505")); visibility = View.GONE }.also { cv ->
            val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; background = glassBox(); setPadding(dp(20), dp(20), dp(20), dp(20)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(20); rightMargin = dp(20) } }
            connectingText = TextView(this).apply { text = "connecting"; textSize = 24f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD }
            val barBg = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#222222")); setStroke(dp(1), Color.parseColor("#555555")) }; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(26)).apply { topMargin = dp(16) } }
            barFill = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#7A7A7A"), Color.parseColor("#2A2A2A"), Color.parseColor("#000000"))).apply { cornerRadius = dp(12).toFloat(); setStroke(dp(1), Color.parseColor("#FFFFFF")) }; layoutParams = LinearLayout.LayoutParams(dp(40), LinearLayout.LayoutParams.MATCH_PARENT) }
            barBg.addView(barFill)
            box.addView(connectingText); box.addView(barBg)
            cv.addView(box)
        }
        // ===== 4) Enjoy: لوجو Fade In وبعدين مربع زجاجي كبير =====
        enjoyView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setBackgroundColor(Color.parseColor("#050505")); visibility = View.GONE }.also { ev ->
            logoForFade = logoView(true)
            ev.addView(logoForFade)
        }
        // ===== WebView البانل =====
        webView = WebView(this).apply { visibility = View.GONE; settings.javaScriptEnabled = true; settings.domStorageEnabled = true; webViewClient = WebViewClient() }
        root.addView(splashView); root.addView(searchView); root.addView(connectingView); root.addView(enjoyView); root.addView(webView)
        setContentView(root)
        // Splash 2 ثانية وبعدين شاشة البحث
        handler.postDelayed({ splashView.visibility = View.GONE; searchView.visibility = View.VISIBLE }, 2000)
    }
    private fun startSearch() {
        btnSearch.text = "🔍  جاري البحث..."
        btnSearch.isEnabled = false
        resultsBox.removeAllViews()
        // اظهر القايمة الزجاجية
        (searchView.getChildAt(2) as LinearLayout).visibility = View.VISIBLE
        resultsScroll.visibility = View.VISIBLE
        Thread {
            val base = subnetBase()
            val found = mutableListOf<String>()
            val jobs = mutableListOf<Thread>()
            for (i in 1..254) {
                val host = "$base.$i"
                val t = Thread {
                    for (port in listOf(8080, 80)) {
                        try { val s = Socket(); s.connect(InetSocketAddress(host, port), 400); s.close(); synchronized(found) { if (!found.contains(host)) found.add(host) }; break } catch (e: Exception) {}
                    }
                }
                jobs.add(t); t.start()
            }
            jobs.forEach { it.join(8000) }
            handler.post {
                btnSearch.text = "🔍  بحث عن الجهاز"; btnSearch.isEnabled = true
                if (found.isEmpty()) { Toast.makeText(this, "لم يتم العثور على جهاز - اتأكد ان الموبايل والرسيفر على نفس الواي فاي", Toast.LENGTH_LONG).show(); return@post }
                for (host in found.sorted()) addResult(host)
            }
        }.start()
    }
    private fun subnetBase(): String {
        try {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val ipInt = wm.connectionInfo.ipAddress
            val a = ipInt and 0xFF; val b = (ipInt shr 8) and 0xFF; val c = (ipInt shr 16) and 0xFF
            return "$a.$b.$c"
        } catch (e: Exception) { return "192.168.1" }
    }
    private fun addResult(host: String) {
        val card = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; background = glassBox(); setPadding(dp(14), dp(14), dp(14), dp(14)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) } }
        val dot = TextView(this).apply { text = "📡"; textSize = 22f; setPadding(0, 0, dp(10), 0) }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) }
        val name = TextView(this).apply { text = "Enigma2 Device"; textSize = 16f; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD }
        val ipTv = TextView(this).apply { text = host; textSize = 13f; setTextColor(Color.parseColor("#BBBBBB")) }
        col.addView(name); col.addView(ipTv)
        val check = TextView(this).apply { text = "○"; textSize = 22f; setTextColor(Color.WHITE) }
        card.addView(dot); card.addView(col); card.addView(check)
        card.setOnClickListener {
            selectedIp = host; ip = host
            selectedCard?.background = glassBox()
            // التعليم بمربع زجاجي لامع
            card.background = glassSelected(); check.text = "✓"
            selectedCard = card
            // زرار البحث يختفي ويظهر Connect
            btnSearch.visibility = View.GONE
            btnConnect.visibility = View.VISIBLE
        }
        resultsBox.addView(card)
    }
    private fun onConnectPressed() {
        // Connect يختفي وتظهر 3 زراير
        btnConnect.visibility = View.GONE
        threeBtns.visibility = View.VISIBLE
        getSharedPreferences("uscript_prefs", MODE_PRIVATE).edit().putString("ip", ip).apply()
        Toast.makeText(this, "Connected to $ip", Toast.LENGTH_SHORT).show()
    }
    private fun openFileManager() {
        val i = Intent(this, FileManagerActivity::class.java); i.putExtra("ip", ip); startActivity(i)
    }
    private fun openTerminal() {
        val i = Intent(this, TerminalActivity::class.java); i.putExtra("ip", ip); startActivity(i)
    }
    private fun onEnterPanel() {
        searchView.visibility = View.GONE
        connectingView.visibility = View.VISIBLE
        startBarAnim()
        // يزرع السكريبت + يشغله + يشغل سيرفر الويب
        Thread {
            val pw = getSharedPreferences("uscript_prefs", MODE_PRIVATE).getString("root_pw", "root") ?: "root"
            val (ok, err) = ScriptInstaller.installWithError(this, ip, pw) { msg -> handler.post { connectingText.text = msg } }
            handler.post {
                connectingText.text = "connecting"
                if (!ok) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); connectingView.visibility = View.GONE; searchView.visibility = View.VISIBLE; return@post }
                waitForServerThenEnjoy()
            }
        }.start()
    }
    private fun startBarAnim() {
        barAnim?.cancel()
        barAnim = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 900; repeatCount = android.animation.ValueAnimator.INFINITE; repeatMode = android.animation.ValueAnimator.REVERSE
            addUpdateListener { barFill.translationX = (it.animatedValue as Float) * dp(120) }
            start()
        }
    }
    private fun waitForServerThenEnjoy() {
        Thread {
            var up = false
            for (t in 0 until 45) {
                try { val c = java.net.URL("http://$ip:8080").openConnection() as java.net.HttpURLConnection; c.connectTimeout = 2000; c.readTimeout = 2000; if (c.responseCode == 200) { up = true; break } } catch (e: Exception) {}
                Thread.sleep(2000)
            }
            handler.post { barAnim?.cancel(); connectingView.visibility = View.GONE; showEnjoy() }
        }.start()
    }
    private fun showEnjoy() {
        enjoyView.visibility = View.VISIBLE
        // اللوجو Fade In وبعدين يختفي
        val fadeIn = AlphaAnimation(0f, 1f).apply { duration = 1200 }
        logoForFade.startAnimation(fadeIn)
        handler.postDelayed({
            val fadeOut = AlphaAnimation(1f, 0f).apply { duration = 800 }
            logoForFade.startAnimation(fadeOut)
            handler.postDelayed({
                logoForFade.visibility = View.GONE
                // مربع زجاجي كبير Enjoy
                val enjoyBox = TextView(this).apply { text = "Enjoy Ur Premium Experience"; textSize = 22f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; background = glassBox(); setPadding(dp(20), dp(28), dp(20), dp(28)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(20); rightMargin = dp(20) } }
                enjoyView.addView(enjoyBox)
                handler.postDelayed({
                    enjoyView.visibility = View.GONE
                    webView.visibility = View.VISIBLE
                    webView.loadUrl("http://$ip:8080")
                }, 1800)
            }, 800)
        }, 1400)
    }
}
