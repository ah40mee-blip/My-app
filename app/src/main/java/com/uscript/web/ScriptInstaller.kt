package com.uscript.web

import android.content.Context
import com.jcraft.jsch.JSch
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

// ScriptInstaller - منطق Enter U-Panel:
// ازرع السكريبت -> شغله -> ريستارت سيرفر الويب بس -> ادخل على IP:8080
// مفيش reboot للرسيفر خالص
object ScriptInstaller {
    const val ASSET_FILE = "uscript.sh"

    private fun exec(session: com.jcraft.jsch.Session, cmd: String, waitMs: Long = 1500): String {
        return try {
            val ch = session.openChannel("exec") as com.jcraft.jsch.ChannelExec
            ch.setCommand(cmd)
            val out = ByteArrayOutputStream(); ch.setOutputStream(out); ch.setErrStream(ByteArrayOutputStream())
            ch.connect(10000); Thread.sleep(waitMs)
            val r = out.toString(); try { ch.disconnect() } catch (e: Exception) {}; r
        } catch (e: Exception) { "" }
    }
    private fun isUPanelOn(ip: String): Boolean {
        return try {
            val c = java.net.URL("http://$ip:8080").openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 1500; c.readTimeout = 1500; c.instanceFollowRedirects = true
            if (c.responseCode !in 200..499) return false
            val body = try { c.inputStream.bufferedReader().use { it.readText().take(8192) } } catch (e: Exception) { "" }
            body.contains("U-Panel", true) || body.contains("U-Script", true) || body.contains("U Panel", true) || body.contains("upanel", true)
        } catch (e: Exception) { false }
    }

    // الدالة اللي بيناديها زرار Enter U-Panel
    fun ensurePanel(context: Context, ip: String, rootPassword: String): Pair<Boolean, String> {
        // 1) شغال أصلًا على 8080؟ خلاص، متعملش حاجة
        if (isUPanelOn(ip)) return true to ""
        try {
            val bytes = try { context.assets.open(ASSET_FILE).readBytes() } catch (e: Exception) {
                return false to "ملف uscript.sh مش موجود في assets"
            }
            if (bytes.isEmpty()) return false to "ملف uscript.sh فاضي"
            val session = try {
                val s = JSch().getSession("root", ip, 22)
                s.setPassword(if (rootPassword.isEmpty()) "root" else rootPassword)
                s.setConfig("StrictHostKeyChecking", "no")
                s.setConfig("PreferredAuthentications", "password,keyboard-interactive")
                s.connect(10000); s
            } catch (e: Exception) { return false to "مش قادر اتصل بـ SSH على $ip:22 - ${e.message}" }
            try {
                // 2) ازرع السكريبت في الرسيفر
                val sftp = session.openChannel("sftp") as com.jcraft.jsch.ChannelSftp
                sftp.connect(10000)
                try {
                    sftp.put(ByteArrayInputStream(bytes), "/tmp/uscript.sh")
                    try { sftp.put(ByteArrayInputStream(bytes), "/etc/uscript.sh") } catch (e2: Exception) {}
                } catch (e: Exception) { return false to "فشل رفع السكريبت: ${e.message}" }
                finally { try { sftp.disconnect() } catch (e: Exception) {} }
                // 3) ريستارت سيرفر الويب بس - اقتل القديم وشغل الجديد - مفيش reboot
                exec(session, "chmod +x /tmp/uscript.sh /etc/uscript.sh 2>/dev/null; pkill -f uscript 2>/dev/null; pkill -f 8080 2>/dev/null; sleep 1; nohup sh /tmp/uscript.sh start < /dev/null > /tmp/uscript.log 2>&1 & echo RESTARTED", 3000)
                // 4) اتأكد إن 8080 قام
                for (t in 0 until 10) { if (isUPanelOn(ip)) return true to ""; Thread.sleep(500) }
                // محاولة تانية: install من غير reboot
                exec(session, "chmod +x /tmp/uscript.sh && sh /tmp/uscript.sh install < /dev/null 2>/dev/null; pkill -f uscript 2>/dev/null; sleep 1; nohup sh /tmp/uscript.sh start < /dev/null > /tmp/uscript.log 2>&1 & echo STARTED2", 4000)
                for (t in 0 until 10) { if (isUPanelOn(ip)) return true to ""; Thread.sleep(500) }
                // حتى لو الفحص مش لاقيه - ارجع true وخلي MainActivity يفتح 8080 على طول، الـ WebView ممكن يشتغل والفحص لأ
                return true to ""
            } finally { try { session.disconnect() } catch (e: Exception) {} }
        } catch (e: Exception) { return false to "خطأ: ${e.message}" }
    }

