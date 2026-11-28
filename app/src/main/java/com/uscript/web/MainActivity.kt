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
    // اللوجو الزجاجي الدائري الكبير - اللي اتصمم: دايرة زجاجية كبيرة + لمعة + U مضيء في النص
    private fun logoView(big: Boolean = true): LinearLayout {
        val size = if (big) dp(260) else dp(200)
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        val circle = FrameLayout(this).apply { layoutParams = LinearLayout.LayoutParams(size, size) }
        val glassCircle = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#8A8A8A"), Color.parseColor("#3A3A3A"), Color.parseColor("#141414"), Color.parseColor("#000000"))).apply { shape = GradientDrawable.OVAL; setStroke(dp(2), Color.parseColor("#FFFFFF")) }; layoutParams = FrameLayout.LayoutParams(size, size) }
        val inner = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#555555"), Color.parseColor("#111111"), Color.parseColor("#000000"))).apply { shape = GradientDrawable.OVAL; setStroke(dp(1), Color.parseColor("#AAAAAA")) }; layoutParams = FrameLayout.LayoutParams(size - dp(36), size - dp(36)).apply { gravity = Gravity.CENTER } }
        val shine = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#CCFFFFFF"), Color.parseColor("#00FFFFFF"))).apply { shape = GradientDrawable.OVAL }; layoutParams = FrameLayout.LayoutParams(size - dp(90), (size - dp(90)) / 2).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; topMargin = dp(18) } }
        val oval = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#7A7A7A"), Color.parseColor("#222222"), Color.parseColor("#000000"))).apply { shape = GradientDrawable.OVAL; setStroke(dp(1), Color.parseColor("#CCCCCC")) }; layoutParams = FrameLayout.LayoutParams(size - dp(110), (size - dp(110)) * 2 / 3).apply { gravity = Gravity.CENTER; topMargin = dp(-18) } }
        val u = TextView(this).apply { text = "U"; textSize = if (big) 110f else 80f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; setShadowLayer(dp(8).toFloat(), 0f, dp(4).toFloat(), Color.parseColor("#88000000")); layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT) }
        circle.addView(glassCircle); circle.addView(inner); circle.addView(shine); circle.addView(oval); circle.addView(u)
        wrap.addView(circle)
        val t1 = TextView(this).apply { text = "U-Panel"; textSize = if (big) 46f else 34f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; setPadding(0, dp(16), 0, 0); setShadowLayer(dp(6).toFloat(), 0f, dp(3).toFloat(), Color.parseColor("#88000000")) }
        val t2 = TextView(this).apply { text = "Control Ur Enigma"; textSize = if (big) 19f else 15f; setTextColor(Color.parseColor("#CCCCCC")); gravity = Gravity.CENTER }
        wrap.addView(t1); wrap.addView(t2)
        return wrap
    }
    private fun fadeTo(show: View, hide: List<View>) {
        for (v in hide) { val out = AlphaAnimation(1f, 0f).apply { duration = 350 }; v.startAnimation(out); v.visibility = View.GONE }
        show.visibility = View.VISIBLE
        val fadeIn = AlphaAnimation(0f, 1f).apply { duration = 450 }
        show.startAnimation(fadeIn)
    }
    private fun fadeInView(v: View) { v.visibility = View.VISIBLE; val fadeIn = AlphaAnimation(0f, 1f).apply { duration = 450 }; v.startAnimation(fadeIn) }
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
        handler.postDelayed({ fadeTo(searchView, listOf(splashView)) }, 2000)
    }
    private fun startSearch() {
        btnSearch.text = "🔍  جاري البحث..."
        btnSearch.isEnabled = false
        resultsBox.removeAllViews()
        (searchView.getChildAt(2) as LinearLayout).visibility = View.VISIBLE
        resultsScroll.visibility = View.VISIBLE
        Thread {
            val base = subnetBase()
            val myIp = myPhoneIp()
            val gateway = "$base.1"
            val found = mutableListOf<Pair<String,String>>()
            val jobs = mutableListOf<Thread>()
            for (i in 1..254) {
                val host = "$base.$i"
                if (host == gateway || host == myIp) continue
                val t = Thread {
                    val label = probeEnigma(host)
                    if (label != null) { synchronized(found) { if (found.none { it.first == host }) found.add(host to label) } }
                }
                jobs.add(t); t.start()
            }
            jobs.forEach { it.join(10000) }
            handler.post {
                btnSearch.text = "🔍  بحث عن الجهاز"; btnSearch.isEnabled = true
                if (found.isEmpty()) { Toast.makeText(this, "لم يتم العثور على رسيفر Enigma2 - اتأكد ان الرسيفر شغال وعلى نفس الواي فاي", Toast.LENGTH_LONG).show(); return@post }
                for ((host, label) in found.sortedBy { it.first }) addResult(host, label)
            }
        }.start()
    }
    private fun myPhoneIp(): String {
        try { val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager; val ipInt = wm.connectionInfo.ipAddress; return "${ipInt and 0xFF}.${(ipInt shr 8) and 0xFF}.${(ipInt shr 16) and 0xFF}.${(ipInt shr 24) and 0xFF}" } catch (e: Exception) { return "" }
    }
    private fun probeEnigma(host: String): String? {
        for (port in listOf(80, 8080)) {
            try {
                val c = java.net.URL("http://$host:$port/web/about").openConnection() as java.net.HttpURLConnection
                c.connectTimeout = 1500; c.readTimeout = 1500; c.setRequestProperty("User-Agent", "U-Panel")
                if (c.responseCode == 200) {
                    val body = c.inputStream.bufferedReader().readText().take(4000).lowercase()
                    if (body.contains("enigma") || body.contains("dreambox") || body.contains("vu+") || body.contains("openatv") || body.contains("openpli") || body.contains("e2")) {
                        val m = Regex("box-?type[^<]*<[^>]*>([^<]+)").find(body)
                        return "Enigma2 - " + (m?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() } ?: host)
                    }
                }
            } catch (e: Exception) {}
        }
        try {
            val c = java.net.URL("http://$host:8080/").openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 1500; c.readTimeout = 1500
            if (c.responseCode == 200) { val body = c.inputStream.bufferedReader().readText().take(4000).lowercase(); if (body.contains("u-panel") || body.contains("uscript")) return "Enigma2 - U-Panel" }
        } catch (e: Exception) {}
        try { val s8001 = Socket(); s8001.connect(InetSocketAddress(host, 8001), 800); s8001.close(); val s23 = Socket(); s23.connect(InetSocketAddress(host, 23), 800); s23.close(); return "Enigma2 Device" } catch (e: Exception) {}
        return null
    }
    private fun subnetBase(): String {
        try {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val ipInt = wm.connectionInfo.ipAddress
            val a = ipInt and 0xFF; val b = (ipInt shr 8) and 0xFF; val c = (ipInt shr 16) and 0xFF
            return "$a.$b.$c"
        } catch (e: Exception) { return "192.168.1" }
    }
    private fun addResult(host: String, label: String = "Enigma2 Device") {
        val card = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; background = glassBox(); setPadding(dp(14), dp(14), dp(14), dp(14)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) } }
        val dot = TextView(this).apply { text = "📡"; textSize = 22f; setPadding(0, 0, dp(10), 0) }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) }
        val name = TextView(this).apply { text = label; textSize = 16f; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD }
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
            val out2 = AlphaAnimation(1f, 0f).apply { duration = 350 }; btnSearch.startAnimation(out2); btnSearch.visibility = View.GONE
            fadeInView(btnConnect)
        }
        resultsBox.addView(card)
    }
    private fun onConnectPressed() {
        // Connect يختفي وتظهر 3 زراير
        val out = AlphaAnimation(1f, 0f).apply { duration = 350 }; btnConnect.startAnimation(out); btnConnect.visibility = View.GONE
        fadeInView(threeBtns)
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
        fadeTo(connectingView, listOf(searchView))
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
            handler.post { barAnim?.cancel(); fadeTo(enjoyView, listOf(connectingView)); showEnjoy() }
        }.start()
    }
    private fun showEnjoy() {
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
                    val outE = AlphaAnimation(1f, 0f).apply { duration = 400 }; enjoyView.startAnimation(outE); enjoyView.visibility = View.GONE
                    fadeInView(webView)
                    webView.loadUrl("http://$ip:8080")
                }, 1800)
            }, 800)
        }, 1400)
    }
}
