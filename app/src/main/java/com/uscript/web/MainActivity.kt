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
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.view.View
import android.view.animation.AlphaAnimation
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import java.net.InetSocketAddress
import java.net.Socket

class MainActivity : AppCompatActivity() {
    // ===== لمسة ألوان النيون - كل شاشات التطبيق ماعدا البانل نفسها (الويب) =====
    private fun neonColor(): Int { return try { getSharedPreferences("upanel", MODE_PRIVATE).getInt("neon_color", android.graphics.Color.parseColor("#C0C0C0")) } catch (e: Exception) { android.graphics.Color.parseColor("#C0C0C0") } }
    private val NEON_COLORS = listOf("#C0C0C0", "#FF2EA6", "#FF1744", "#FF6D00", "#FFD600", "#00E676", "#00E5FF", "#2979FF", "#7C4DFF", "#FF4081", "#FFFFFF")
    fun showNeonPicker() {
        val row = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER; setPadding(dp(12), dp(16), dp(12), dp(16)) }
        for (hex in NEON_COLORS) {
            val c = android.graphics.Color.parseColor(hex)
            val dot = android.view.View(this).apply {
                layoutParams = android.widget.LinearLayout.LayoutParams(dp(44), dp(44)).apply { setMargins(dp(5), 0, dp(5), 0) }
                background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(c); setStroke(dp(3), if (c == neonColor()) android.graphics.Color.WHITE else android.graphics.Color.parseColor("#666666")) }
                setOnClickListener { getSharedPreferences("upanel", MODE_PRIVATE).edit().putInt("neon_color", c).apply(); recreate() }
            }
            row.addView(dot)
        }
        android.app.AlertDialog.Builder(this).setTitle("Neon Color - كل الشاشات ماعدا البانل").setView(row).setNegativeButton("Close", null).show()
    }
    private fun neonGlow(v: android.view.View) { if (v is android.widget.TextView) v.setShadowLayer(28f, 0f, 0f, neonColor()) }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var root: FrameLayout
    private lateinit var splashView: View
    private lateinit var searchView: LinearLayout
    private lateinit var connectingView: LinearLayout
    private lateinit var enjoyView: LinearLayout
    private lateinit var webView: WebView
    private lateinit var btnSearch: View
    private lateinit var resultsBox: LinearLayout
    private lateinit var resultsScroll: ScrollView
    private lateinit var searchStatusBox: LinearLayout
    private lateinit var searchStatusText: TextView
    private lateinit var searchBarFill: View
    private var searchBarAnim: android.animation.ValueAnimator? = null
    private lateinit var btnConnect: View
    private lateinit var threeBtns: LinearLayout
    private lateinit var connectingText: TextView
    private lateinit var barFill: View
    private lateinit var logoForFade: LinearLayout
    private var introPlayer: MediaPlayer? = null
    private lateinit var splashConnectBtn: android.view.View
    private lateinit var splashLogo: LinearLayout
    private lateinit var searchLogo: LinearLayout
    private lateinit var splashT1: TextView
    private lateinit var splashT2: TextView
    private lateinit var splashCredit: TextView
    private var selectedIp: String? = null
    private var selectedCard: LinearLayout? = null
    private var ip = ""
    private var panelPort = 8080
    private var barAnim: android.animation.ValueAnimator? = null
    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    // ستايل كل الزراير: أسود لامع glossy black، مستطيل بحواف دائرية كاملة (كبسولة)، لمعة زجاج من فوق، حدود أسود رفيع، ظل أسود متوهج
    private fun glassBox(): GradientDrawable = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#5A5A5A"), Color.parseColor("#1A1A1A"), Color.parseColor("#000000"))).apply { cornerRadius = dp(100).toFloat(); setStroke(dp(2), neonColor()) }
    private fun glassSelected(): GradientDrawable = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#8A8A8A"), Color.parseColor("#2A2A2A"), Color.parseColor("#000000"))).apply { cornerRadius = dp(100).toFloat(); setStroke(dp(2), Color.parseColor("#000000")) }
    // زرار البحث بس: مسطح من غير جلوسي ولا لمعة - لون ثابت غامق، كبسولة، حدود سودا
    private fun flatBtn(text: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            this.text = text; textSize = 16f; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
            background = GradientDrawable().apply { setColor(Color.parseColor("#1A1A1A")); cornerRadius = dp(100).toFloat(); setStroke(dp(2), neonColor()) }
            setPadding(dp(12), dp(18), dp(12), dp(18))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(56)).apply { topMargin = dp(8); bottomMargin = dp(8) }
            setOnClickListener { onClick() }
        }
    }
    // كل الزراير بنفس الستايل - طبقة واحدة مش زرارين فوق بعض:
    // الخلفية طبقة واحدة أسود لامع كبسولة، واللمعة فوق بس وحوافها من فوق بس (من تحت مربعة)
    private fun glassBtn(text: String, onClick: () -> Unit): View {
        val wrap = FrameLayout(this).apply { layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(56)).apply { topMargin = dp(8); bottomMargin = dp(8) }; clipToOutline = true; elevation = dp(6).toFloat() }
        wrap.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#5A5A5A"), Color.parseColor("#1A1A1A"), Color.parseColor("#000000"))).apply { cornerRadius = dp(100).toFloat(); setStroke(dp(2), neonColor()) }
        val shine = View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#88FFFFFF"), Color.parseColor("#00FFFFFF"))).apply { cornerRadii = floatArrayOf(dp(100).toFloat(), dp(100).toFloat(), dp(100).toFloat(), dp(100).toFloat(), 0f, 0f, 0f, 0f) }
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(28)).apply { gravity = Gravity.TOP }
        }
        val btn = Button(this).apply { this.text = text; textSize = 16f; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; background = null; setPadding(dp(12), dp(18), dp(12), dp(18)); layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT) }
        wrap.setOnTouchListener { _, ev ->
            when (ev.action) {
                android.view.MotionEvent.ACTION_DOWN -> { shine.alpha = 1f; wrap.alpha = 0.8f; true }
                android.view.MotionEvent.ACTION_UP -> { shine.alpha = 0.7f; wrap.alpha = 1f; onClick(); true }
                android.view.MotionEvent.ACTION_CANCEL -> { shine.alpha = 0.7f; wrap.alpha = 1f; true }
                else -> false
            }
        }
        btn.isClickable = false; btn.isFocusable = false
        wrap.addView(shine); wrap.addView(btn)
        return wrap
    }

    // بريق الفضة: لمعة بيضا فضية بتعدي على اللوجو من الشمال لليمين
    private fun silverShine(target: View) {
        val parent = target.parent as? ViewGroup ?: return
        val shine = View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor("#00FFFFFF"), Color.parseColor("#CCFFFFFF"), Color.parseColor("#00FFFFFF"))).apply { cornerRadius = dp(16).toFloat() }
            layoutParams = ViewGroup.LayoutParams(dp(90), target.height.coerceAtLeast(dp(100)))
            alpha = 0f
        }
        parent.addView(shine)
        shine.post {
            shine.x = target.x - dp(100).toFloat(); shine.y = target.y
            shine.alpha = 1f
            shine.animate().translationX(target.x + target.width + dp(20).toFloat()).setDuration(1100).withEndAction { parent.removeView(shine) }.start()
        }
    }
    // أنيميشن الترحيب (مختلف عن بريق الفضة): نبضة تكبير ناعمة
    private fun welcomeAnim(target: View) {
        target.animate().scaleX(1.06f).scaleY(1.06f).setDuration(600).withEndAction {
            target.animate().scaleX(1f).scaleY(1f).setDuration(600).withEndAction {
                target.animate().scaleX(1.03f).scaleY(1.03f).setDuration(400).withEndAction { target.animate().scaleX(1f).scaleY(1f).setDuration(400).start() }.start()
            }.start()
        }.start()
    }
    private fun logoView(big: Boolean = true, staged: Boolean = false, hideSubtitle: Boolean = false): LinearLayout {
        val size = if (big) dp(260) else dp(200)
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        val circle = FrameLayout(this).apply { layoutParams = LinearLayout.LayoutParams(size, size) }
        // ظل مجسم تحت الدايرة - إحساس 3D
        val shadow = View(this).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#55000000")) }; layoutParams = FrameLayout.LayoutParams(size - dp(10), dp(28)).apply { gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; bottomMargin = dp(-6) } }
        // الكرة الزجاجية: جرادينت كروي فاتح فوق - غامق تحت
        val sphere = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#5A5A5A"), Color.parseColor("#1A1A1A"), Color.parseColor("#000000"), Color.parseColor("#000000"), Color.parseColor("#000000"))).apply { shape = GradientDrawable.OVAL; setStroke(dp(2), neonColor()) }; layoutParams = FrameLayout.LayoutParams(size, size) }
        // انعكاس جانبي - شريط ضوئي عمودي على اليمين يدي عمق الكرة
        val sideLight = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor("#00FFFFFF"), Color.parseColor("#AAFFFFFF"), Color.parseColor("#00FFFFFF"))).apply { shape = GradientDrawable.OVAL }; layoutParams = FrameLayout.LayoutParams(size / 3, size - dp(60)).apply { gravity = Gravity.CENTER_VERTICAL or Gravity.END; rightMargin = dp(18) } }
        // الدايرة الداخلية الغائرة - بيڤل 3D
        val inner = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#3A3A3A"), Color.parseColor("#111111"), Color.parseColor("#000000"))).apply { shape = GradientDrawable.OVAL; setStroke(dp(2), neonColor()) }; layoutParams = FrameLayout.LayoutParams(size - dp(40), size - dp(40)).apply { gravity = Gravity.CENTER } }
        // لمعة زجاج كبيرة فوق - بيضاوي أبيض مائل
        val shine = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#EEFFFFFF"), Color.parseColor("#55FFFFFF"), Color.parseColor("#00FFFFFF"))).apply { shape = GradientDrawable.OVAL }; layoutParams = FrameLayout.LayoutParams(size - dp(90), (size - dp(90)) / 2).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; topMargin = dp(14) } }
        // نقطة لمعان صغيرة - بريق النقطة البيضا اللي بتبين انه زجاج حقيقي
        val sparkle = View(this).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#FFFFFF")) }; layoutParams = FrameLayout.LayoutParams(dp(14), dp(14)).apply { gravity = Gravity.TOP or Gravity.START; leftMargin = size / 4; topMargin = dp(38) } }
        // البيضاوي المجسم
        val oval = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#4A4A4A"), Color.parseColor("#111111"), Color.parseColor("#000000"))).apply { shape = GradientDrawable.OVAL; setStroke(dp(2), neonColor()) }; layoutParams = FrameLayout.LayoutParams(size - dp(110), (size - dp(110)) * 2 / 3).apply { gravity = Gravity.CENTER; topMargin = dp(-18) } }
        // U مجسم: ظل عميق + U أبيض فوقه
        val uShadow = TextView(this).apply { text = "U"; textSize = if (big) 112f else 82f; setTextColor(Color.parseColor("#AA000000")); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT).apply { topMargin = dp(6); leftMargin = dp(4) } }
        val u = TextView(this).apply { text = "U"; textSize = if (big) 110f else 80f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; setShadowLayer(dp(10).toFloat(), 0f, dp(6).toFloat(), Color.parseColor("#AA000000")); layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT) }
        circle.addView(shadow); circle.addView(sphere); circle.addView(sideLight); circle.addView(inner); circle.addView(shine); circle.addView(sparkle); circle.addView(oval); circle.addView(uShadow); circle.addView(u)
        // إطار زجاجي خارجي حوالين اللوجو - دايرة أكبر شفافة بحدود زجاجية، اللوجو نفسه زي ما هو جواها
        val glassFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(size + dp(28), size + dp(28))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#0DFFFFFF")); setStroke(dp(2), Color.parseColor("#66FFFFFF")) }
        }
        // اللمعة على الإطار نفسه
        val frameShine = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#66FFFFFF"), Color.parseColor("#00FFFFFF"))).apply { shape = GradientDrawable.OVAL }; layoutParams = FrameLayout.LayoutParams(size + dp(28), dp(40)).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL } }
        val circleHolder = FrameLayout(this).apply { layoutParams = FrameLayout.LayoutParams(size, size).apply { gravity = Gravity.CENTER } }
        circleHolder.addView(circle)
        glassFrame.addView(circleHolder); glassFrame.addView(frameShine)
        wrap.addView(glassFrame)
        val t1 = TextView(this).apply { text = "U-Panel"; setOnLongClickListener { showNeonPicker(); true }; textSize = if (big) 46f else 34f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; setPadding(0, dp(16), 0, 0); setShadowLayer(dp(8).toFloat(), 0f, dp(4).toFloat(), Color.parseColor("#AA000000")) }
        // Control Ur Enigma جوه مستطيل زجاجي - مش سطر سايب على الخلفية
        val t2 = TextView(this).apply { text = "Control Ur Enigma"; textSize = if (big) 27f else 20f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#2EFFFFFF"), Color.parseColor("#0DFFFFFF"))).apply { cornerRadius = dp(16).toFloat(); setStroke(dp(2), neonColor()) }; setPadding(dp(18), dp(10), dp(18), dp(10)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) } }
        if (hideSubtitle) t2.visibility = View.GONE
        wrap.addView(t1); wrap.addView(t2)
        if (staged) { splashT1 = t1; splashT2 = t2; t1.visibility = View.INVISIBLE; t2.visibility = View.INVISIBLE }
        return wrap
    }
    // أنيميشن بطيئة عشان المؤثرات تتحس
    private fun fadeTo(show: View, hide: List<View>) {
        for (v in hide) { val out = AlphaAnimation(1f, 0f).apply { duration = 1500 }; v.startAnimation(out); v.visibility = View.GONE }
        show.visibility = View.VISIBLE
        val fadeIn = AlphaAnimation(0f, 1f).apply { duration = 1800 }
        show.startAnimation(fadeIn)
    }
    private fun fadeInView(v: View) { v.visibility = View.VISIBLE; val fadeIn = AlphaAnimation(0f, 1f).apply { duration = 1800 }; v.startAnimation(fadeIn) }
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#050505")) }
        // ===== 1) Splash: أول شاشة =====
        splashView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setBackgroundColor(Color.parseColor("#050505")); setPadding(dp(16), dp(16), dp(16), dp(16)) }.also { splash ->
            // قايمة ألوان النيون - مربع جلوسي أسود عليه رمز الثيم - الركن اليمين فوق في الشاشة الأولى
            val themeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT) }
            val themeBtn = TextView(this).apply {
                text = "\uD83C\uDFA8"; textSize = 22f; gravity = Gravity.CENTER
                background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#5A5A5A"), Color.parseColor("#1A1A1A"), Color.parseColor("#000000"))).apply { cornerRadius = dp(12).toFloat(); setStroke(dp(2), neonColor()) }
                setPadding(dp(10), dp(10), dp(10), dp(10))
                layoutParams = LinearLayout.LayoutParams(dp(52), dp(52))
                setOnClickListener { showNeonPicker() }
            }
            themeRow.addView(themeBtn); splash.addView(themeRow)
            val center = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f) }
            splashLogo = logoView(true, staged = true); center.addView(splashLogo); splash.addView(center)
            // اسمك: مربع زجاجي فقط - مش زرار: مستطيل شفاف بحواف صغيرة، من غير كبسولة ولا لمعة زرار
            val credit = TextView(this).apply { text = "By Eng Ahmed Abdel Moaty"; textSize = 15f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#22FFFFFF"), Color.parseColor("#08FFFFFF"))).apply { cornerRadius = dp(8).toFloat(); setStroke(dp(1), Color.parseColor("#44FFFFFF")) }; setPadding(dp(12), dp(14), dp(12), dp(14)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT) }
            splashCredit = credit; credit.visibility = View.INVISIBLE
            splash.addView(credit)
            // زرار Connect Ur Enigma - جلوسي + فريم زجاجي نيون - يظهر بعد By Eng Ahmed وتثبت الشاشة عليه
            val connectFrame = android.widget.FrameLayout(this).apply {
                background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#22FFFFFF"), Color.parseColor("#08FFFFFF"))).apply { cornerRadius = dp(100).toFloat(); setStroke(dp(2), neonColor()) }
                setPadding(dp(3), dp(3), dp(3), dp(3))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(18) }
                visibility = View.INVISIBLE
            }
            val connectInner = Button(this).apply {
                text = "Connect Ur Enigma"; textSize = 18f; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                background = glassBox(); setPadding(dp(16), dp(16), dp(16), dp(16))
                layoutParams = android.widget.FrameLayout.LayoutParams(android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.WRAP_CONTENT)
                setOnClickListener { try { introPlayer?.stop(); introPlayer?.release() } catch (e: Exception) {}; introPlayer = null; fadeTo(searchView, listOf(splashView)) }
            }
            connectFrame.addView(connectInner); splashConnectBtn = connectFrame; splash.addView(connectFrame)
        }
        // ===== 2) شاشة البحث =====
        searchView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setBackgroundColor(Color.parseColor("#050505")); setPadding(dp(16), dp(16), dp(16), dp(16)); visibility = View.GONE }.also { sv ->
            searchLogo = logoView(true, hideSubtitle = true); sv.addView(searchLogo)  // شاشة البحث: U-Panel بس، من غير Control Ur Enigma
            btnSearch = glassBtn("🔍  Search for Device") { startSearch() }
            sv.addView(btnSearch)
            // صندوق حالة البحث: Searching + بار متحرك - يبان وقت البحث بس
            searchStatusText = TextView(this).apply { text = "Searching"; textSize = 16f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD }
            searchBarFill = View(this).apply { background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(Color.parseColor("#AAAAAA")) }; layoutParams = FrameLayout.LayoutParams(dp(80), FrameLayout.LayoutParams.MATCH_PARENT) }
            val searchBarBg = FrameLayout(this).apply { background = GradientDrawable().apply { cornerRadius = dp(8).toFloat(); setColor(Color.parseColor("#0A0A0A")); setStroke(dp(2), neonColor()) }; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(16)).apply { topMargin = dp(8) }; addView(searchBarFill) }
            searchStatusBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; visibility = View.GONE; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) } }
            searchStatusBox.addView(searchStatusText); searchStatusBox.addView(searchBarBg)
            sv.addView(searchStatusBox)
            // النتايج من غير المربع الزجاجي الكبير - كارت النتيجة بس على الخلفية
            resultsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            // نتيجة البحث في مستطيل زجاجي - مش نتايج سايبة على الخلفية
            resultsScroll = ScrollView(this).apply {
                addView(resultsBox)
                background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#22FFFFFF"), Color.parseColor("#08FFFFFF"))).apply { cornerRadius = dp(20).toFloat(); setStroke(dp(1), Color.parseColor("#44FFFFFF")) }
                setPadding(dp(12), dp(12), dp(12), dp(12))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
                visibility = View.GONE
            }
            sv.addView(resultsScroll)
            btnConnect = glassBtn("Connect to Enigma 2 device") { onConnectPressed() }.apply { visibility = View.GONE }
            sv.addView(btnConnect)
            // الـ 3 اختيارات في كارت زجاجي واحد - مش زراير منفصلة على الخلفية
            threeBtns = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; visibility = View.GONE
                background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#22FFFFFF"), Color.parseColor("#08FFFFFF"))).apply { cornerRadius = dp(20).toFloat(); setStroke(dp(1), Color.parseColor("#44FFFFFF")) }
                setPadding(dp(12), dp(12), dp(12), dp(12))
            }
            val b1 = glassBtn("Enter U-Panel") { onEnterPanel() }
            val b2 = glassBtn("Share Files with Ur Device") { openFileManager() }
            val b3 = glassBtn("Enter Terminal") { openTerminal() }
            threeBtns.addView(b1); threeBtns.addView(b2); threeBtns.addView(b3)
            // فوق الكارت: Start Ur Enigma Experience - يظهر مع الكارت لما تختار جهاز
            val startLabel = TextView(this).apply { text = "Start Ur Enigma Experience"; textSize = 20f; setTextColor(Color.parseColor("#FFFFFF")); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; visibility = View.GONE }
            sv.addView(startLabel)
            threeBtns.tag = startLabel
            sv.addView(threeBtns)
        }
        // ===== 3) شاشة Connecting: مستطيل زجاجي + connecting واضح + بار جلوسي اسود لامع =====
        connectingView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setBackgroundColor(Color.parseColor("#050505")); visibility = View.GONE }.also { cv ->
            val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; background = glassBox(); setPadding(dp(20), dp(20), dp(20), dp(20)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(20); rightMargin = dp(20) } }
            connectingText = TextView(this).apply { text = "Connecting"; textSize = 24f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD }
            // بار زجاجي أسود - كبسولة بيضاوية زي الصورة: حواف لامعة + لمعة زجاج من فوق
            val barBg = FrameLayout(this).apply { background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(Color.parseColor("#0A0A0A")); setStroke(dp(2), neonColor()) }; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(36)).apply { topMargin = dp(16) } }
            barFill = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#5A5A5A"), Color.parseColor("#1A1A1A"), Color.parseColor("#000000"))).apply { cornerRadius = dp(18).toFloat(); setStroke(dp(1), Color.parseColor("#CCCCCC")) }; layoutParams = FrameLayout.LayoutParams(dp(80), FrameLayout.LayoutParams.MATCH_PARENT) }
            // لمعة الزجاج على البار - شريط أبيض شفاف فوق
            val barShine = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#66FFFFFF"), Color.parseColor("#00FFFFFF"))).apply { cornerRadius = dp(18).toFloat() }; layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(14)).apply { gravity = Gravity.TOP } }
            barBg.addView(barFill); barBg.addView(barShine)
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
        // موسيقى الشاشة الأولى - تشتغل أول ما التطبيق يفتح
        try { introPlayer = MediaPlayer.create(this, R.raw.intro).apply { setVolume(0.5f, 0.5f); start() } } catch (e: Exception) {}
        // شاشة البداية على 3 مراحل Fade In ورا بعض:
        // المرحلة 1: U-Panel - المرحلة 2: Control Ur Enigma - المرحلة 3: كارت By Eng Ahmed Abdel Moaty
        handler.postDelayed({ splashT1.visibility = View.VISIBLE; val a1 = AlphaAnimation(0f, 1f).apply { duration = 1400 }; splashT1.startAnimation(a1) }, 400)
        handler.postDelayed({ splashT2.visibility = View.VISIBLE; val a2 = AlphaAnimation(0f, 1f).apply { duration = 1400 }; splashT2.startAnimation(a2) }, 1800)
        handler.postDelayed({ silverShine(splashLogo) }, 4200)
        handler.postDelayed({ splashCredit.visibility = View.VISIBLE; val a3 = AlphaAnimation(0f, 1f).apply { duration = 1400 }; splashCredit.startAnimation(a3) }, 3200)
        // بعد الـ 3 مراحل: الشاشة تثبت - مش دخول تلقائي للبحث - يظهر زرار Connect Ur Enigma
        handler.postDelayed({ splashConnectBtn.visibility = View.VISIBLE; val a4 = AlphaAnimation(0f, 1f).apply { duration = 1200 }; splashConnectBtn.startAnimation(a4) }, 4800)
    }
    override fun onDestroy() { try { introPlayer?.stop(); introPlayer?.release() } catch (e: Exception) {}; super.onDestroy() }
    private fun startSearch() {
        (btnSearch as? FrameLayout)?.let { fl -> (fl.getChildAt(3) as? Button)?.text = "🔍  Searching..." }
        btnSearch.isEnabled = false
        resultsBox.removeAllViews()
        resultsScroll.visibility = View.GONE
        // وقت البحث: Searching + بار متحرك يدل على البحث
        silverShine(searchLogo)
        searchStatusBox.visibility = View.VISIBLE
        searchStatusText.text = "Searching"
        searchBarFill.visibility = View.VISIBLE
        searchBarAnim?.cancel()
        searchBarAnim = android.animation.ValueAnimator.ofFloat(0f, 1f).apply { duration = 900; repeatCount = android.animation.ValueAnimator.INFINITE; repeatMode = android.animation.ValueAnimator.REVERSE; addUpdateListener { searchBarFill.translationX = (it.animatedValue as Float) * dp(220) }; start() }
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
                (btnSearch as? FrameLayout)?.let { fl -> (fl.getChildAt(3) as? Button)?.text = "✅  Search Done" }; btnSearch.isEnabled = true
                // انتهى البحث: وقف البار + Searching done + النتايج تظهر في المستطيل الزجاجي
                searchBarAnim?.cancel(); searchBarFill.visibility = View.GONE
                searchStatusText.text = "Search done"
                if (found.isEmpty()) { Toast.makeText(this, "لم يتم العثور على رسيفر Enigma2 - اتأكد ان الرسيفر شغال وعلى نفس الواي فاي", Toast.LENGTH_LONG).show(); return@post }
                resultsScroll.visibility = View.VISIBLE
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
            card.background = glassSelected(); check.text = "✓"
            selectedCard = card
            getSharedPreferences("uscript_prefs", MODE_PRIVATE).edit().putString("ip", ip).apply()
            // IP يختفي وتظهر مربعات البانل / الفايل مانجر / التيرمينال في نص الشاشة - من غير Connect
            val out2 = AlphaAnimation(1f, 0f).apply { duration = 900 }; btnSearch.startAnimation(out2); btnSearch.visibility = View.GONE
            val outR = AlphaAnimation(1f, 0f).apply { duration = 900 }; resultsScroll.startAnimation(outR); resultsScroll.visibility = View.GONE
            btnConnect.visibility = View.GONE
            // المربعات في نص الشاشة: مسافة فوقيها عشان تطلع لفوق مش تحت أوي
            threeBtns.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(40) }
            (threeBtns.tag as? TextView)?.let { it.visibility = View.VISIBLE; fadeInView(it) }
            fadeInView(threeBtns)
            Toast.makeText(this, "Connected to $ip", Toast.LENGTH_SHORT).show()
        }
        resultsBox.addView(card)
    }
    private fun onConnectPressed() {
        // Connect يختفي وتظهر 3 زراير
        val out = AlphaAnimation(1f, 0f).apply { duration = 900 }; btnConnect.startAnimation(out); btnConnect.visibility = View.GONE
        threeBtns.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(40) }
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
    private var dotsJob: Runnable? = null
    private fun startDots() {
        var n = 0
        dotsJob = object : Runnable { override fun run() { n = (n % 4) + 1; connectingText.text = "Connecting" + ".".repeat(n); handler.postDelayed(this, 350) } }
        handler.post(dotsJob!!)
    }
    private fun stopDots() { dotsJob?.let { handler.removeCallbacks(it) } }
    // فحص حقيقي: هل البورت ده بيخدم U-Panel ولا حاجة تانية؟
    // بورت 80 بيخدم OpenWebif (زي الصورة) - بيرد 200 بس مش U-Panel، فمينفعش نعتبره بانل
    private fun isUPanelOn(port: Int): Boolean {
        return try {
            val c = java.net.URL("http://$ip:$port").openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 1500; c.readTimeout = 1500; c.instanceFollowRedirects = true
            if (c.responseCode !in 200..499) return false
            val body = try { c.inputStream.bufferedReader().use { it.readText().take(8192) } } catch (e: Exception) { "" }
            // لازم الصفحة نفسها تقول إنها U-Panel - مش أي صفحة بترد 200
            body.contains("U-Panel", true) || body.contains("U-Script", true) || body.contains("U Panel", true) || body.contains("upanel", true) || body.contains("U-Panel Control", true)
        } catch (e: Exception) { false }
    }
    private fun isServerUpOn(port: Int): Boolean { return isUPanelOn(port) }
    private fun isServerUp(): Boolean { return isUPanelOn(panelPort) }
    // U-Panel أصلًا على 8080 - 80 ده OpenWebif، ميتفتحش إلا لو هو نفسه بيخدم U-Panel
    private fun findPanelPort(): Int? {
        if (isUPanelOn(8080)) return 8080
        if (isUPanelOn(80)) return 80
        return null
    }
    // ===== منطق زرار Enter U-Panel - مدمج فيه Restart Server =====
    // كل دوسة على Enter بتعمل:
    // 1) تزرع السيرفر الجديد (اللي في assets) على الرسيفر - يغطي على القديم
    // 2) تقتل السيرفر القديم غصب عنه - حتى لو شغال (fuser -k 8080 + pkill -9)
    // 3) تشغل السيرفر الجديد
    // 4) تمسح كاش الـ WebView عشان يقرا الجديد مش القديم
    // 5) تدخل على http://IP:8080
    // مفيش "لو شغال ادخل على طول" - كل مرة ريستارت، عشان لما ترفع سيرفر جديد التطبيق يقراه
    // ومفيش reboot للرسيفر - الريستارت للسيرفر بس
    private fun onEnterPanel() {
        // موسيقى البانل مش هتشتغل هنا - هتشتغل من openPanel عشان تظبط على أنيميشن الترحيب بالظبط
        fadeTo(connectingView, listOf(searchView))
        startBarAnim(); startDots()
        connectingText.text = "Restarting Server..."
        Thread {
            val pw = getSharedPreferences("uscript_prefs", MODE_PRIVATE).getString("root_pw", "root") ?: "root"
            val (ok, err) = ScriptInstaller.restartServer(this, ip, pw)
            handler.post {
                stopDots(); connectingText.text = "Connecting"
                if (!ok) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); connectingView.visibility = View.GONE; searchView.visibility = View.VISIBLE; return@post }
                // امسح كاش الـ WebView عشان يقرا السيرفر الجديد مش القديم
                try { webView.clearCache(true); webView.clearHistory(); android.webkit.CookieManager.getInstance().removeAllCookies(null); android.webkit.CookieManager.getInstance().flush() } catch (e: Exception) {}
                // استنى 8080 يقوم بالسيرفر الجديد وادخل - مع timestamp عشان ميجيبش صفحة قديمة من الكاش
                Thread {
                    for (t in 0 until 50) { if (isUPanelOn(8080)) break; Thread.sleep(300) }
                    handler.post { panelPort = 8080; openPanel() }
                }.start()
            }
        }.start()
    }
    // افتح البانل على طول: http://IP:8080 - من غير Enjoy طويل
    private fun openPanel() {
        // مفيش موسيقى للبانل - اكتفينا بموسيقى الانترو بس
        barAnim?.cancel(); stopDots()
        panelPort = 8080
        fadeTo(enjoyView, listOf(connectingView)); showEnjoy()
    }
    private fun startBarAnim() {
        barAnim?.cancel()
        barAnim = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1600; repeatCount = android.animation.ValueAnimator.INFINITE; repeatMode = android.animation.ValueAnimator.REVERSE
            addUpdateListener { barFill.translationX = (it.animatedValue as Float) * dp(220) }
            start()
        }
    }
    private fun showEnjoy() {
        // شاشة الترحيب: اللوجو يظهر بأنيميشن ترحيب مختلف (نبضة) - مش بريق الفضة
        logoForFade.visibility = View.VISIBLE
        welcomeAnim(logoForFade)
        handler.postDelayed({
        // Enjoy في مستطيل زجاجي لامع (مش جلوسي أسود) - كبير وواضح
            val enjoyBox = TextView(this).apply { text = "Enjoy Ur Premium Experience"; textSize = 32f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#66FFFFFF"), Color.parseColor("#18FFFFFF"))).apply { cornerRadius = dp(24).toFloat(); setStroke(dp(2), Color.parseColor("#BBFFFFFF")) }; setPadding(dp(24), dp(36), dp(24), dp(36)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(20); rightMargin = dp(20) } }
            enjoyView.addView(enjoyBox)
            handler.postDelayed({
                val outE = AlphaAnimation(1f, 0f).apply { duration = 1000 }; enjoyView.startAnimation(outE); enjoyView.visibility = View.GONE
                fadeInView(webView)
                webView.loadUrl("http://$ip:$panelPort/?t=" + System.currentTimeMillis())
            }, 2500)
        }, 2200)
    }
}