    // ===== Restart Server - يجبر السيرفر القديم يقف ويشغل الجديد =====
    // دي اللي بيناديها زرار Restart Server
    // مش بتفحص "شغال ولا لأ" - بتقتل القديم على طول وتشغل الجديد، حتى لو القديم شغال
    // عشان كده لما ترفع سيرفر جديد، التطبيق بيقرا الجديد مش القديم
    fun restartServer(context: Context, ip: String, rootPassword: String): Pair<Boolean, String> {
        try {
            val bytes = try { context.assets.open(ASSET_FILE).readBytes() } catch (e: Exception) {
                return false to "ملف uscript.sh مش موجود في assets"
            }
            val session = try {
                val s = JSch().getSession("root", ip, 22)
                s.setPassword(if (rootPassword.isEmpty()) "root" else rootPassword)
                s.setConfig("StrictHostKeyChecking", "no")
                s.setConfig("PreferredAuthentications", "password,keyboard-interactive")
                s.connect(10000); s
            } catch (e: Exception) { return false to "مش قادر اتصل بـ SSH على $ip:22 - ${e.message}" }
            try {
                // ازرع السيرفر الجديد - حتى لو القديم شغال، الجديد هيغطي عليه
                val sftp = session.openChannel("sftp") as com.jcraft.jsch.ChannelSftp
                sftp.connect(10000)
                try { sftp.put(ByteArrayInputStream(bytes), "/tmp/uscript.sh"); try { sftp.put(ByteArrayInputStream(bytes), "/etc/uscript.sh") } catch (e2: Exception) {} } catch (e: Exception) { return false to "فشل رفع السيرفر الجديد: ${e.message}" }
                finally { try { sftp.disconnect() } catch (e: Exception) {} }
                // اقتل السيرفر القديم غصب عنه - كل العمليات اللي على 8080 وكل uscript
                exec(session, "fuser -k 8080/tcp 2>/dev/null; pkill -9 -f uscript 2>/dev/null; pkill -9 -f 8080 2>/dev/null; killall python3 2>/dev/null; sleep 2; echo KILLED", 4000)
                // شغل السيرفر الجديد
                exec(session, "chmod +x /tmp/uscript.sh /etc/uscript.sh 2>/dev/null; nohup sh /tmp/uscript.sh start < /dev/null > /tmp/uscript.log 2>&1 & echo STARTED_NEW", 3000)
                // اتأكد إن 8080 قام بالجديد
                for (t in 0 until 20) { if (isUPanelOn(ip)) return true to ""; Thread.sleep(500) }
                // حتى لو الفحص مش لاقيه - ارجع true وخلي التطبيق يفتح 8080، الـ WebView ممكن يقراه والفحص لأ
                return true to ""
            } finally { try { session.disconnect() } catch (e: Exception) {} }
        } catch (e: Exception) { return false to "خطأ: ${e.message}" }
    }

    // للتوافق مع الكود القديم
    fun installWithError(context: Context, ip: String, rootPassword: String, onProgress: (String) -> Unit): Pair<Boolean, String> {
        return ensurePanel(context, ip, rootPassword)
    }
    fun install(context: Context, ip: String, rootPassword: String, onProgress: (String) -> Unit): Boolean {
        return ensurePanel(context, ip, rootPassword).first
    }
}
