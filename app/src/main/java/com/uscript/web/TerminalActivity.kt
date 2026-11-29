// U-Panel NEW LOOK: اسود رخامي جلوسي + U رمادي معدني + كروت زجاجية - مفيش وردي/احمر
package com.uscript.web

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import java.io.InputStream
import java.io.OutputStream
import java.net.Socket
import java.util.concurrent.ConcurrentLinkedQueue

class TerminalActivity : AppCompatActivity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var outView: TextView
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var statusView: TextView
    private lateinit var savedBox: LinearLayout
    private var socket: Socket? = null
    private var sockIn: InputStream? = null
    private var sockOut: OutputStream? = null
    private var ip = ""
    private var connected = false
    private val handler = Handler(Looper.getMainLooper())
    private val history = mutableListOf<String>()
    private var histIdx = -1
    private val sb = StringBuilder()

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun glassBg(): GradientDrawable = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#2A2A2A"), Color.parseColor("#0A0A0A"), Color.parseColor("#000000"))).apply { cornerRadius = dp(16).toFloat(); setStroke(dp(1), Color.parseColor("#80FFFFFF")) }
    // زرار جلوسي اسود - بيلمع عند الدوس عليه
    // ستايل موحد - طبقة واحدة مش زرارين فوق بعض:
    // الخلفية طبقة واحدة أسود لامع كبسولة، واللمعة فوق بس وحوافها من فوق بس (من تحت مربعة) - فمفيش قوس تاني جوه الزرار
    // الظل اتشال كـ View منفصل - بقى elevation عشان ميعملش حافة تانية تحت الزرار
    private fun glossyBtn(text: String, weight: Float = 1f, bigSymbol: Boolean = false, onClick: () -> Unit): View {
        val wrap = FrameLayout(this).apply { layoutParams = LinearLayout.LayoutParams(0, dp(44), weight).apply { leftMargin = dp(4); rightMargin = dp(4) }; clipToOutline = true; elevation = dp(9).toFloat() }
        wrap.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#5A5A5A"), Color.parseColor("#1A1A1A"), Color.parseColor("#000000"))).apply { cornerRadius = dp(100).toFloat(); setStroke(dp(1), Color.parseColor("#000000")) }
        // لمعة زجاج من فوق بس: حواف دائرية فوق، ومربعة تحت - عشان متعملش قوس تاني جوه الزرار
        val shine = View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#CCFFFFFF"), Color.parseColor("#00FFFFFF"))).apply { cornerRadii = floatArrayOf(dp(100).toFloat(), dp(100).toFloat(), dp(100).toFloat(), dp(100).toFloat(), 0f, 0f, 0f, 0f) }
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(20)).apply { gravity = Gravity.TOP }
        }
        val btn = Button(this).apply { this.text = text; textSize = if (bigSymbol) 20f else 11f; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; background = null; setPadding(dp(4), dp(6), dp(4), dp(6)); layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT); setShadowLayer(dp(3).toFloat(), dp(1).toFloat(), dp(2).toFloat(), Color.parseColor("#AA000000")) }
        wrap.setOnTouchListener { _, e -> when (e.action) { android.view.MotionEvent.ACTION_DOWN -> { shine.alpha = 1f; wrap.alpha = 0.8f; true }; android.view.MotionEvent.ACTION_UP -> { shine.alpha = 0.7f; wrap.alpha = 1f; onClick(); true }; android.view.MotionEvent.ACTION_CANCEL -> { shine.alpha = 0.7f; wrap.alpha = 1f; true }; else -> false } }
        btn.isClickable = false; btn.isFocusable = false
        val bottomEdge = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#00000000"), Color.parseColor("#88000000"))).apply { cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, dp(100).toFloat(), dp(100).toFloat(), dp(100).toFloat(), dp(100).toFloat()) }; layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(14)).apply { gravity = Gravity.BOTTOM } }
        wrap.addView(shine); wrap.addView(bottomEdge); wrap.addView(btn)
        return wrap
    }
    private fun glossyBtnFixed(text: String, widthDp: Int, bigSymbol: Boolean = false, onClick: () -> Unit): View {
        val b = glossyBtn(text, 0f, bigSymbol, onClick)
        b.layoutParams = LinearLayout.LayoutParams(dp(widthDp), dp(44)).apply { leftMargin = dp(4); rightMargin = dp(4) }
        return b
    }

    // مستطيل زجاجي بيتلف حوالين أي صف زراير
    private fun glassRow(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = glassBg(); setPadding(dp(8), dp(8), dp(8), dp(8))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6); bottomMargin = dp(6) }
        }
    }

    // ===== تيرمينال حقيقي: مخزن سطور + مفسر ANSI (ألوان + حركة كرسر + مسح) =====
    private data class TermCell(var ch: Char = ' ', var fg: Int = -1) // fg=-1 يعني اللون الافتراضي بتاع الثيم
    private val termCols = 80
    private val termLines = mutableListOf<MutableList<TermCell>>() // سطور الشاشة
    private var termCx = 0; private var termCy = 0
    private var termFg = -1 // لون الكتابة الحالي (-1 = افتراضي)
    private var termBold = false
    private var termPending = "" // باقي تسلسل ESC اتقطع بين قرايتين
    private var termBg = Color.BLACK; private var termDefaultFg = Color.WHITE
    // ألوان ANSI الـ 16
    private fun ansiColor(n: Int): Int = when (n) {
        0 -> Color.parseColor("#000000"); 1 -> Color.parseColor("#CC0000"); 2 -> Color.parseColor("#00AA00"); 3 -> Color.parseColor("#CCCC00")
        4 -> Color.parseColor("#0000CC"); 5 -> Color.parseColor("#CC00CC"); 6 -> Color.parseColor("#00AAAA"); 7 -> Color.parseColor("#CCCCCC")
        8 -> Color.parseColor("#555555"); 9 -> Color.parseColor("#FF5555"); 10 -> Color.parseColor("#55FF55"); 11 -> Color.parseColor("#FFFF55")
        12 -> Color.parseColor("#5555FF"); 13 -> Color.parseColor("#FF55FF"); 14 -> Color.parseColor("#55FFFF"); 15 -> Color.WHITE
        else -> termDefaultFg
    }
    private fun termLine(y: Int): MutableList<TermCell> { while (termLines.size <= y) termLines.add(MutableList(termCols) { TermCell() }); return termLines[y] }
    private fun termPut(ch: Char) {
        if (ch == '\n') { termCy++; termCx = 0; return }
        if (ch == '\r') { termCx = 0; return }
        if (ch == '\b') { if (termCx > 0) termCx--; return }
        if (ch == '\t') { repeat(4) { termPut(' ') }; return }
        if (ch.code < 32) return
        val line = termLine(termCy)
        if (termCx >= termCols) { termCy++; termCx = 0 }
        val l2 = termLine(termCy); if (termCx < l2.size) l2[termCx] = TermCell(ch, if (termBold && termFg in 0..7) termFg + 8 else termFg)
        termCx++
    }
    // يفك تسلسلات ANSI وينفذها: ألوان [..m - حركة كرسر [..H/A/B/C/D - مسح [2J / [K
    private fun termFeed(input: String) {
        var s = termPending + input; termPending = ""
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == 27.toChar()) {
                if (i + 1 >= s.length) { termPending = s.substring(i); break }
                if (s[i+1] != '[') { i += 2; continue } // ESC غير CSI - تجاهله
                var j = i + 2
                while (j < s.length && !(s[j] in 'A'..'Z' || s[j] in 'a'..'z')) j++
                if (j >= s.length) { termPending = s.substring(i); break } // اتقطع - استناه
                val params = s.substring(i + 2, j); val cmd = s[j]
                val nums = if (params.isEmpty()) listOf(0) else params.split(';').map { it.toIntOrNull() ?: 0 }
                when (cmd) {
                    'm' -> { // ألوان
                        var k = 0
                        if (nums.isEmpty() || (nums.size == 1 && nums[0] == 0)) { termFg = -1; termBold = false }
                        while (k < nums.size) {
                            val n = nums[k]
                            when (n) {
                                0 -> { termFg = -1; termBold = false }
                                1 -> termBold = true
                                22 -> termBold = false
                                30,31,32,33,34,35,36,37 -> termFg = n - 30
                                39 -> termFg = -1
                                90,91,92,93,94,95,96,97 -> termFg = n - 90 + 8
                                38 -> { // 256 لون: 38;5;N
                                    if (k + 2 < nums.size && nums[k+1] == 5) { termFg = -2 - nums[k+2]; k += 2 }
                                }
                            }
                            k++
                        }
                    }
                    'H', 'f' -> { val r = (if (nums.size > 0) nums[0] else 1) - 1; val col = (if (nums.size > 1) nums[1] else 1) - 1; termCy = r.coerceAtLeast(0); termCx = col.coerceIn(0, termCols - 1) }
                    'A' -> termCy = (termCy - (if (nums[0] == 0) 1 else nums[0])).coerceAtLeast(0)
                    'B' -> termCy += if (nums[0] == 0) 1 else nums[0]
                    'C' -> termCx = (termCx + (if (nums[0] == 0) 1 else nums[0])).coerceAtMost(termCols - 1)
                    'D' -> termCx = (termCx - (if (nums[0] == 0) 1 else nums[0])).coerceAtLeast(0)
                    'G' -> termCx = ((if (nums[0] == 0) 1 else nums[0]) - 1).coerceIn(0, termCols - 1)
                    'J' -> { if (nums[0] == 2 || nums[0] == 3) { termLines.clear(); termCx = 0; termCy = 0 } }
                    'K' -> { val line = termLine(termCy); for (x in termCx until line.size) line[x] = TermCell() }
                }
                i = j + 1
            } else { termPut(c); i++ }
        }
    }
    private fun termRender() {
        val sp = android.text.SpannableStringBuilder()
        for (line in termLines) {
            var runStart = sp.length; var runFg = -3
            for (cell in line) {
                val fg = when { cell.fg == -1 -> termDefaultFg; cell.fg >= 0 -> ansiColor(cell.fg); cell.fg <= -2 -> ansi256Color(-2 - cell.fg); else -> termDefaultFg }
                if (fg != runFg) { if (sp.length > runStart) sp.setSpan(android.text.style.ForegroundColorSpan(runFg.let { if (it == -3) termDefaultFg else it }), runStart, sp.length, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE); runStart = sp.length; runFg = fg }
                sp.append(cell.ch)
            }
            if (sp.length > runStart) sp.setSpan(android.text.style.ForegroundColorSpan(if (runFg == -3) termDefaultFg else runFg), runStart, sp.length, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            sp.append('\n')
        }
        outView.text = sp
        outView.setBackgroundColor(termBg)
    }
    private fun ansi256Color(n: Int): Int {
        if (n < 16) return ansiColor(n)
        if (n in 16..231) {
            val v = n - 16
            val r = v / 36
            val g = (v % 36) / 6
            val b = v % 6
            val lr = if (r == 0) 0 else 55 + r * 40
            val lg = if (g == 0) 0 else 55 + g * 40
            val lb = if (b == 0) 0 else 55 + b * 40
            return Color.rgb(lr, lg, lb)
        }
        val g = 8 + (n - 232) * 10; return Color.rgb(g, g, g)
    }
    // ===== ثيمات ألوان الشاشة: كل لون شاشة ليه لون فونت مناسب ليه =====
    private data class TermTheme(val name: String, val bg: Int, val fg: Int)
    private val termThemes = listOf(
        TermTheme("Black", Color.BLACK, Color.WHITE),
        TermTheme("Navy", Color.parseColor("#000033"), Color.parseColor("#FFFFFF")),
        TermTheme("Dark Green", Color.parseColor("#003300"), Color.parseColor("#AAFFAA")),
        TermTheme("Maroon", Color.parseColor("#330000"), Color.parseColor("#FFDDDD")),
        TermTheme("Purple", Color.parseColor("#220033"), Color.parseColor("#FFCCFF")),
        TermTheme("Teal", Color.parseColor("#003333"), Color.parseColor("#CCFFFF")),
        TermTheme("Gray", Color.parseColor("#333333"), Color.parseColor("#FFFFFF")),
        TermTheme("White", Color.parseColor("#FFFFFF"), Color.parseColor("#000000")),
        TermTheme("Light Gray", Color.parseColor("#DDDDDD"), Color.parseColor("#000000")),
        TermTheme("Beige", Color.parseColor("#F5E6CC"), Color.parseColor("#331900"))
    )
    private fun applyTermTheme(t: TermTheme) {
        termBg = t.bg; termDefaultFg = t.fg
        prefs.edit().putInt("term_bg", t.bg).putInt("term_fg", t.fg).apply()
        termRender()
        window.decorView.setBackgroundColor(t.bg)
        scroll.setBackgroundColor(t.bg); outView.setBackgroundColor(t.bg)
        input.setTextColor(t.fg); input.setHintTextColor(if (t.bg == Color.WHITE || t.bg == Color.parseColor("#DDDDDD") || t.bg == Color.parseColor("#F5E6CC")) Color.GRAY else Color.parseColor("#888888"))
    }
    private fun append(text: String) {
        handler.post {
            termFeed(text)
            // حافظ على آخر 1000 سطر بس عشان الشاشة متتقلش
            while (termLines.size > 1000) termLines.removeAt(0)
            if (termLines.size > 0 && termCy >= termLines.size) termCy = termLines.size - 1
            termRender()
            scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
        }
    }
    private fun termClear() { termLines.clear(); termCx = 0; termCy = 0; termFg = -1; termBold = false; termRender() }
    private fun savedKey(): String = "saved_cmds"
    private fun loadSaved(): MutableList<Pair<String,String>> {
        val raw = prefs.getString(savedKey(), "") ?: ""
        if (raw.isEmpty()) {
            val defs = listOf("Restart Enigma" to "init 4; sleep 2; init 3", "Restart Server" to "sh /media/hdd/U-Panel/uscript.sh --restart-server", "Free Space" to "df -h", "List HDD" to "ls -lh /media/hdd/", "Backup Channels" to "tar -czf /media/hdd/backup/channels.tar.gz /etc/enigma2/")
            prefs.edit().putString(savedKey(), defs.joinToString("\n") { it.first + "|||" + it.second }).apply()
            return defs.toMutableList()
        }
        return raw.lines().filter { it.contains("|||") }.map { val p = it.split("|||", limit = 2); p[0] to p[1] }.toMutableList()
    }
    private fun saveSaved(list: List<Pair<String,String>>) { prefs.edit().putString(savedKey(), list.joinToString("\n") { it.first + "|||" + it.second }).apply() }
    private fun isDangerous(cmd: String): Boolean {
        val c = cmd.lowercase()
        return c.contains("rm -rf") || c.contains("reboot") || c.contains("format") || c.contains("mkfs") || c.contains(":(){")
    }
    private fun sendCmd(cmd: String) {
        if (cmd.isBlank()) return
        if (isDangerous(cmd)) {
            android.app.AlertDialog.Builder(this).setTitle("Dangerous command").setMessage(cmd + "\n\nAre you sure?").setNegativeButton("Cancel", null).setPositiveButton("Run") { _, _ -> doSend(cmd) }.show()
            return
        }
        doSend(cmd)
    }
    private fun doSend(cmd: String) {
        history.add(0, cmd); histIdx = -1
        append("\n# " + cmd + "\n")
        Thread {
            try { sockOut?.write((cmd + "\r\n").toByteArray(Charsets.UTF_8)); sockOut?.flush() } catch (e: Exception) { append("\n[Not connected]\n") }
        }.start()
        input.setText("")
    }
    private fun refreshSaved() {
        savedBox.removeAllViews()
        val list = loadSaved()
        for ((idx, item) in list.withIndex()) {
            val card = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; background = glassBg(); setPadding(dp(10), dp(10), dp(10), dp(10)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10); bottomMargin = dp(2) } }
            val name = TextView(this).apply { text = item.first + "\n" + item.second; textSize = 12f; setTextColor(Color.WHITE); layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) }
            val play = glossyBtnFixed("▶", 52, true) { sendCmd(item.second) }
            val edit = glossyBtnFixed("✏️", 52, true) { editSaved(idx, item) }
            val del = glossyBtnFixed("🗑️", 52, true) { val l = loadSaved(); l.removeAt(idx); saveSaved(l); refreshSaved() }
            card.addView(name); card.addView(play); card.addView(edit); card.addView(del)
            savedBox.addView(card)
        }
    }
    private fun editSaved(idx: Int, item: Pair<String,String>) {
        val nameIn = EditText(this).apply { setText(item.first) }
        val cmdIn = EditText(this).apply { setText(item.second) }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; addView(nameIn); addView(cmdIn) }
        android.app.AlertDialog.Builder(this).setTitle("Edit saved command").setView(col).setPositiveButton("Save") { _, _ ->
            val l = loadSaved(); l[idx] = nameIn.text.toString() to cmdIn.text.toString(); saveSaved(l); refreshSaved()
        }.setNegativeButton("Cancel", null).show()
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("uscript_prefs", MODE_PRIVATE)
        ip = intent.getStringExtra("ip") ?: prefs.getString("ip", "") ?: ""
        val prefill = intent.getStringExtra("filePath") ?: intent.getStringExtra("initialCommand") ?: ""
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.BLACK); setPadding(dp(12), dp(12), dp(12), dp(12)) }
        statusView = TextView(this).apply { text = "● Connecting $ip:23 root"; ; textSize = 13f; setTextColor(Color.parseColor("#4ADE80")) }
               // تحميل ثيم الشاشة المحفوظ: لون شاشة + لون فونت مناسب ليه
        termBg = prefs.getInt("term_bg", Color.BLACK); termDefaultFg = prefs.getInt("term_fg", Color.WHITE)
        outView = TextView(this).apply { text = "Connecting...\n"; textSize = 13f; setTextColor(termDefaultFg); typeface = android.graphics.Typeface.MONOSPACE; setBackgroundColor(termBg); setPadding(dp(10), dp(10), dp(10), dp(10)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT); minHeight = dp(300) }
        scroll = ScrollView(this).apply { isFillViewport = true; addView(outView); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f) }
        var themeScrollRef: View? = null
        val rowTop = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnClear = glossyBtn("CLEAR") { termClear() }
        val btnReconnect = glossyBtn("RECONNECT") { connect() }
        val btnFiles = glossyBtn("📁 FILES", 1f, true) { val i = android.content.Intent(this@TerminalActivity, FileManagerActivity::class.java); i.putExtra("ip", ip); startActivity(i) }
        val btnColor = glossyBtn("🎨", 1f, true) { val v = themeScrollRef; if (v != null) { v.visibility = if (v.visibility == View.VISIBLE) View.GONE else View.VISIBLE } }
        rowTop.addView(btnClear); rowTop.addView(btnReconnect); rowTop.addView(btnFiles); rowTop.addView(btnColor)
        // ===== قسم الادخال منظم: مربع جلوسي واحد يلم الكتابة + SEND + الزراير - بمسافات مش لازقين =====
        val inputBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = glassBg(); setPadding(dp(10), dp(10), dp(10), dp(10)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10); bottomMargin = dp(10) } }
        val rowInput = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) } }
        input = EditText(this).apply { hint = "Type command..."; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); textSize = 15f; minHeight = dp(48); layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(8) }; background = glassBg(); setPadding(dp(14), dp(14), dp(14), dp(14)); if (prefill.isNotEmpty()) setText(prefill + " ") }
        // SEND = Enter تماما: دوس عليه كأنك دوست Enter - يبعت الأمر + سطر جديد
        val btnSend = Button(this).apply { text = "SEND"; textSize = 11f; maxLines = 1; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD; background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#3A3A3A"), Color.parseColor("#111111"), Color.parseColor("#000000"))).apply { cornerRadius = dp(16).toFloat(); setStroke(dp(1), Color.parseColor("#E8E8E8")) }; setPadding(dp(8), dp(14), dp(8), dp(14)); layoutParams = LinearLayout.LayoutParams(dp(86), LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(4) }; setOnClickListener { sendCmd(input.text.toString()) } }
        // زرار Enter في الكيبورد نفسه = Send
        input.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEND
        input.setOnEditorActionListener { _, actionId, _ -> if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEND) { sendCmd(input.text.toString()); true } else false }
        rowInput.addView(input); rowInput.addView(btnSend)
        // ===== صف زراير الاكشن - بمسافات بينهم =====
        val rowActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val btnUp = glossyBtn("↑", 1f, true) { if (history.isNotEmpty()) { histIdx = (histIdx + 1).coerceAtMost(history.size - 1); input.setText(history[histIdx]) } }
        var savedBoxOuterRef: View? = null
        val btnSaved = glossyBtn("</> Snippets", 1f, true) { val v = savedBoxOuterRef; if (v != null) { if (v.visibility == View.VISIBLE) v.visibility = View.GONE else v.visibility = View.VISIBLE } }
        val btnStar = glossyBtn("⭐ SAVE", 1f, true) { val c = input.text.toString(); if (c.isBlank()) return@glossyBtn; val nameIn = EditText(this@TerminalActivity).apply { hint = "Command name" }; android.app.AlertDialog.Builder(this@TerminalActivity).setTitle("Save command").setView(nameIn).setPositiveButton("Save") { _, _ -> val l = loadSaved(); l.add((if (nameIn.text.isBlank()) c else nameIn.text.toString()) to c); saveSaved(l); refreshSaved() }.setNegativeButton("Cancel", null).show() }
        val btnCtrlC = glossyBtn("CTRL+C") { Thread { try { sockOut?.write(byteArrayOf(3)); sockOut?.flush() } catch (e: Exception) {} }.start() }
        rowActions.addView(btnUp); rowActions.addView(btnStar); rowActions.addView(btnSaved); rowActions.addView(btnCtrlC)
        val savedTitle = TextView(this).apply { text = "Snippets"; textSize = 15f; setTextColor(Color.WHITE); setPadding(dp(2), dp(2), dp(2), dp(8)); layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) }
        // زرار ADD: أضف أي أمر للقايمة ويتحفظ - الاسم + الأمر، ولو فيه أمر مكتوب في صندوق الكتابة يتحط جاهز
        val btnAddSnippet = glossyBtnFixed("➕ ADD", 100, true) {
            val nameIn = EditText(this@TerminalActivity).apply { hint = "Command name" }
            val cmdIn = EditText(this@TerminalActivity).apply { hint = "Command"; setText(input.text.toString()) }
            val col = LinearLayout(this@TerminalActivity).apply { orientation = LinearLayout.VERTICAL; addView(nameIn); addView(cmdIn) }
            android.app.AlertDialog.Builder(this@TerminalActivity).setTitle("Add snippet").setView(col).setPositiveButton("Save") { _, _ ->
                val cmd = cmdIn.text.toString().trim(); if (cmd.isBlank()) { Toast.makeText(this@TerminalActivity, "اكتب الأمر الأول", Toast.LENGTH_SHORT).show(); return@setPositiveButton }
                val l = loadSaved(); l.add((if (nameIn.text.toString().isBlank()) cmd else nameIn.text.toString()) to cmd); saveSaved(l); refreshSaved()
            }.setNegativeButton("Cancel", null).show()
        }
        savedBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(2), dp(4), dp(2), dp(4)) }
        val savedScroll = ScrollView(this).apply { addView(savedBox); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(180)) }
        inputBox.addView(rowInput); inputBox.addView(rowActions)
        // ===== الأوامر المتخزنة في مربع لوحده - مش سايحة على بعضها =====
        val savedBoxOuter = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = glassBg(); setPadding(dp(10), dp(10), dp(10), dp(10)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) } }
        val savedHeader = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT) }
        savedHeader.addView(savedTitle); savedHeader.addView(btnAddSnippet)
        savedBoxOuter.addView(savedHeader); savedBoxOuter.addView(savedScroll)
        savedBoxOuterRef = savedBoxOuter
        // صف ألوان الشاشة: دوس على أي لون - الشاشة تتغير والفونت يتغير للون المناسب ليها
        val themeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6); bottomMargin = dp(6) } }
        val themeLabel = TextView(this).apply { text = ""; textSize = 12f; setTextColor(Color.WHITE); gravity = Gravity.CENTER_VERTICAL; setSingleLine(true); setPadding(dp(2), 0, dp(4), 0); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT) }
        themeRow.addView(themeLabel)
        for (t in termThemes) {
            val dot = View(this).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(t.bg); setStroke(dp(2), if (t.bg == termBg) Color.parseColor("#FFFFFF") else Color.parseColor("#888888")) }
                layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply { leftMargin = dp(3); rightMargin = dp(3) }
                setOnClickListener { applyTermTheme(t); for (i2 in 1 until themeRow.childCount) { val v = themeRow.getChildAt(i2); val th = termThemes[i2 - 1]; v.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(th.bg); setStroke(dp(2), if (th.bg == termBg) Color.parseColor("#FFFFFF") else Color.parseColor("#888888")) } } }
            }
            themeRow.addView(dot)
        }
        // صف أسهم التيرمينال الحقيقي: الأسهم + ESC + TAB - عشان قوايم السكريبت التفاعلية
        val rowArrows = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        fun sendBytes(vararg bs: Byte) { Thread { try { sockOut?.write(bs); sockOut?.flush() } catch (e: Exception) {} }.start() }
        val btnLeft = glossyBtn("←", 1f, true) { sendBytes(27.toByte(), 91.toByte(), 68.toByte()) }
        val btnUp2 = glossyBtn("↑", 1f, true) { sendBytes(27.toByte(), 91.toByte(), 65.toByte()) }
        val btnDown2 = glossyBtn("↓", 1f, true) { sendBytes(27.toByte(), 91.toByte(), 66.toByte()) }
        val btnRight = glossyBtn("→", 1f, true) { sendBytes(27.toByte(), 91.toByte(), 67.toByte()) }
        val btnEsc = glossyBtn("ESC") { sendBytes(27.toByte()) }
        val btnTab = glossyBtn("TAB") { sendBytes(9.toByte()) }
        rowArrows.addView(btnLeft); rowArrows.addView(btnUp2); rowArrows.addView(btnDown2); rowArrows.addView(btnRight); rowArrows.addView(btnEsc); rowArrows.addView(btnTab)
        val themeScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; visibility = View.GONE; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT); addView(themeRow) }
        themeScrollRef = themeScroll
        // صف CLEAR / RECONNECT / FILES / 🎨 جوه مستطيل زجاجي
        rowTop.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        val rowTopGlass = glassRow(); rowTopGlass.addView(rowTop)
        // صف الأسهم جوه مستطيل زجاجي
        rowArrows.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        val rowArrowsGlass = glassRow(); rowArrowsGlass.addView(rowArrows)
        // شاشة التيرمينال جوه مستطيل زجاجي - اللون المختار بيلونها كلها
        val termFrame = FrameLayout(this).apply { background = glassBg(); setPadding(dp(6), dp(6), dp(6), dp(6)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f) }
        scroll.layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        termFrame.addView(scroll)
        // صندوق الكتابة أصلا زجاجي - بنسيبه زي ما هو
        root.addView(statusView); root.addView(rowTopGlass); root.addView(themeScroll); root.addView(rowArrowsGlass); root.addView(termFrame); root.addView(inputBox); root.addView(savedBoxOuter)
        window.decorView.setBackgroundColor(termBg)
        setContentView(root)
        refreshSaved()
        connect()
    }
    private fun connect() {
        if (ip.isEmpty()) { append("No IP\n"); return }
        Thread {
            // Telnet 23 root/root - fallback root/empty - fallback SSH 22 not implemented as socket telnet, show error
            var ok = false
            var lastErr = ""
            val attempts = listOf("root" to "root", "root" to "")
            for ((u, p) in attempts) {
                try {
                    socket?.close()
                    val s = Socket(ip, 23); s.soTimeout = 0; s.keepAlive = true
                    socket = s; sockIn = s.getInputStream(); sockOut = s.getOutputStream()
                    Thread.sleep(800)
                    // drain banner
                    try { while (sockIn!!.available() > 0) sockIn!!.read() } catch (e: Exception) {}
                    sockOut!!.write((u + "\r\n").toByteArray(Charsets.UTF_8)); sockOut!!.flush(); Thread.sleep(800)
                    try { while (sockIn!!.available() > 0) sockIn!!.read() } catch (e: Exception) {}
                    if (p.isNotEmpty()) { sockOut!!.write((p + "\r\n").toByteArray(Charsets.UTF_8)); sockOut!!.flush(); Thread.sleep(800) }
                    // عطل الألوان من المصدر: السكريبت يشوف TERM=dumb فيبعت نص نضيف من غير ANSI
                    try { sockOut!!.write(("export TERM=xterm-256color; export LANG=C.UTF-8; stty cols 80 rows 40; clear\r\n").toByteArray(Charsets.UTF_8)); sockOut!!.flush(); Thread.sleep(600); while (sockIn!!.available() > 0) sockIn!!.read(); sockOut!!.write(("clear\r\n").toByteArray(Charsets.UTF_8)); sockOut!!.flush(); Thread.sleep(300); while (sockIn!!.available() > 0) sockIn!!.read() } catch (e: Exception) {}
                    ok = true; connected = true; break
                } catch (e: Exception) { lastErr = e.message ?: ""; ok = false }
            }
            handler.post { statusView.text = if (ok) "● Connected $ip:23 root" else "● Failed: $lastErr" }
            if (!ok) { append("\n[Cannot connect to $ip:23 - check receiver and WiFi]\n"); return@Thread }
            startKeepAlive(); append("Connected.\nroot@enigma2:~# ")
            // قراءة: UTF-8 صح + شيل أكواد الألوان + Telnet IAC صح
            // السبب 1: كان بيحول كل بايت لحرف لوحده - حرف ─ (3 بايت UTF-8) كان بيطلع 3 حروف ياباني ヤヤヤ
            // السبب 2: أكواد الألوان [38;5;240m و [0m كانت بتتعرض زي ما هي من غير ما تتشال
            val decoder = java.nio.charset.Charset.forName("UTF-8").newDecoder()
            val byteBuf = java.nio.ByteBuffer.allocate(16384)
            val charBuf = java.nio.CharBuffer.allocate(16384)
            val buf = ByteArray(4096)
            val ESC = 27.toChar()
            fun stripAnsi(s: String): String { var t = s; var i = t.indexOf(ESC); while (i >= 0) { var j = i + 1; if (j < t.length && t[j] == '[') { j++; while (j < t.length && !(t[j] in 'A'..'Z' || t[j] in 'a'..'z')) j++; if (j < t.length) j++ } else if (j < t.length && t[j] == ']') { j++; while (j < t.length && t[j].code != 7) j++; if (j < t.length) j++ } else if (j < t.length) { j++ }; t = t.substring(0, i) + t.substring(minOf(j, t.length)); i = t.indexOf(ESC) }; return t }
            try {
                while (true) {
                    val n = sockIn!!.read(buf)
                    if (n <= 0) break
                    // Telnet IAC: رد على التفاوض + شيل أوامر Telnet من الداتا - مش i+=3 عمياني
                    val clean = mutableListOf<Byte>()
                    var i = 0
                    while (i < n) {
                        val b = buf[i].toInt() and 0xFF
                        if (b == 255) {
                            if (i + 1 >= n) break
                            val cmd = buf[i+1].toInt() and 0xFF
                            if (cmd == 255) { clean.add(255.toByte()); i += 2; continue }
                            if (cmd in listOf(251,252,253,254) && i + 2 < n) {
                                val opt = buf[i+2].toInt() and 0xFF
                                // ارفض كل التفاوض: DO/WILL -> DONT/WONT - عشان السيرفر ميستناش رد
                                val resp = if (cmd == 251 || cmd == 252) 254 else 252
                                try { sockOut?.write(byteArrayOf(255.toByte(), resp.toByte(), opt.toByte())); sockOut?.flush() } catch (e: Exception) {}
                                i += 3; continue
                            }
                            if (cmd == 250) { // SB ... SE
                                var j = i + 2; while (j + 1 < n && !(buf[j].toInt() and 0xFF == 255 && buf[j+1].toInt() and 0xFF == 240)) j++
                                i = minOf(j + 2, n); continue
                            }
                            i += 2; continue
                        }
                        clean.add(buf[i]); i++
                    }
                    if (clean.isEmpty()) continue
                    byteBuf.clear(); byteBuf.put(clean.toByteArray()); byteBuf.flip()
                    charBuf.clear()
                    decoder.decode(byteBuf, charBuf, false)
                    charBuf.flip()
                    var text = charBuf.toString()
                    // مش بنمسح ANSI ولا بنفلتر ESC - المحرك هو اللي بيفسر الألوان وأوامر الشاشة
                    if (text.isNotEmpty()) append(text)
                }
            } catch (e: Exception) {
                append("\n[Disconnected - reconnecting...]\n")
                // إعادة اتصال تلقائية 3 مرات
                var tries = 0
                while (tries < 3 && !connected) {
                    tries++
                    try { Thread.sleep(2000); connect(); if (connected) { append("\n[Reconnected]\n"); break } } catch (ex: Exception) {}
                }
            }
        }.start()
    }
    private var keepAliveJob: Thread? = null
    private fun startKeepAlive() {
        keepAliveJob?.interrupt()
        keepAliveJob = Thread {
            while (!Thread.currentThread().isInterrupted) {
                try { Thread.sleep(30000); sockOut?.write(byteArrayOf(255.toByte(), 241.toByte())); sockOut?.flush() } catch (e: Exception) { break }  // IAC NOP - مش NUL
            }
        }
        keepAliveJob?.start()
    }
    override fun onDestroy() { try { keepAliveJob?.interrupt(); socket?.close() } catch (e: Exception) {}; super.onDestroy() }
}