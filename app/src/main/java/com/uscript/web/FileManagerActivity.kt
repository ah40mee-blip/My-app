// U-Panel FileManager - صفين | فوق رسيفر / تحت موبايل | الموبايل يقرا الداخلية + الخارجية كلها
package com.uscript.web

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.JSch
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Vector

class FileManagerActivity : AppCompatActivity() {
    // ===== لمسة ألوان النيون - الفايل مانجر + التيرمينال بس (مش الشاشة الرئيسية) =====
    // اللون بيتحفظ في SharedPreferences وبيتطبق كإضاءة نيون ورا الزراير واللوجو
    private fun neonColor(): Int { return try { getSharedPreferences("upanel", MODE_PRIVATE).getInt("neon_color", android.graphics.Color.parseColor("#FF2EA6")) } catch (e: Exception) { android.graphics.Color.parseColor("#FF2EA6") } }
    private val NEON_COLORS = listOf("#FF2EA6", "#FF1744", "#FF6D00", "#FFD600", "#00E676", "#00E5FF", "#2979FF", "#7C4DFF", "#FF4081", "#FFFFFF")
    // قايمة اختيار اللون - ناديها من أي مكان هتقولي عليه بعد كده (زرار / منيو / ضغطة مطولة)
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
        android.app.AlertDialog.Builder(this).setTitle("Neon Color - الفايل مانجر والتيرمينال بس").setView(row).setNegativeButton("Close", null).show()
    }
    private fun neonGlow(v: android.view.View) { if (v is android.widget.TextView) v.setShadowLayer(28f, 0f, 0f, neonColor()) }

    private var ip = ""
    private var recvPath = "/media/hdd/"
    private var mobPath = Environment.getExternalStorageDirectory().absolutePath
    private var recvRoot = "HDD"
    private var mobRoot = "INTERNAL"
    private lateinit var recvList: LinearLayout
    private lateinit var mobList: LinearLayout
    private lateinit var recvPathView: TextView
    private lateinit var mobPathView: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var progressText: TextView
    private lateinit var progressBox: LinearLayout
    private val handler = Handler(Looper.getMainLooper())
    private var selectedRecv = mutableSetOf<String>()
    private var selectedMob = mutableSetOf<String>()
    private var recvItems = listOf<Item>()
    private var mobItems = listOf<Item>()

    data class Item(val name: String, val path: String, val isDir: Boolean, val size: Long)

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun pw(): String = getSharedPreferences("uscript_prefs", MODE_PRIVATE).getString("root_pw", "root") ?: "root"
    // نفس ستايل MainActivity: أسود لامع، حواف دائرية كاملة، لمعة زجاج من فوق (في الزراير)، حدود أسود رفيع
    private fun glossyBg(): GradientDrawable = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#5A5A5A"), Color.parseColor("#1A1A1A"), Color.parseColor("#000000"))).apply { cornerRadius = dp(100).toFloat(); setStroke(dp(2), neonColor()) }
    private fun glossyCard(): GradientDrawable = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#5A5A5A"), Color.parseColor("#1A1A1A"), Color.parseColor("#000000"))).apply { cornerRadius = dp(100).toFloat(); setStroke(dp(2), neonColor()) }

    // ===== ذاكرة الموبايل: الداخلية + الخارجية كلها =====
    private fun mobileRoots(): List<Pair<String,String>> {
        val list = mutableListOf<Pair<String,String>>()
        // الداخلية
        list.add("INTERNAL" to Environment.getExternalStorageDirectory().absolutePath)
        // الخارجية: كل الـ SD / USB اللي في /storage + getExternalFilesDirs
        try {
            val dirs = getExternalFilesDirs(null)
            for (d in dirs) {
                if (d == null) continue
                val p = d.absolutePath
                // /storage/XXXX-XXXX/Android/data/... -> الجذر /storage/XXXX-XXXX
                if (p.contains("/Android/data")) {
                    val root = p.substringBefore("/Android/data")
                    if (!list.any { it.second == root } && root != Environment.getExternalStorageDirectory().absolutePath) {
                        val label = if (root.contains("emulated")) "INTERNAL" else "SD CARD"
                        list.add(label to root)
                    }
                }
            }
        } catch (e: Exception) {}
        // سكان /storage يدوي لو فيه SD مش ظاهر
        try {
            val st = File("/storage")
            st.listFiles()?.forEach {
                if (it.isDirectory && it.name != "emulated" && it.name != "self" && !list.any { x -> x.second == it.absolutePath }) {
                    list.add("SD CARD" to it.absolutePath)
                }
            }
        } catch (e: Exception) {}
        return list
    }

    // أيقونة الفولدر من غير دايرة/زرار حواليها - مجرد 📁
    private fun folderIcon(): TextView = TextView(this).apply {
        text = "\uD83D\uDCC1"; textSize = 28f; gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
    }

    private fun sftp(): ChannelSftp? {
        return try {
            val jsch = JSch(); val s = jsch.getSession("root", ip, 22)
            s.setPassword(pw()); s.setConfig("StrictHostKeyChecking", "no"); s.connect(10000)
            val c = s.openChannel("sftp") as ChannelSftp; c.connect(10000); c
        } catch (e: Exception) { null }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ip = intent.getStringExtra("ip") ?: getSharedPreferences("uscript_prefs", MODE_PRIVATE).getString("ip", "") ?: ""
        mobPath = Environment.getExternalStorageDirectory().absolutePath
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#050505")); setPadding(dp(8), dp(8), dp(8), dp(8)) }
        // ===== العنوان: U-Panel Filemanager =====
        val header = TextView(this).apply { text = "U-Panel Filemanager"; setOnLongClickListener { showNeonPicker(); true }; textSize = 20f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; background = glossyBg(); setPadding(dp(8), dp(12), dp(8), dp(12)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) } }
        root.addView(header)
        fun pillBtn(txt: String, onClick: () -> Unit): Button = Button(this).apply { text = txt; textSize = 14f; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; background = glossyCard(); setPadding(dp(8), dp(12), dp(8), dp(12)); layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(4); rightMargin = dp(4) }; setOnClickListener { onClick() } }
        // ===== صف الرسيفر: Enigma HDD | Enigma Flash =====
        neonGlow(header)
    val recvRoots = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) } }
        recvRoots.addView(pillBtn("Enigma HDD") { recvRoot = "HDD"; recvPath = "/media/hdd/"; refreshReceiver() })
        recvRoots.addView(pillBtn("Enigma Flash") { recvRoot = "FLASH"; recvPath = "/"; refreshReceiver() })
        root.addView(recvRoots)
        // ===== مربع فولدرات الرسيفر =====
        recvPathView = TextView(this).apply { text = recvPath; textSize = 11f; setTextColor(Color.parseColor("#AAAAAA")); gravity = Gravity.CENTER }
        recvList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#1A1A1A"), Color.parseColor("#0A0A0A"))).apply { cornerRadius = dp(20).toFloat(); setStroke(dp(1), Color.parseColor("#333333")) }; setPadding(dp(6), dp(6), dp(6), dp(6)) }
        val recvScroll = ScrollView(this).apply { addView(recvList); isFillViewport = true; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f) }
        root.addView(recvPathView); root.addView(recvScroll)
        // ===== Back الرسيفر - بعرض الشاشة =====
        val recvBack = Button(this).apply { text = "Back"; textSize = 15f; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; background = glossyCard(); setPadding(dp(8), dp(12), dp(8), dp(12)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8); bottomMargin = dp(8) }; setOnClickListener { recvPath = recvPath.trimEnd('/').substringBeforeLast("/", "/") + "/"; if (recvPath.isEmpty()) recvPath = "/"; refreshReceiver() } }
        root.addView(recvBack)
        // ===== الشريط الوسط: [Path] [⬆] [⬇] [🗑] في مربع أسود جلوسي بعرض الشاشة =====
        val mid = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; background = glossyBg(); setPadding(dp(6), dp(8), dp(6), dp(8)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) } }
        fun midBtn(txt: String, onClick: () -> Unit, onLong: (() -> Unit)? = null): Button = Button(this).apply { text = txt; textSize = 16f; setTextColor(Color.WHITE); background = glossyBg(); layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply { leftMargin = dp(4); rightMargin = dp(4) }; setOnClickListener { onClick() }; if (onLong != null) setOnLongClickListener { onLong(); true } }
        val btnCopyPath = midBtn("Path", onClick = { val paths = if (selectedRecv.isNotEmpty()) selectedRecv.toList() else listOf(recvPath); val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager; cm.setPrimaryClip(ClipData.newPlainText("recv_path", paths.joinToString("\n"))); Toast.makeText(this, "تم نسخ المسار - الصقه في التيرمينال", Toast.LENGTH_SHORT).show() })
        val btnUp = midBtn("⬆", { copyMobToRecv(false) }, { copyMobToRecv(true) })
        val btnDown = midBtn("⬇", { copyRecvToMob(false) }, { copyRecvToMob(true) })
        val btnDel = midBtn("🗑️", onClick = { deleteSelected() })
        mid.addView(btnCopyPath); mid.addView(btnUp); mid.addView(btnDown); mid.addView(btnDel)
        root.addView(mid)
        // ===== Back الموبايل - بعرض الشاشة =====
        val mobBack = Button(this).apply { text = "Back"; textSize = 15f; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; background = glossyCard(); setPadding(dp(8), dp(12), dp(8), dp(12)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }; setOnClickListener { val p = File(mobPath).parent; if (p != null) { mobPath = p; refreshMobile() } } }
        root.addView(mobBack)
        // ===== مربع فولدرات الموبايل =====
        mobPathView = TextView(this).apply { text = mobPath; textSize = 11f; setTextColor(Color.parseColor("#AAAAAA")); gravity = Gravity.CENTER }
        mobList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#1A1A1A"), Color.parseColor("#0A0A0A"))).apply { cornerRadius = dp(20).toFloat(); setStroke(dp(1), Color.parseColor("#333333")) }; setPadding(dp(6), dp(6), dp(6), dp(6)) }
        val mobScroll = ScrollView(this).apply { addView(mobList); isFillViewport = true; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f) }
        root.addView(mobPathView); root.addView(mobScroll)
        // ===== صف الموبايل: Mobile Internal | Mobile SD =====
        val mobRoots = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8); bottomMargin = dp(8) } }
        mobRoots.addView(pillBtn("Mobile Internal") { val r = mobileRoots().firstOrNull { it.first == "INTERNAL" }; if (r != null) { mobRoot = r.first; mobPath = r.second; refreshMobile() } })
        mobRoots.addView(pillBtn("Mobile SD") { val r = mobileRoots().firstOrNull { it.first == "SD CARD" } ?: mobileRoots().firstOrNull { it.second != Environment.getExternalStorageDirectory().absolutePath }; if (r != null) { mobRoot = r.first; mobPath = r.second; refreshMobile() } else Toast.makeText(this, "مفيش SD Card", Toast.LENGTH_SHORT).show() })
        root.addView(mobRoots)
        // ===== صف أخير: Terminal | Close =====
        val lastRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        lastRow.addView(pillBtn("Terminal") { startActivity(Intent(this, TerminalActivity::class.java).putExtra("ip", ip)) })
        lastRow.addView(pillBtn("Close") { finish() })
        root.addView(lastRow)
        // ===== شريط النقل =====
        progressBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        progressText = TextView(this).apply { text = ""; textSize = 13f; setTextColor(Color.WHITE); gravity = Gravity.CENTER }
        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(20)) }
        progressBox.addView(progressText); progressBox.addView(progressBar)
        root.addView(progressBox)
        setContentView(root)
        refreshReceiver(); refreshMobile()
    }

    private fun showProgress(show: Boolean, pct: Int = 0, label: String = "") {
        handler.post { progressBox.visibility = if (show) android.view.View.VISIBLE else android.view.View.GONE; progressBar.progress = pct; if (label.isNotEmpty()) progressText.text = label }
    }

    private fun refreshReceiver() {
        recvPathView.text = recvPath
        Thread {
            val items = mutableListOf<Item>()
            var err = ""
            try {
                val c = sftp()
                if (c == null) { err = "SFTP failed - check IP / root password" }
                c?.let {
                    try {
                        @Suppress("UNCHECKED_CAST")
                        var v = it.ls(recvPath) as Vector<ChannelSftp.LsEntry>
                        // لو /media/hdd/ رجع فاضي، جرب من غير / في الآخر - بعض الصور بتفرق
                        if (v.size <= 2 && recvPath == "/media/hdd/") {
                            try { v = it.ls("/media/hdd") as Vector<ChannelSftp.LsEntry> } catch (e3: Exception) {}
                        }
                        for (e in v) { if (e.filename == "." || e.filename == "..") continue; items.add(Item(e.filename, recvPath.trimEnd('/') + "/" + e.filename, e.attrs.isDir, e.attrs.size)) }
                    } catch (e2: Exception) { err = "ls failed: " + (e2.message ?: "") }
                    try { it.disconnect() } catch (ex: Exception) {}
                    try { it.session.disconnect() } catch (ex: Exception) {}
                }
            } catch (e: Exception) { err = e.message ?: "error" }
            recvItems = items.sortedWith(compareByDescending<Item> { it.isDir }.thenBy { it.name.lowercase() })
            handler.post { drawColumn(recvList, recvItems, selectedRecv, true); if (err.isNotEmpty() && items.isEmpty()) Toast.makeText(this, err, Toast.LENGTH_LONG).show() }
        }.start()
    }

    private fun refreshMobile() {
        mobPathView.text = mobPath
        Thread {
            val f = File(mobPath)
            val arr = f.listFiles() ?: arrayOf()
            val items = arr.map { Item(it.name, it.absolutePath, it.isDirectory, it.length()) }.sortedWith(compareByDescending<Item> { it.isDir }.thenBy { it.name.lowercase() })
            mobItems = items
            handler.post { drawColumn(mobList, mobItems, selectedMob, false) }
        }.start()
    }

    private fun drawColumn(box: LinearLayout, items: List<Item>, selected: MutableSet<String>, isRecv: Boolean) {
        box.removeAllViews()
        if (items.isEmpty()) { box.addView(TextView(this).apply { text = "Empty folder"; setTextColor(Color.GRAY); gravity = Gravity.CENTER }); return }
        for (item in items) {
            val isSel = selected.contains(item.path)
            // الصف من غير شكل زرار: شفاف، وخط فاصل رفيع تحته بس - المختار بس له خلفية فاتحة عشان يبان إنه متعلم عليه
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = if (isSel) GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#3A3A3A"), Color.parseColor("#1A1A1A"))).apply { cornerRadius = dp(14).toFloat() } else GradientDrawable().apply { setColor(Color.TRANSPARENT) }
                setPadding(dp(10), dp(12), dp(10), dp(12))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(0); leftMargin = dp(0); rightMargin = dp(0) }
                isClickable = true; isFocusable = true
            }
            val icon = if (item.isDir) folderIcon() else TextView(this).apply { text = "\uD83D\uDCC4"; textSize = 26f; gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)) }
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) }
            val nameTv = TextView(this).apply { text = item.name; textSize = 14f; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD }
            val sizeTv = TextView(this).apply { text = if (item.isDir) "Folder" else "${item.size / 1024} KB"; textSize = 11f; setTextColor(Color.parseColor("#AAAAAA")) }
            col.addView(nameTv); col.addView(sizeTv)
            // دايرة الاختيار الكبيرة - اللي جمب الفولدر قبل اختياره: ○ كبيرة، وبعد الاختيار ✓ جوه نفس الدايرة
            val check = TextView(this).apply {
                text = if (isSel) "✓" else "○"; textSize = 30f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    if (isSel) { setColor(Color.parseColor("#3A3A3A")); setStroke(dp(2), Color.parseColor("#FFFFFF")) }
                    else { setColor(Color.parseColor("#1A1A1A")); setStroke(dp(2), Color.parseColor("#888888")) }
                }
                layoutParams = LinearLayout.LayoutParams(dp(56), dp(56)).apply { leftMargin = dp(6); rightMargin = dp(6) }
            }
            card.addView(icon); card.addView(col); card.addView(check)
            card.setOnClickListener {
                // لو فيه حاجة متعلم عليها already -> الدوسة العادية تختار/تلغي مش تفتح
                if (selected.isNotEmpty()) {
                    if (isSel) selected.remove(item.path) else selected.add(item.path)
                    drawColumn(box, items, selected, isRecv); return@setOnClickListener
                }
                if (item.isDir) { if (isRecv) { recvPath = item.path + "/"; refreshReceiver() } else { mobPath = item.path; refreshMobile() } } else { Toast.makeText(this, item.name, Toast.LENGTH_SHORT).show() }
            }
            card.setOnLongClickListener { if (isSel) selected.remove(item.path) else selected.add(item.path); drawColumn(box, items, selected, isRecv); true }
            box.addView(card)
            // خط فاصل رفيع بين الصفوف - مش زرار ولا حدود
            if (item != items.last()) { box.addView(View(this).apply { background = GradientDrawable().apply { setColor(Color.parseColor("#22FFFFFF")) }; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply { leftMargin = dp(12); rightMargin = dp(12) } }) }
        }
    }

    private fun copyMobToRecv(move: Boolean) {
        if (selectedMob.isEmpty()) { Toast.makeText(this, "اختار ملفات من الموبايل بدوسة طويلة الأول", Toast.LENGTH_SHORT).show(); return }
        val list = selectedMob.toList()
        showProgress(true, 0, "Copying to Receiver... 0%")
        Thread {
            var done = 0
            for (p in list) {
                try {
                    val f = File(p); val c = sftp(); c?.let {
                        val dest = recvPath.trimEnd('/') + "/" + f.name
                        if (f.isDirectory) { try { it.mkdir(dest) } catch (e: Exception) {} } else { it.put(FileInputStream(f), dest) }
                        try { it.disconnect() } catch (e: Exception) {}; try { it.session.disconnect() } catch (e: Exception) {}
                    }
                    if (move) f.deleteRecursively()
                } catch (e: Exception) {}
                done++; val pct = (done * 100 / list.size); showProgress(true, pct, if (move) "Moving to Receiver... $pct%" else "Copying to Receiver... $pct%")
            }
            showProgress(false)
            handler.post { selectedMob.clear(); refreshMobile(); refreshReceiver(); Toast.makeText(this, if (move) "تم التحريك للرسيفر" else "تم النسخ للرسيفر", Toast.LENGTH_SHORT).show() }
        }.start()
    }

    private fun copyRecvToMob(move: Boolean) {
        if (selectedRecv.isEmpty()) { Toast.makeText(this, "اختار ملفات من الرسيفر بدوسة طويلة الأول", Toast.LENGTH_SHORT).show(); return }
        val list = selectedRecv.toList()
        showProgress(true, 0, "Copying to Mobile... 0%")
        Thread {
            var done = 0
            for (p in list) {
                try {
                    val name = p.substringAfterLast("/"); val dest = File(mobPath, name); val c = sftp(); c?.let {
                        it.get(p, FileOutputStream(dest))
                        if (move) { try { it.rm(p) } catch (e: Exception) { try { it.rmdir(p) } catch (ex: Exception) {} } }
                        try { it.disconnect() } catch (e: Exception) {}; try { it.session.disconnect() } catch (e: Exception) {}
                    }
                } catch (e: Exception) {}
                done++; val pct = (done * 100 / list.size); showProgress(true, pct, if (move) "Moving to Mobile... $pct%" else "Copying to Mobile... $pct%")
            }
            showProgress(false)
            handler.post { selectedRecv.clear(); refreshMobile(); refreshReceiver(); Toast.makeText(this, if (move) "تم التحريك للموبايل" else "تم النسخ للموبايل", Toast.LENGTH_SHORT).show() }
        }.start()
    }

    private fun deleteSelected() {
        if (selectedRecv.isEmpty() && selectedMob.isEmpty()) { Toast.makeText(this, "اختار ملف بدوسة طويلة الأول", Toast.LENGTH_SHORT).show(); return }
        android.app.AlertDialog.Builder(this).setTitle("Delete?").setMessage("Delete ${selectedRecv.size + selectedMob.size} items?").setPositiveButton("Yes") { _, _ ->
            Thread {
                for (p in selectedRecv.toList()) { try { val c = sftp(); c?.let { try { it.rm(p) } catch (e: Exception) { try { it.rmdir(p) } catch (ex: Exception) {} }; try { it.disconnect() } catch (ex: Exception) {}; try { it.session.disconnect() } catch (ex: Exception) {} } } catch (e: Exception) {} }
                for (p in selectedMob.toList()) { try { File(p).deleteRecursively() } catch (e: Exception) {} }
                handler.post { selectedRecv.clear(); selectedMob.clear(); refreshMobile(); refreshReceiver() }
            }.start()
        }.setNegativeButton("No", null).show()
    }
}