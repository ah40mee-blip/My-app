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
    // نفس ستايل MainActivity: أسود لامع، حواف دائرية كاملة، لمعة زجاج من فوق، حدود أسود رفيع، ظل أسود متوهج - الدوسة بمساحة الزرار بالظبط
    private fun glossyBtn(text: String, weight: Float = 1f, onClick: () -> Unit): View {
        val wrap = FrameLayout(this).apply { layoutParams = LinearLayout.LayoutParams(0, dp(48), weight).apply { leftMargin = dp(4); rightMargin = dp(4) }; clipToOutline = true }
        val bg = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#5A5A5A"), Color.parseColor("#1A1A1A"), Color.parseColor("#000000"))).apply { cornerRadius = dp(100).toFloat(); setStroke(dp(1), Color.parseColor("#000000")) }; layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT) }
        val shine = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#88FFFFFF"), Color.parseColor("#00FFFFFF"))).apply { cornerRadius = dp(100).toFloat() }; layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(24)).apply { gravity = Gravity.TOP } }
        val shadow = View(this).apply { background = GradientDrawable().apply { cornerRadius = dp(100).toFloat(); setColor(Color.parseColor("#66000000")) }; layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(8)).apply { gravity = Gravity.BOTTOM } }
        val btn = Button(this).apply { this.text = text; textSize = 13f; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; background = null; setPadding(dp(8), dp(12), dp(8), dp(12)); layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT) }
        wrap.setOnTouchListener { _, e -> when (e.action) { android.view.MotionEvent.ACTION_DOWN -> { shine.alpha = 1f; bg.alpha = 0.7f; true }; android.view.MotionEvent.ACTION_UP -> { shine.alpha = 0.7f; bg.alpha = 1f; onClick(); true }; android.view.MotionEvent.ACTION_CANCEL -> { shine.alpha = 0.7f; bg.alpha = 1f; true }; else -> false } }
        btn.isClickable = false; btn.isFocusable = false
        wrap.addView(shadow); wrap.addView(bg); wrap.addView(shine); wrap.addView(btn)
        return wrap
    }
    private fun glossyBtnFixed(text: String, widthDp: Int, onClick: () -> Unit): View {
        val b = glossyBtn(text, 0f, onClick)
        b.layoutParams = LinearLayout.LayoutParams(dp(widthDp), dp(48)).apply { leftMargin = dp(4); rightMargin = dp(4) }
        return b
    }
    private fun append(text: String) {
        handler.post {
            sb.append(text)
            if (sb.length > 30000) sb.delete(0, sb.length - 30000)
            outView.text = sb.toString()
            scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
        }
    }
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
            val play = glossyBtnFixed("▶", 52) { sendCmd(item.second) }
            val edit = glossyBtnFixed("✏️", 52) { editSaved(idx, item) }
            val del = glossyBtnFixed("🗑️", 52) { val l = loadSaved(); l.removeAt(idx); saveSaved(l); refreshSaved() }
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
        statusView = TextView(this).apply { text = "● Connecting $ip:23 root"; textSize = 13f; setTextColor(Color.parseColor("#4ADE80")) }
        outView = TextView(this).apply { text = "Connecting...\n"; textSize = 13f; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.MONOSPACE }
        scroll = ScrollView(this).apply { addView(outView); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f) }
        val rowTop = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnClear = glossyBtn("CLEAR") { sb.clear(); outView.text = "" }
        val btnReconnect = glossyBtn("RECONNECT") { connect() }
        val btnFiles = glossyBtn("📁 FILES") { val i = android.content.Intent(this@TerminalActivity, FileManagerActivity::class.java); i.putExtra("ip", ip); startActivity(i) }
        rowTop.addView(btnClear); rowTop.addView(btnReconnect); rowTop.addView(btnFiles)
        // ===== قسم الادخال منظم: مربع جلوسي واحد يلم الكتابة + SEND + الزراير - بمسافات مش لازقين =====
        val inputBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = glassBg(); setPadding(dp(10), dp(10), dp(10), dp(10)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10); bottomMargin = dp(10) } }
        val rowInput = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) } }
        input = EditText(this).apply { hint = "Type command..."; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); textSize = 15f; minHeight = dp(48); layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(8) }; background = glassBg(); setPadding(dp(14), dp(14), dp(14), dp(14)); if (prefill.isNotEmpty()) setText(prefill + " ") }
        // SEND = Enter تماما: دوس عليه كأنك دوست Enter - يبعت الأمر + سطر جديد
        val btnSend = Button(this).apply { text = "SEND"; textSize = 14f; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD; background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#3A3A3A"), Color.parseColor("#111111"), Color.parseColor("#000000"))).apply { cornerRadius = dp(16).toFloat(); setStroke(dp(1), Color.parseColor("#E8E8E8")) }; setPadding(dp(8), dp(14), dp(8), dp(14)); layoutParams = LinearLayout.LayoutParams(dp(86), LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(4) }; setOnClickListener { sendCmd(input.text.toString()) } }
        // زرار Enter في الكيبورد نفسه = Send
        input.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEND
        input.setOnEditorActionListener { _, actionId, _ -> if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEND) { sendCmd(input.text.toString()); true } else false }
        rowInput.addView(input); rowInput.addView(btnSend)
        // ===== صف زراير الاكشن - بمسافات بينهم =====
        val rowActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val btnUp = glossyBtn("↑") { if (history.isNotEmpty()) { histIdx = (histIdx + 1).coerceAtMost(history.size - 1); input.setText(history[histIdx]) } }
        var savedBoxOuterRef: View? = null
        val btnSaved = glossyBtn("📂 SAVED COMMANDS") { val v = savedBoxOuterRef; if (v != null) { if (v.visibility == View.VISIBLE) v.visibility = View.GONE else v.visibility = View.VISIBLE } }
        val btnStar = glossyBtn("⭐ SAVE") { val c = input.text.toString(); if (c.isBlank()) return@glossyBtn; val nameIn = EditText(this@TerminalActivity).apply { hint = "Command name" }; android.app.AlertDialog.Builder(this@TerminalActivity).setTitle("Save command").setView(nameIn).setPositiveButton("Save") { _, _ -> val l = loadSaved(); l.add((if (nameIn.text.isBlank()) c else nameIn.text.toString()) to c); saveSaved(l); refreshSaved() }.setNegativeButton("Cancel", null).show() }
        val btnCtrlC = glossyBtn("CTRL+C") { Thread { try { sockOut?.write(byteArrayOf(3)); sockOut?.flush() } catch (e: Exception) {} }.start() }
        rowActions.addView(btnUp); rowActions.addView(btnStar); rowActions.addView(btnSaved); rowActions.addView(btnCtrlC)
        val savedTitle = TextView(this).apply { text = "Saved Commands"; textSize = 15f; setTextColor(Color.WHITE); setPadding(dp(2), dp(2), dp(2), dp(8)) }
        savedBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(2), dp(4), dp(2), dp(4)) }
        val savedScroll = ScrollView(this).apply { addView(savedBox); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(180)) }
        inputBox.addView(rowInput); inputBox.addView(rowActions)
        // ===== الأوامر المتخزنة في مربع لوحده - مش سايحة على بعضها =====
        val savedBoxOuter = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = glassBg(); setPadding(dp(10), dp(10), dp(10), dp(10)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) } }
        savedBoxOuter.addView(savedTitle); savedBoxOuter.addView(savedScroll)
        savedBoxOuterRef = savedBoxOuter
        root.addView(statusView); root.addView(rowTop); root.addView(scroll); root.addView(inputBox); root.addView(savedBoxOuter)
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
                    try { sockOut!!.write(("export TERM=dumb; export LANG=C.UTF-8; stty cols 80; clear\r\n").toByteArray(Charsets.UTF_8)); sockOut!!.flush(); Thread.sleep(400) } catch (e: Exception) {}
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
                    text = stripAnsi(text)
                    text = text.replace("\r\n", "\n").replace("\r", "\n")
                    // شيل أي بايت تحكم متبقي غير \n و \t
                    text = text.filter { it.code >= 32 || it == '\n' || it == '\t' }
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