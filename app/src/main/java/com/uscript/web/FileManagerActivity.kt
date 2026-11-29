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
    private fun glossyBg(): GradientDrawable = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#5A5A5A"), Color.parseColor("#1A1A1A"), Color.parseColor("#000000"))).apply { cornerRadius = dp(100).toFloat(); setStroke(dp(1), Color.parseColor("#000000")) }
    private fun glossyCard(): GradientDrawable = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#5A5A5A"), Color.parseColor("#1A1A1A"), Color.parseColor("#000000"))).apply { cornerRadius = dp(100).toFloat(); setStroke(dp(1), Color.parseColor("#000000")) }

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
        // أول مسار للموبايل = جذر الداخلية مش Download
        mobPath = Environment.getExternalStorageDirectory().absolutePath

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#050505")); setPadding(dp(8), dp(8), dp(8), dp(8)) }
        val header = TextView(this).apply { text = "U-Panel  •  File Manager"; textSize = 18f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD }
        root.addView(header)

        // ===== الصف اللي فوق: الرسيفر =====
        val topRow = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f) }
        val recvHeader = TextView(this).apply { text = "RECEIVER  •  HDD / FLASH"; textSize = 15f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; background = glossyBg(); setPadding(dp(8), dp(10), dp(8), dp(10)) }
        val recvRoots = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnHDD = Button(this).apply { text = "HDD"; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; background = glossyCard(); layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f); setOnClickListener { recvRoot = "HDD"; recvPath = "/media/hdd/"; refreshReceiver() } }
        val btnFlash = Button(this).apply { text = "FLASH  ( / )"; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; background = glossyCard(); layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f); setOnClickListener { recvRoot = "FLASH"; recvPath = "/"; refreshReceiver() } }
        recvRoots.addView(btnHDD); recvRoots.addView(btnFlash)
        recvPathView = TextView(this).apply { text = recvPath; textSize = 11f; setTextColor(Color.parseColor("#AAAAAA")); gravity = Gravity.CENTER }
        val recvBack = Button(this).apply { text = "⬆ Back"; textSize = 13f; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; background = glossyCard(); setPadding(dp(8), dp(6), dp(8), dp(6)); setOnClickListener { recvPath = recvPath.trimEnd('/').substringBeforeLast("/", "/") + "/"; if (recvPath.isEmpty()) recvPath = "/"; refreshReceiver() } }
        // قايمة الفولدرات = مربع واحد - الصفوف جواه من غير شكل زراير
        recvList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#1A1A1A"), Color.parseColor("#0A0A0A"))).apply { cornerRadius = dp(20).toFloat(); setStroke(dp(1), Color.parseColor("#333333")) }; setPadding(dp(6), dp(6), dp(6), dp(6)) }
        val recvScroll = ScrollView(this).apply { addView(recvList); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f) }
        topRow.addView(recvHeader); topRow.addView(recvRoots); topRow.addView(recvPathView); topRow.addView(recvBack); topRow.addView(recvScroll)
        root.addView(topRow)

        // ===== النص: سهمين بالعرض + مسح =====
        // مربع أسود جلوسي بعرض الشاشة فيه الأربع زراير
        val mid = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; background = glossyBg(); setPadding(dp(6), dp(8), dp(6), dp(8)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8); bottomMargin = dp(8) } }
        fun arrowBtn(txt: String, toReceiver: Boolean): Button {
            val b = Button(this).apply { text = txt; textSize = 20f; setTextColor(Color.WHITE); background = glossyBg(); layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply { leftMargin = dp(4); rightMargin = dp(4) } }
            b.setOnClickListener { if (toReceiver) copyMobToRecv(false) else copyRecvToMob(false) }
            b.setOnLongClickListener { if (toReceiver) copyMobToRecv(true) else copyRecvToMob(true); true }
            return b
        }
        // ⬆ = موبايل -> رسيفر (من تحت لفوق) | ⬇ = رسيفر -> موبايل (من فوق لتحت)
        val btnUp = arrowBtn("⬆", true)
        val btnDown = arrowBtn("⬇", false)
        val btnDel = Button(this).apply {
            text = "\uD83D\uDDD1\uFE0F"; textSize = 20f; setTextColor(Color.WHITE)
            background = glossyBg()
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply { leftMargin = dp(4); rightMargin = dp(4) }
            setOnClickListener { deleteSelected() }
        }
        // زرار نسخ مسار ملفات الرسيفر - مكان الكتابة اللي كانت على يمين المسح
        val btnCopyPath = Button(this).apply {
            text = "\uD83D\uDCCB Path"; textSize = 12f; setTextColor(Color.WHITE); background = glossyBg()
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply { leftMargin = dp(4); rightMargin = dp(4) }
            setOnClickListener {
                val paths = if (selectedRecv.isNotEmpty()) selectedRecv.toList() else listOf(recvPath)
                val text = paths.joinToString("\n")
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("recv_path", text))
                Toast.makeText(this@FileManagerActivity, "تم نسخ المسار - الصقه في التيرمينال", Toast.LENGTH_SHORT).show()
            }
        }
        // الباث على الشمال جنب السهم: [Path] [⬆] [⬇] [🗑]
        mid.addView(btnCopyPath); mid.addView(btnUp); mid.addView(btnDown); mid.addView(btnDel)
        root.addView(mid)

        // ===== الصف اللي تحت: الموبايل - الداخلية + الخارجية =====
        val bottomRow = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f) }
        val mobHeader = TextView(this).apply { text = "MOBILE  •  Internal + SD Card"; textSize = 15f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; background = glossyBg(); setPadding(dp(8), dp(10), dp(8), dp(10)) }
        val mobRoots = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        // زرار لكل ذاكرة موجودة فعلا: الداخلية + كل SD
        for ((label, path) in mobileRoots()) {
            val b = Button(this).apply { text = label; setTextColor(Color.WHITE); background = glossyCard(); layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f); setOnClickListener { mobRoot = label; mobPath = path; refreshMobile() } }
            mobRoots.addView(b)
        }
        mobPathView = TextView(this).apply { text = mobPath; textSize = 11f; setTextColor(Color.parseColor("#AAAAAA")); gravity = Gravity.CENTER }
        val mobBack = Button(this).apply { text = "⬆ Back"; textSize = 13f; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; background = glossyCard(); setPadding(dp(8), dp(6), dp(8), dp(6)); setOnClickListener { mobPath = File(mobPath).parent ?: mobPath; refreshMobile() } }
        mobList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#1A1A1A"), Color.parseColor("#0A0A0A"))).apply { cornerRadius = dp(20).toFloat(); setStroke(dp(1), Color.parseColor("#333333")) }; setPadding(dp(6), dp(6), dp(6), dp(6)) }
        val mobScroll = ScrollView(this).apply { addView(mobList); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f) }
        bottomRow.addView(mobHeader); bottomRow.addView(mobRoots); bottomRow.addView(mobPathView); bottomRow.addView(mobBack); bottomRow.addView(mobScroll)
        root.addView(bottomRow)

        // ===== بار النقل =====
        progressBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = glossyCard(); setPadding(dp(10), dp(10), dp(10), dp(10)); visibility = android.view.View.GONE }
        progressText = TextView(this).apply { text = "Transferring... 0%"; textSize = 13f; setTextColor(Color.WHITE); gravity = Gravity.CENTER }
        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; progress = 0; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(22)) }
        progressBox.addView(progressText); progressBox.addView(progressBar)
        root.addView(progressBox)

        val bottom = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnTerm = Button(this).apply { text = "Terminal"; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; background = glossyBg(); layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f); setOnClickListener { val i = Intent(this@FileManagerActivity, TerminalActivity::class.java); i.putExtra("ip", ip); startActivity(i) } }
        val btnClose = Button(this).apply { text = "✕ Close"; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; background = glossyBg(); layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f); setOnClickListener { finish() } }
        bottom.addView(btnTerm); bottom.addView(btnClose)
        root.addView(bottom)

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
            }
            val icon = if (item.isDir) folderIcon() else TextView(this).apply { text = "\uD83D\uDCC4"; textSize = 26f; gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)) }
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) }
            val nameTv = TextView(this).apply { text = item.name; textSize = 14f; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD }
            val sizeTv = TextView(this).apply { text = if (item.isDir) "Folder" else "${item.size / 1024} KB"; textSize = 11f; setTextColor(Color.parseColor("#AAAAAA")) }
            col.addView(nameTv); col.addView(sizeTv)
            val check = TextView(this).apply { text = if (isSel) "✓" else "○"; textSize = 20f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)) }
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
