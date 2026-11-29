package com.uscript.web

import android.content.Context
import com.jcraft.jsch.JSch
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

// ScriptInstaller - من غير reboot: زرع + تشغيل سيرفر بس، الرسيفر مش بيعمل ريستارت
// ده اللي كان بيخلي البانل يتأخر 60-90 ثانية: كل مرة Enter U-Panel كان الرسيفر بيعمل ريستارت
object ScriptInstaller {
    const val ASSET_FILE = "uscript.sh"
    private fun exec(session: com.jcraft.jsch.Session, cmd: String, waitMs: Long = 2000): String {
        return try {
            val ch = session.openChannel("exec") as com.jcraft.jsch.ChannelExec
            ch.setCommand(cmd)
            val out = ByteArrayOutputStream(); ch.setOutputStream(out); ch.setErrStream(ByteArrayOutputStream())
            ch.connect(10000); Thread.sleep(waitMs)
            val r = out.toString(); try { ch.disconnect() } catch (e: Exception) {}; r
        } catch (e: Exception) { "" }
    }
    fun installWithError(context: Context, ip: String, rootPassword: String, onProgress: (String) -> Unit): Pair<Boolean, String> {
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
                // لو السيرفر شغال أصلا - متعملش حاجة خالص
                val check = exec(session, "ss -tlnp 2>/dev/null | grep 8080; netstat -tlnp 2>/dev/null | grep 8080; echo CHECK_DONE", 1500)
                if (check.contains("8080")) return true to ""
                val sftp = session.openChannel("sftp") as com.jcraft.jsch.ChannelSftp
                sftp.connect(10000)
                try { sftp.put(ByteArrayInputStream(bytes), "/tmp/uscript.sh"); try { sftp.put(ByteArrayInputStream(bytes), "/etc/uscript.sh") } catch (e2: Exception) {} } catch (e: Exception) {
                    return false to "فشل رفع الملف: ${e.message}"
                } finally { try { sftp.disconnect() } catch (e: Exception) {} }
                // شغل السيرفر - من غير install كامل ومن غير reboot
                exec(session, "chmod +x /tmp/uscript.sh /etc/uscript.sh 2>/dev/null; sh /tmp/uscript.sh start < /dev/null 2>/dev/null; sh /etc/uscript.sh start < /dev/null 2>/dev/null; echo STARTED", 4000)
                val again = exec(session, "ss -tlnp 2>/dev/null | grep 8080; netstat -tlnp 2>/dev/null | grep 8080; echo CHECK2", 1500)
                if (again.contains("8080")) return true to ""
                // آخر محاولة: install بس من غير reboot
                val ch = session.openChannel("exec") as com.jcraft.jsch.ChannelExec
                ch.setCommand("export TERM=dumb; chmod +x /tmp/uscript.sh && sh /tmp/uscript.sh install < /dev/null")
                val out = ByteArrayOutputStream(); val err = ByteArrayOutputStream()
                ch.setOutputStream(out); ch.setErrStream(err); ch.connect(10000)
                var saw = false; var w = 0
                while (!ch.isClosed && w < 60) { Thread.sleep(500); w++; if (out.toString().contains("Universal Edition")) { Thread.sleep(1000); saw = true; break } }
                try { ch.disconnect() } catch (e: Exception) {}
                exec(session, "sh /tmp/uscript.sh start < /dev/null 2>/dev/null; echo STARTED2", 4000)
                // مفيش reboot - الرسيفر مش بيعمل ريستارت، البانل يدخل على طول
                return true to ""
            } finally { try { session.disconnect() } catch (e: Exception) {} }
        } catch (e: Exception) { return false to "خطأ غير متوقع: ${e.message}" }
    }
    fun install(context: Context, ip: String, rootPassword: String, onProgress: (String) -> Unit): Boolean {
        return installWithError(context, ip, rootPassword, onProgress).first
    }
}
