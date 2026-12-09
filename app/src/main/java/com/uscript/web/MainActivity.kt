// نسخة خاصة: خلفية + زراير أزرق بترولي / سماوي - مفيش موف - الترحيب واللوجوهات زي ما هما
// U-Panel Control Ur Enigma - الشاشات الجديدة بالكامل
// 1) Splash: اللوجو الجديد + By Eng Ahmed Abdel Moaty تحت خالص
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
import android.view.animation.Animation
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
    private lateinit var phraseText: TextView
    private lateinit var cardPhraseText: TextView
    private val cardDots = mutableListOf<View>()
    private var cardPhraseIdx = 0
    private var dotIdx = 0
    private var phrasesActive = false
    private var phraseIdx = 0
    private lateinit var enjoyView: LinearLayout
    private lateinit var webView: WebView
    private lateinit var btnSearch: View
    private lateinit var resultsBox: LinearLayout
    private lateinit var resultsScroll: ScrollView
    private lateinit var btnConnect: View
    private lateinit var threeBtns: LinearLayout
    private lateinit var connectingText: TextView
    private lateinit var barFill: View
    private var barWaveAnim: android.animation.ValueAnimator? = null
    private lateinit var logoForFade: LinearLayout
        private lateinit var splashLogo: LinearLayout
    private lateinit var searchLogo: LinearLayout
    private lateinit var splashT1: TextView
    private lateinit var splashT2: TextView
    private lateinit var splashCredit: TextView
    private var selectedIp: String? = null
    private var selectedCard: LinearLayout? = null
    private var ip = ""
    private var panelPort = 8080
    private var devicePassword = "root" // نسخة خاصة: باسورد ثابت root - مفيش كتابة باسورد
    private lateinit var passwordInput: EditText
    private lateinit var passwordWrap: FrameLayout
    private var barAnim: android.animation.ValueAnimator? = null
    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    // ستايل كل الزراير: أسود لامع glossy black، مستطيل بحواف دائرية كاملة (كبسولة)، لمعة زجاج من فوق، حدود أسود رفيع، ظل أسود متوهج
    private fun glassBox(): GradientDrawable = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#14FFFFFF"), Color.parseColor("#05FFFFFF"))).apply { cornerRadius = dp(100).toFloat(); setStroke(dp(1), Color.parseColor("#88FFFFFF")) }
    private fun glassSelected(): GradientDrawable = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#8A8A8A"), Color.parseColor("#2A2A2A"), Color.parseColor("#000000"))).apply { cornerRadius = dp(100).toFloat(); setStroke(dp(2), Color.parseColor("#000000")) }
    // زرار البحث بس: مستطيل جلوسي موف غامق مايل للسواد - مش فاتح
    private fun flatBtn(text: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            this.text = text; textSize = 16f; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#FF0A2A4A"), Color.parseColor("#FF0E3A5A"), Color.parseColor("#FF000000"))).apply { cornerRadius = dp(12).toFloat(); setStroke(dp(1), Color.parseColor("#FF062033")) }
            setPadding(dp(12), dp(18), dp(12), dp(18))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(56)).apply { topMargin = dp(8); bottomMargin = dp(8) }
            setOnClickListener { onClick() }
        }
    }
    // كل الزراير بنفس الستايل: مستطيل جلوسي موف غامق مايل للسواد - مش فاتح
    private fun glassBtn(text: String, gloss: Float = 0.7f, onClick: () -> Unit): View {
        val wrap = FrameLayout(this).apply { layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(56)).apply { topMargin = dp(8); bottomMargin = dp(8) }; clipToOutline = true; elevation = dp(6).toFloat() }
        wrap.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#FF0A2A4A"), Color.parseColor("#FF0E3A5A"), Color.parseColor("#FF000000"))).apply { cornerRadius = dp(12).toFloat(); setStroke(dp(1), Color.parseColor("#FF062033")) }
        val shine = View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#44FFFFFF"), Color.parseColor("#00FFFFFF"))).apply { cornerRadii = floatArrayOf(dp(12).toFloat(), dp(12).toFloat(), dp(12).toFloat(), dp(12).toFloat(), 0f, 0f, 0f, 0f) }
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(28)).apply { gravity = Gravity.TOP }
            alpha = gloss
        }
        val btn = Button(this).apply { this.text = text; textSize = 16f; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; background = null; setPadding(dp(12), dp(18), dp(12), dp(18)); layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT) }
        wrap.setOnTouchListener { _, ev ->
            when (ev.action) {
                android.view.MotionEvent.ACTION_DOWN -> { shine.alpha = 1f; wrap.alpha = 0.8f; true }
                android.view.MotionEvent.ACTION_UP -> { shine.alpha = gloss; wrap.alpha = 1f; onClick(); true }
                android.view.MotionEvent.ACTION_CANCEL -> { shine.alpha = gloss; wrap.alpha = 1f; true }
                else -> false
            }
        }
        btn.isClickable = false; btn.isFocusable = false
        wrap.addView(shine); wrap.addView(btn)
        return wrap
    }

    // أنيميشن الترحيب (مختلف عن بريق الفضة): نبضة تكبير ناعمة
    private fun welcomeAnim(target: View) {
        target.animate().scaleX(1.06f).scaleY(1.06f).setDuration(600).withEndAction {
            target.animate().scaleX(1f).scaleY(1f).setDuration(600).withEndAction {
                target.animate().scaleX(1.03f).scaleY(1.03f).setDuration(400).withEndAction { target.animate().scaleX(1f).scaleY(1f).setDuration(400).start() }.start()
            }.start()
        }.start()
    }
    // لوجو Enigma2: سداسي أسود لامع بتمويجة موف نارية + Glass Shine - نفس الصورة في الشاشتين
    private fun enigmaLogo(sizeDp: Int): ImageView = ImageView(this).apply {
        setImageResource(R.drawable.enigma2_logo)
        scaleType = ImageView.ScaleType.FIT_CENTER
        layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply { gravity = Gravity.CENTER }
    }
    // حامل لوجو Enigma2 في التلت الأخير: بياخد المساحة الفاضية ويثبّت اللوجو تحت في النص - نفس المقاس (95) في كل الشاشات
    private fun enigmaLogoBottom(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        addView(enigmaLogo(95).apply { (layoutParams as LinearLayout.LayoutParams).apply { bottomMargin = dp(16) } })
    }
    // اللوجو الجديد: صورة واحدة - U فضي + مثلث تشغيل + مدار + U-PANEL Smart Control - من غير فريم
    // ملف الصورة: res/drawable/upanel_logo.png (شفاف)
    private fun logoView(big: Boolean = true, staged: Boolean = false, hideSubtitle: Boolean = false, fire: Boolean = false): LinearLayout {
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.upanel_logo)
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
            layoutParams = LinearLayout.LayoutParams(dp(if (big) 280 else 230), LinearLayout.LayoutParams.WRAP_CONTENT).apply { gravity = Gravity.CENTER }
        }
        wrap.addView(logo)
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
        // خلفية واحدة بس: بنشيل خلفية الويندو عشان متبقاش طبقتين فوق بعض
        window.setBackgroundDrawable(null)
        root = FrameLayout(this).apply {
            // خلفية واحدة: أسود + بقع متشابكة ناعمة - بقع كبيرة وشفافة عشان ملهاش حافة دايرة تبان كمستطيل
            background = android.graphics.drawable.BitmapDrawable(resources, android.graphics.Bitmap.createBitmap(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels, android.graphics.Bitmap.Config.ARGB_8888).also { bmp ->
                val c = android.graphics.Canvas(bmp); c.drawColor(Color.BLACK)
                fun blob(cx: Float, cy: Float, r: Float, col: Int) { val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { shader = android.graphics.RadialGradient(cx, cy, r, intArrayOf(col, Color.TRANSPARENT), floatArrayOf(0f, 1f), android.graphics.Shader.TileMode.CLAMP) }; c.drawCircle(cx, cy, r, p) }
                val w = bmp.width.toFloat(); val h = bmp.height.toFloat()
                blob(w * 0.10f, h * 0.60f, w * 1.30f, Color.parseColor("#4D0E4A6B"))
                blob(w * 0.90f, h * 0.50f, w * 1.30f, Color.parseColor("#3D00B8D4"))
                blob(w * 0.50f, h * 0.70f, w * 1.10f, Color.parseColor("#3D87CEEB"))
            }).apply { gravity = android.view.Gravity.FILL }
        }
        // معايرة قياسية: قمة لوجو U-Panel على ارتفاع 20% من الشاشة في كل الشاشات - نفس الرقم مش وزن
        val logoTopPx = (resources.displayMetrics.heightPixels * 0.20).toInt()
        fun topSpacer(): View = View(this).apply { layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (logoTopPx - dp(16)).coerceAtLeast(0)) }  // ناقص بادينج الشاشة (16) عشان القمة تطلع 20% بالظبط
        // ===== 1) Splash: أول شاشة =====
        splashView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setBackgroundColor(Color.TRANSPARENT); setPadding(dp(16), dp(16), dp(16), dp(16)) }.also { splash ->
            splashLogo = logoView(true, staged = true, fire = true)
            splash.addView(topSpacer())
            splash.addView(splashLogo, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { gravity = Gravity.CENTER_HORIZONTAL })
            // الجملة لازقة في اللوجو: YOUR DEVICE, YOUR RULES - مايلة - فونت مناسب لحجم اللوجو
            val sloganWrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) } }
            val slogan1 = TextView(this).apply { text = "YOUR DEVICE,"; textSize = 20f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT_BOLD, android.graphics.Typeface.BOLD_ITALIC); setShadowLayer(dp(6).toFloat(), 0f, 0f, Color.parseColor("#AA00C8FF")) }
            val slogan2 = TextView(this).apply { text = "YOUR RULES"; textSize = 20f; setTextColor(Color.parseColor("#FF00C8FF")); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT_BOLD, android.graphics.Typeface.BOLD_ITALIC); setShadowLayer(dp(6).toFloat(), 0f, 0f, Color.parseColor("#AA00B8D4")) }
            sloganWrap.addView(slogan1); sloganWrap.addView(slogan2)
            splash.addView(sloganWrap)
            // العصاية المدببة: عمود رفيع + سن مدبب من اليمين - مش سهم
            val stickRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutParams = LinearLayout.LayoutParams(dp(200), dp(8)).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(8) } }
            val stickShaft = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor("#FF00C8FF"), Color.parseColor("#FF00B8D4"), Color.parseColor("#FF87CEEB"))); layoutParams = LinearLayout.LayoutParams(0, dp(3), 1f) }
            val stickTip = ImageView(this).apply { layoutParams = LinearLayout.LayoutParams(dp(14), dp(8)); setImageBitmap(android.graphics.Bitmap.createBitmap(dp(14), dp(8), android.graphics.Bitmap.Config.ARGB_8888).also { bmp -> val c = android.graphics.Canvas(bmp); val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF87CEEB") }; val path = android.graphics.Path().apply { moveTo(0f, 0f); lineTo(bmp.width.toFloat(), bmp.height / 2f); lineTo(0f, bmp.height.toFloat()); close() }; c.drawPath(path, p) }) }
            stickRow.addView(stickShaft); stickRow.addView(stickTip)
            splash.addView(stickRow)
            // مسافة مرنة تحت اللوجو تدفع لوجو Enigma2 ومربع by Eng لتحت زي ما هما
            splash.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f) })
            // اسمك: مربع زجاجي فقط - مش زرار: مستطيل شفاف بحواف صغيرة، من غير كبسولة ولا لمعة زرار
            val credit = TextView(this).apply { text = "By Eng Ahmed Abdel Moaty"; textSize = 13f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#12FFFFFF"), Color.parseColor("#05FFFFFF"))).apply { cornerRadius = dp(8).toFloat(); setStroke(dp(1), Color.parseColor("#66FFFFFF")) }; setPadding(dp(10), dp(6), dp(10), dp(6)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT) }
            splashCredit = credit  // By Eng ظاهرة من الأول مع باقي الشاشة
            // لوجو Enigma2 فوق مربع by Eng - في النص ومتناسق معاه
            splash.addView(enigmaLogo(95).apply { (layoutParams as LinearLayout.LayoutParams).apply { bottomMargin = dp(8) } })
            splash.addView(credit)
            // By Eng Ahmed Abdel Moaty بقت هي اللي تحت خالص - مكان زرار Connect القديم (العكس)
        }
        // ===== 2) شاشة البحث =====
        searchView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setBackgroundColor(Color.TRANSPARENT); setPadding(dp(16), dp(16), dp(16), dp(16)); visibility = View.GONE }.also { sv ->
            // اللوجو في نفس مكان الشاشة الأولى بالظبط: قمته على 20% - مش 8%
            sv.addView(topSpacer())
            searchLogo = logoView(true, hideSubtitle = true); sv.addView(searchLogo)  // شاشة البحث: U-Panel بس، من غير Control Ur Enigma
            btnSearch = glassBtn("🔍  Search for Device", gloss = 0.5f) { startSearch() }
            sv.addView(btnSearch)
            // مستطيل الباسورد - طبقة واحدة بس زي زرار البحث بالظبط: الخلفية على الـ Wrap نفسه، والـ Row جواه شفاف
            // عشان ميبقاش مستطيلين فوق بعض ولا شريط فاتح مقطوع
            devicePassword = getSharedPreferences("uscript_prefs", MODE_PRIVATE).getString("device_password", "root") ?: "root"
            val passwordWrapLocal = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(56)).apply { topMargin = dp(8); bottomMargin = dp(8) }
                clipToOutline = true; elevation = dp(6).toFloat()
                background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#FF0A2A4A"), Color.parseColor("#FF0E3A5A"), Color.parseColor("#FF000000"))).apply { cornerRadius = dp(12).toFloat(); setStroke(dp(1), Color.parseColor("#FF062033")) }
            }
            passwordWrap = passwordWrapLocal
            val passwordRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(4), dp(14), dp(4))
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            }
            val passwordLabel = TextView(this).apply {
                text = "Password:"; textSize = 16f; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT)
            }
            passwordInput = EditText(this).apply {
                setText(devicePassword)
                setTextColor(Color.WHITE); setHintTextColor(Color.parseColor("#BBBBBB")); textSize = 16f
                inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
                background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#33FFFFFF"), Color.parseColor("#11FFFFFF"))).apply { cornerRadius = dp(8).toFloat(); setStroke(dp(1), Color.parseColor("#66FFFFFF")) }
                setPadding(dp(12), dp(8), dp(12), dp(8))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(12) }
            }
            passwordRow.addView(passwordLabel); passwordRow.addView(passwordInput)
            passwordWrap.addView(passwordRow)
            // اللمعة - نفس لمعة glassBtn بالظبط، ومش بتاخد اللمس عشان الكتابة تشتغل
            val passwordShine = View(this).apply {
                background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#44FFFFFF"), Color.parseColor("#00FFFFFF"))).apply { cornerRadii = floatArrayOf(dp(12).toFloat(), dp(12).toFloat(), dp(12).toFloat(), dp(12).toFloat(), 0f, 0f, 0f, 0f) }
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(28)).apply { gravity = Gravity.TOP }
                alpha = 0.5f; isClickable = false; isFocusable = false
            }
            passwordWrap.addView(passwordShine)
            sv.addView(passwordWrap)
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
            val b1 = glassBtn("Enter U-Panel", gloss = 0.3f) { onEnterPanel() }
            val b2 = glassBtn("Share Files with Ur Device") { openFileManager() }
            val b3 = glassBtn("Enter Terminal") { openTerminal() }
            threeBtns.addView(b1); threeBtns.addView(b2); threeBtns.addView(b3)
            // فوق الكارت: Start Ur Enigma Experience - يظهر مع الكارت لما تختار جهاز
            val startLabel = TextView(this).apply { text = "Start Ur Enigma Experience"; textSize = 20f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; visibility = View.GONE }
            sv.addView(startLabel)
            threeBtns.tag = startLabel
            sv.addView(threeBtns)
            val searchBottom = enigmaLogoBottom(); searchBottom.minimumHeight = dp(135)  // الشاشة دي بس: مساحة ثابتة للوجو السفلي - الكارت ميغطيش عليه
            sv.addView(searchBottom)  // لوجو Enigma2 في التلت الأخير تحت - بنفس مقاس الشاشة الأولى
        }
        // ===== 3) شاشة Connecting: مستطيل زجاجي + connecting واضح + بار جلوسي اسود لامع =====
        connectingView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setBackgroundColor(Color.TRANSPARENT); visibility = View.GONE }.also { cv ->  // نفس الخلفية الموحدة - من غير خلفية خاصة
            val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#1AFFFFFF"), Color.parseColor("#08FFFFFF"))).apply { cornerRadius = dp(24).toFloat(); setStroke(dp(1), Color.parseColor("#88FFFFFF")) }; setPadding(dp(20), dp(22), dp(20), dp(22)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(32); rightMargin = dp(32) } }
            connectingText = TextView(this).apply { text = "Connecting"; textSize = 22f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD }
            // بار زجاجي أسود - كبسولة بيضاوية زي الصورة: حواف لامعة + لمعة زجاج من فوق
            val barBg = FrameLayout(this).apply { background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(Color.parseColor("#000000")); setStroke(dp(2), Color.parseColor("#666666")) }; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(28)).apply { topMargin = dp(14) } }
            barFill = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#FF00C8FF"), Color.parseColor("#87CEEB"), Color.parseColor("#2563EB"), Color.parseColor("#0A1A4A"))).apply { cornerRadius = dp(12).toFloat(); setStroke(dp(1), Color.parseColor("#88FFFFFF")) }; layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT); pivotX = 0f; scaleX = 0f }
            // لمعة الزجاج على البار - شريط أبيض شفاف فوق
            val barShine = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#AAFFFFFF"), Color.parseColor("#33FFFFFF"), Color.parseColor("#00FFFFFF"))).apply { cornerRadius = dp(12).toFloat() }; layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(10)).apply { gravity = Gravity.TOP } }
            val barWave = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor("#0000C8FF"), Color.parseColor("#FF00C8FF"), Color.parseColor("#FF87CEEB"), Color.parseColor("#FF2563EB"), Color.parseColor("#0000C8FF"))); alpha = 0.55f; layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT) }
            barBg.addView(barFill); barBg.addView(barWave); barBg.addView(barShine)
            barWave.post { barWaveAnim = android.animation.ValueAnimator.ofFloat(-dp(320).toFloat(), dp(320).toFloat()).apply { duration = 1800; repeatCount = android.animation.ValueAnimator.INFINITE; repeatMode = android.animation.ValueAnimator.RESTART; addUpdateListener { barWave.translationX = it.animatedValue as Float }; start() } }
            // الجمل بره المستطيل الشفاف: كبيرة عريضة في التلت الأول من الشاشة فوق
            phraseText = TextView(this).apply { textSize = 26f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; visibility = View.GONE; setShadowLayer(dp(14).toFloat(), 0f, 0f, Color.parseColor("#AA00C8FF")); setPadding(dp(16), 0, dp(16), 0) }
            // توهج ضوئي خفيف ورا الجملة - بتمويجة فوشيا/لبني
            val phraseGlow = View(this).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; gradientType = GradientDrawable.RADIAL_GRADIENT; gradientRadius = dp(220).toFloat(); setColors(intArrayOf(Color.parseColor("#5500C8FF"), Color.parseColor("#2287CEEB"), Color.parseColor("#00000000"))) }; alpha = 0.6f; layoutParams = FrameLayout.LayoutParams(dp(340), dp(180)).apply { gravity = Gravity.CENTER } }
            // خط لامع تحت الجملة - مزيج فوشيا/لبني/أزرق
            val phraseLine = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.parseColor("#0000C8FF"), Color.parseColor("#FF00C8FF"), Color.parseColor("#FF87CEEB"), Color.parseColor("#FF2563EB"), Color.parseColor("#0000C8FF"))).apply { cornerRadius = dp(2).toFloat() }; layoutParams = LinearLayout.LayoutParams(dp(180), dp(3)).apply { gravity = Gravity.CENTER; topMargin = dp(14) } }
            val phraseCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT).apply { gravity = Gravity.CENTER } }
            // جملة صغيرة رمادي فاتح تحت الخط
            val phraseSub = TextView(this).apply { text = "Enjoy Ur Premium Experience"; textSize = 14f; setTextColor(Color.parseColor("#FFBFBFBF")); gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) } }
            phraseCol.addView(phraseText); phraseCol.addView(phraseLine); phraseCol.addView(phraseSub)
            // الخط الرفيع متحرك: نبضة ضوئية بتمويجة موف/أزرق
            phraseLine.post { android.animation.ObjectAnimator.ofFloat(phraseLine, "alpha", 0.45f, 1f, 0.45f).apply { duration = 2200; repeatCount = android.animation.ValueAnimator.INFINITE; repeatMode = android.animation.ValueAnimator.REVERSE; start() } }
            val phraseWrap = FrameLayout(this).apply { layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply { gravity = Gravity.CENTER } }
            phraseWrap.addView(phraseGlow); phraseWrap.addView(phraseCol)
            // جوه الكارت: جملة بتتبدل كل 5 ثواني في نفس المكان - من غير ما الكارت يتحرك
            cardPhraseText = TextView(this).apply { textSize = 15f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; visibility = View.GONE; minimumHeight = dp(24); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(14) } }
            // 3 نقط صغيرة: النشطة منورة موف والباقي مطفي
            val dotsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) } }
            for (i in 0 until 3) {
                val dot = View(this).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#55FFFFFF")) }; layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply { leftMargin = dp(6); rightMargin = dp(6) } }
                cardDots.add(dot); dotsRow.addView(dot)
            }
            // التلت الأخير: لوجو Enigma2 بحامله الموحد - بنفس مقاسه الأصلي - حواليه مساحة فاضية
            val bottomSpacer = enigmaLogoBottom()
            box.addView(connectingText); box.addView(barBg); box.addView(cardPhraseText); box.addView(dotsRow)
            cv.addView(phraseWrap); cv.addView(box); cv.addView(bottomSpacer)
        }
        // ===== 4) Enjoy: لوجو Fade In وبعدين مربع زجاجي كبير =====
        enjoyView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setBackgroundColor(Color.TRANSPARENT); visibility = View.GONE }.also { ev ->
            // مسافة قياسية ثابتة فوق اللوجو: قمته على 20% من الشاشة زي باقي الشاشات بالظبط
            ev.addView(topSpacer())
            logoForFade = logoView(true, hideSubtitle = true, fire = true)  // Enjoy: اللوجو فقط - من غير Control Ur Enigma
            ev.addView(logoForFade)
            ev.addView(enigmaLogoBottom())  // لوجو Enigma2 في التلت الأخير تحت - بنفس مقاس الشاشة الأولى
        }
        // ===== WebView البانل =====
        webView = WebView(this).apply { visibility = View.GONE; settings.javaScriptEnabled = true; settings.domStorageEnabled = true; webViewClient = WebViewClient() }
        root.addView(splashView); root.addView(searchView); root.addView(connectingView); root.addView(enjoyView); root.addView(webView)
        // مفيش شريط تمويجة تاني - الخلفية الوحيدة هي خلفية الـ root اللي فوق، عشان متبقاش خلفيتين على بعض
        setContentView(root)
        // نسخة خاصة: بعد 3 ثواني - مفيش شاشة بحث - اتصال تلقائي من أول شاشة بباسورد root
        devicePassword = "root"
        getSharedPreferences("uscript_prefs", MODE_PRIVATE).edit().putString("device_password", "root").apply()
        handler.postDelayed({ autoConnectFromSplash() }, 3000)
    }
    // ===== نسخة خاصة: اتصال تلقائي من أول شاشة =====
    // 1) يجرب آخر IP محفوظ الأول - لو رد عليه يدخل عليه على طول
    // 2) لو مفيش IP محفوظ أو مردش - سكان سريع للشبكة ويلقط أول Enigma2 يلاقيه
    // 3) لو ملقاش حاجة - يرجع لشاشة البحث اليدوية كـ fallback بس
    private var autoConnecting = false
    private fun autoConnectFromSplash() {
        if (autoConnecting) return
        autoConnecting = true
        devicePassword = "root"
        val savedIp = getSharedPreferences("uscript_prefs", MODE_PRIVATE).getString("ip", "") ?: ""
        Thread {
            var target: String? = null
            if (savedIp.isNotEmpty() && probeEnigma(savedIp) != null) target = savedIp
            if (target == null) {
                val base = subnetBase()
                val myIp = myPhoneIp()
                val gateway = "$base.1"
                val found = java.util.Collections.synchronizedList(mutableListOf<String>())
                val jobs = mutableListOf<Thread>()
                for (i in 1..254) {
                    val host = "$base.$i"
                    if (host == gateway || host == myIp) continue
                    val th = Thread { if (probeEnigma(host) != null) found.add(host) }
                    jobs.add(th); th.start()
                }
                jobs.forEach { it.join(10000) }
                if (found.isNotEmpty()) target = found.sorted().first()
            }
            val finalTarget = target
            handler.post {
                if (finalTarget != null) autoEnterPanel(finalTarget)
                else {
                    autoConnecting = false
                    Toast.makeText(this, "ملقتش جهاز تلقائي - اختار جهازك يدوي", Toast.LENGTH_SHORT).show()
                    fadeTo(searchView, listOf(splashView))
                }
            }
        }.start()
    }
    private fun autoEnterPanel(host: String) {
        // نسخة خاصة: لقينا الجهاز - أول زراير تشوفها هي الـ 3 زراير على طول
        // مفيش دخول تلقائي للبانل - انت اللي تختار
        ip = host; selectedIp = host
        getSharedPreferences("uscript_prefs", MODE_PRIVATE).edit().putString("ip", ip).apply()
        devicePassword = "root"
        autoConnecting = false
        // اخفي كل حاجة بتاعت البحث - واظهر الـ 3 زراير بس
        if (::btnSearch.isInitialized) btnSearch.visibility = View.GONE
        if (::passwordWrap.isInitialized) passwordWrap.visibility = View.GONE
        if (::resultsScroll.isInitialized) resultsScroll.visibility = View.GONE
        if (::btnConnect.isInitialized) btnConnect.visibility = View.GONE
        threeBtns.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(40) }
        (threeBtns.tag as? TextView)?.let { it.visibility = View.VISIBLE; fadeInView(it) }
        fadeTo(searchView, listOf(splashView, connectingView))
        fadeInView(threeBtns)
        Toast.makeText(this, "Connected to $ip", Toast.LENGTH_SHORT).show()
    }

    private fun startSearch() {
        (btnSearch as? FrameLayout)?.let { fl -> (fl.getChildAt(1) as? Button)?.text = "🔍  Searching..." }
        btnSearch.isEnabled = false
        resultsBox.removeAllViews()
        resultsScroll.visibility = View.GONE
        // الزرار نفسه بيقول Searching... - مفيش كلمة Searching ولا بار متحرك تحته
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
                (btnSearch as? FrameLayout)?.let { fl -> (fl.getChildAt(1) as? Button)?.text = "✅  Search Done" }; btnSearch.isEnabled = true
                // انتهى البحث: الزرار بيتحول لـ Search Done + النتايج تظهر في المستطيل الزجاجي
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
    private fun saveDevicePassword() {
        val p = if (::passwordInput.isInitialized) passwordInput.text.toString().ifEmpty { "root" } else devicePassword
        devicePassword = p
        getSharedPreferences("uscript_prefs", MODE_PRIVATE).edit().putString("device_password", p).apply()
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
            saveDevicePassword()
            selectedIp = host; ip = host
            selectedCard?.background = glassBox()
            card.background = glassSelected(); check.text = "✓"
            selectedCard = card
            getSharedPreferences("uscript_prefs", MODE_PRIVATE).edit().putString("ip", ip).apply()
            // الاتصال بالباسورد خلص في شاشة البحث - اخفي مستطيل الباسورد مع البحث، ميظهرش في شاشة الاختيارات
            val out2 = AlphaAnimation(1f, 0f).apply { duration = 900 }; btnSearch.startAnimation(out2); btnSearch.visibility = View.GONE
            val outR = AlphaAnimation(1f, 0f).apply { duration = 900 }; resultsScroll.startAnimation(outR); resultsScroll.visibility = View.GONE
            if (::passwordWrap.isInitialized) { val outP = AlphaAnimation(1f, 0f).apply { duration = 900 }; passwordWrap.startAnimation(outP); passwordWrap.visibility = View.GONE }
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
        saveDevicePassword()
        // Connect يختفي وتظهر 3 زراير - واخفي مستطيل الباسورد، الاتصال خلص في شاشة البحث
        if (::passwordWrap.isInitialized) passwordWrap.visibility = View.GONE
        val out = AlphaAnimation(1f, 0f).apply { duration = 900 }; btnConnect.startAnimation(out); btnConnect.visibility = View.GONE
        threeBtns.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(40) }
        fadeInView(threeBtns)
        getSharedPreferences("uscript_prefs", MODE_PRIVATE).edit().putString("ip", ip).apply()
        Toast.makeText(this, "Connected to $ip", Toast.LENGTH_SHORT).show()
    }
    private fun openFileManager() {
        val i = Intent(this, FileManagerActivity::class.java); i.putExtra("ip", ip); i.putExtra("password", devicePassword); startActivity(i)
    }
    private fun openTerminal() {
        val i = Intent(this, TerminalActivity::class.java); i.putExtra("ip", ip); i.putExtra("password", devicePassword); startActivity(i)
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
        startBarAnim(); startDots(); startPhrases(); startCardPhrases()
        connectingText.text = "Restarting Server..."
        Thread {
            // الباسورد من شاشة البحث - device_password، مش root_pw القديم
            // لو شاشة الاختيارات رجعت تاني، المستطيل بيكون اتخفى بس القيمة محفوظة في devicePassword
            val pw = devicePassword.ifEmpty { getSharedPreferences("uscript_prefs", MODE_PRIVATE).getString("device_password", "root") ?: "root" }
            val (ok, err) = ScriptInstaller.installWithError(this, ip, pw) {}
            handler.post {
                stopDots(); phrasesActive = false; connectingText.text = "Connecting"
                if (!ok) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); connectingView.visibility = View.GONE; searchView.visibility = View.VISIBLE; if (::passwordWrap.isInitialized) passwordWrap.visibility = View.VISIBLE; return@post }
                // امسح كاش الـ WebView عشان يقرا السيرفر الجديد مش القديم
                try { webView.clearCache(true); webView.clearHistory(); android.webkit.CookieManager.getInstance().removeAllCookies(null); android.webkit.CookieManager.getInstance().flush() } catch (e: Exception) {}
                // استنى 8080 يقوم بالسيرفر الجديد وادخل - مع timestamp عشان ميجيبش صفحة قديمة من الكاش
                Thread {
                    for (t in 0 until 40) { if (isUPanelOn(8080)) break; Thread.sleep(150) }
                    handler.post { panelPort = 8080; openPanel() }
                }.start()
            }
        }.start()
    }
    // افتح البانل على طول: http://IP:8080 - من غير Enjoy طويل
    private fun openPanel() {
        // مفيش موسيقى للبانل - اكتفينا بموسيقى الانترو بس
        barAnim?.cancel(); barWaveAnim?.cancel(); stopDots(); phrasesActive = false
        panelPort = 8080
        fadeTo(enjoyView, listOf(connectingView)); showEnjoy()
    }
    // جمل Connecting: جملة ورا جملة في نفس المكان - fade in ثم fade out
    private val connectPhrases = listOf("Control Ur Enigma with\nU-Panel", "Live Ur Enigma life\nwith Intelligence", "Enrich Ur Excitement\nwith Enigma")
    private fun startPhrases() {
        phrasesActive = true; phraseIdx = 0; cyclePhrase()
    }
    private fun cyclePhrase() {
        if (!phrasesActive) { phraseText.visibility = View.GONE; return }
        phraseText.text = connectPhrases[phraseIdx % connectPhrases.size]
        phraseText.visibility = View.VISIBLE
        val fadeIn = android.view.animation.AnimationSet(true).apply {
            addAnimation(android.view.animation.AlphaAnimation(0f, 1f).apply { duration = 1600 })
            addAnimation(android.view.animation.ScaleAnimation(0.94f, 1f, 0.94f, 1f, android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f, android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f).apply { duration = 1600 })
        }
        phraseText.startAnimation(fadeIn)
        handler.postDelayed({
            if (!phrasesActive) return@postDelayed
            val fadeOut = android.view.animation.AnimationSet(true).apply {
                addAnimation(android.view.animation.AlphaAnimation(1f, 0f).apply { duration = 1600 })
                addAnimation(android.view.animation.ScaleAnimation(1f, 0.97f, 1f, 0.97f, android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f, android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f).apply { duration = 1600 })
            }
            phraseText.startAnimation(fadeOut)
            handler.postDelayed({ phraseIdx++; cyclePhrase() }, 1600)
        }, 4200)
    }
    // جمل الكارت: كل جملة 5 ثواني بأنيميشن بطيء - في نفس المكان من غير ما الكارت يتحرك
    private val cardPhrases = listOf("Starting U-Panel...", "Enjoy Ur Premium Experience...")
    private fun startCardPhrases() {
        cardPhraseIdx = 0; dotIdx = 0; cycleCardPhrase(); cycleDots()
    }
    private fun cycleCardPhrase() {
        if (!phrasesActive) { cardPhraseText.visibility = View.GONE; return }
        cardPhraseText.text = cardPhrases[cardPhraseIdx % cardPhrases.size]
        cardPhraseText.visibility = View.VISIBLE
        cardPhraseText.startAnimation(android.view.animation.AnimationSet(true).apply {
            addAnimation(android.view.animation.AlphaAnimation(0f, 1f).apply { duration = 1200 })
            addAnimation(android.view.animation.ScaleAnimation(0.95f, 1f, 0.95f, 1f, android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f, android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f).apply { duration = 1200 })
        })
        handler.postDelayed({
            if (!phrasesActive) return@postDelayed
            cardPhraseText.startAnimation(android.view.animation.AnimationSet(true).apply {
                addAnimation(android.view.animation.AlphaAnimation(1f, 0f).apply { duration = 1200 })
                addAnimation(android.view.animation.ScaleAnimation(1f, 0.97f, 1f, 0.97f, android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f, android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f).apply { duration = 1200 })
            })
            handler.postDelayed({ cardPhraseIdx++; cycleCardPhrase() }, 1200)
        }, 2600)
    }
    // النقط التلاتة: النشطة منورة موف والباقي مطفي - بتلف ورا بعض
    private fun cycleDots() {
        if (!phrasesActive) return
        for (i in cardDots.indices) {
            cardDots[i].background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (i == dotIdx % 3) Color.parseColor("#FF00C8FF") else Color.parseColor("#55FFFFFF")) }
            cardDots[i].clearAnimation()
            if (i == dotIdx % 3) cardDots[i].startAnimation(android.view.animation.AlphaAnimation(0.5f, 1f).apply { duration = 600; repeatCount = android.view.animation.Animation.INFINITE; repeatMode = android.view.animation.Animation.REVERSE })
        }
        handler.postDelayed({ dotIdx++; cycleDots() }, 1500)
    }
    private fun startBarAnim() {
        barAnim?.cancel()
        barAnim = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2200; repeatCount = android.animation.ValueAnimator.INFINITE; repeatMode = android.animation.ValueAnimator.RESTART
            addUpdateListener { barFill.scaleX = (it.animatedValue as Float) }
            start()
        }
    }
    private fun showEnjoy() {
        // شاشة الترحيب: اللوجو يظهر بأنيميشن ترحيب مختلف (نبضة) - مش بريق الفضة
        logoForFade.visibility = View.VISIBLE
        welcomeAnim(logoForFade)
        handler.postDelayed({
        // Enjoy في مستطيل زجاجي لامع (مش جلوسي أسود) - كبير وواضح
            // Enjoy: مستطيل زجاجي - نجمة شمال ★ + الكلام في النص + نجمة يمين ★ - على مسافات متساوية
            val enjoyBox = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#14FFFFFF"), Color.parseColor("#05FFFFFF"))).apply { cornerRadius = dp(24).toFloat(); setStroke(dp(1), Color.parseColor("#88FFFFFF")) }; setPadding(dp(24), dp(20), dp(24), dp(20)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(20); rightMargin = dp(20) } }
            fun star(): TextView = TextView(this).apply { text = "★"; textSize = 22f; setTextColor(Color.parseColor("#FFD700")); gravity = Gravity.CENTER; setShadowLayer(dp(3).toFloat(), 0f, dp(2).toFloat(), Color.parseColor("#AA000000")); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(12); rightMargin = dp(12) } }
            val enjoyText = TextView(this).apply { text = "Enjoy Ur Premium Experience"; textSize = 22f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) }
            enjoyBox.addView(star()); enjoyBox.addView(enjoyText); enjoyBox.addView(star())
            enjoyView.addView(enjoyBox, 2)  // بعد المسافة واللوجو وقبل حامل لوجو Enigma2 - اللوجو السفلي يفضل مكانه
            handler.postDelayed({
                val outE = AlphaAnimation(1f, 0f).apply { duration = 600 }; enjoyView.startAnimation(outE); enjoyView.visibility = View.GONE
                fadeInView(webView)
                webView.loadUrl("http://$ip:$panelPort/?t=" + System.currentTimeMillis())
            }, 1500)
        }, 1200)
    }
}
