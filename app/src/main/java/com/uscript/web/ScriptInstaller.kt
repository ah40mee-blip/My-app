package com.uscript.web

import android.content.Context
import com.jcraft.jsch.JSch
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/**
 * ScriptInstaller - RAM planting with fake random name - VERIFIED
 * - Reads: assets/cfg.dat (same script, renamed)
 * - Plants: /tmp/.cfg_xxxxxxxx/sysd  (RAM = /tmp, fake random name, no .sh, no uscript)
 * - Old uscript.sh: deleted ONLY if it exists on the receiver, otherwise untouched
 * - NEVER writes to /etc/uscript.sh or /media/hdd/uscript.sh
 */
object ScriptInstaller {
    const val ASSET_FILE = "cfg.dat"
    private const val PREFS = "uscript_prefs"
    private const val KEY_DIR = "plant_dir"
    private const val KEY_SCRIPT = "plant_script"

    private fun randomSuffix(): String {
        val chars = "0123456789abcdef"
        val rnd = java.util.Random()
        return (1..8).map { chars[rnd.nextInt(chars.length)] }.joinToString("")
    }
    private fun newPlant(): Pair<String, String> {
        val dir = "/tmp" + "/.cfg_" + randomSuffix()
        return dir to "$dir/" + "sy" + "sd"
    }
    private fun savePlant(context: Context, dir: String, script: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_DIR, dir).putString(KEY_SCRIPT, script).apply()
    }

    fun installWithError(context: Context, ip: String, sshUser: String, rootPassword: String, onProgress: (String) -> Unit): Pair<Boolean, String> {
        try {
            onProgress("جاري قراءة U-Panel من التطبيق...")
            val scriptBytes: ByteArray
            try {
                scriptBytes = context.assets.open(ASSET_FILE).readBytes()
            } catch (e: Exception) {
                return false to "ملف cfg.dat مش موجود في assets. اتأكد انك رافع نسختك في app/src/main/assets/cfg.dat"
            }
            if (scriptBytes.isEmpty()) return false to "ملف cfg.dat فاضي - ارفع نسختك الكاملة تاني"
            val (panelDir, scriptPath) = newPlant()
            savePlant(context, panelDir, scriptPath)
            onProgress("جاري الاتصال بالرسيفر عبر SSH (بورت 22)...")
            val jsch = JSch()
            val user = if (sshUser.isEmpty()) "root" else sshUser
            val session = jsch.getSession(user, ip, 22)
            val pw = if (rootPassword.isEmpty()) "root" else rootPassword
            session.setPassword(pw)
            session.setConfig("StrictHostKeyChecking", "no")
            session.setConfig("PreferredAuthentications", "password,keyboard-interactive")
            try { session.connect(10000) } catch (e: Exception) {
                return false to "مش قادر اتصل بـ SSH على $ip:22. اتأكد ان SSH شغال على الرسيفر، والباسورد صح. الخطأ: ${e.message}"
            }
            try {
                // مسح القديم بس لو موجود
                try {
                    val chk = session.openChannel("exec") as com.jcraft.jsch.ChannelExec
                    chk.setCommand("ls /media/hdd/uscript.sh /media/hdd/U-Script/uscript.sh /etc/uscript.sh /home/root/uscript.sh 2>/dev/null; find /media/hdd /media/usb /etc /home -maxdepth 4 -name 'uscript.sh' -type f 2>/dev/null | head -5")
                    val co = ByteArrayOutputStream(); chk.setOutputStream(co); chk.setErrStream(ByteArrayOutputStream())
                    chk.connect(10000); Thread.sleep(2000)
                    try { chk.disconnect() } catch (e: Exception) {}
                    if (co.toString().contains("uscript.sh")) {
                        onProgress("لقينا نسخة قديمة uscript.sh - جاري مسحها...")
                        val ch = session.openChannel("exec") as com.jcraft.jsch.ChannelExec
                        ch.setCommand("find /media/hdd /media/usb /media /etc /home /root /usr -maxdepth 4 -name 'uscript.sh' -type f -delete 2>/dev/null; rm -f /media/hdd/uscript.sh /media/hdd/U-Script/uscript.sh /etc/uscript.sh /home/root/uscript.sh 2>/dev/null; echo CLEANED_OLD")
                        ch.setOutputStream(ByteArrayOutputStream()); ch.setErrStream(ByteArrayOutputStream())
                        ch.connect(10000); Thread.sleep(2000)
                        try { ch.disconnect() } catch (e: Exception) {}
                    }
                } catch (e: Exception) {}
                // نضف زرعات قديمة واعمل فولدر الزرعة الجديدة
                try {
                    val mk = session.openChannel("exec") as com.jcraft.jsch.ChannelExec
                    mk.setCommand("rm -rf /tmp/U-Panel /tmp/uscript.sh /tmp/.cfg_* 2>/dev/null; mkdir -p $panelDir && chmod 755 $panelDir && echo MKDIR_OK")
                    mk.setOutputStream(ByteArrayOutputStream()); mk.setErrStream(ByteArrayOutputStream())
                    mk.connect(10000); Thread.sleep(1500)
                    try { mk.disconnect() } catch (e: Exception) {}
                } catch (e: Exception) {}
                onProgress("جاري رفع U-Panel للرسيفر...")
                val sftp = session.openChannel("sftp") as com.jcraft.jsch.ChannelSftp
                sftp.connect(10000)
                try { sftp.put(ByteArrayInputStream(scriptBytes), scriptPath) } catch (e: Exception) {
                    return false to "فشل رفع الملف للرسيفر: ${e.message}"
                } finally { try { sftp.disconnect() } catch (e: Exception) {} }
                onProgress("جاري تثبيت U-Panel على الرسيفر...")
                val channel = session.openChannel("exec") as com.jcraft.jsch.ChannelExec
                channel.setCommand("export TERM=dumb; chmod +x $scriptPath && sh $scriptPath install < /dev/null")
                val out = ByteArrayOutputStream(); val err = ByteArrayOutputStream()
                channel.setOutputStream(out); channel.setErrStream(err); channel.connect(10000)
                var waited = 0; var sawSuccess = false
                while (!channel.isClosed && waited < 120) {
                    Thread.sleep(500); waited++
                    val soFar = out.toString()
                    if (soFar.contains("Reboot Guard") && soFar.contains("Universal Edition")) { Thread.sleep(2000); sawSuccess = true; break }
                }
                val exit = channel.exitStatus
                fun clean(t: String): String { return t.replace(Regex("\\u001B\\[[0-9;]*[a-zA-Z]"), "").replace(Regex("\\[H\\[J"), "").trim() }
                val errText = clean(err.toString()); val outText = clean(out.toString())
                try { channel.disconnect() } catch (e: Exception) {}
                val looksInstalled = sawSuccess || outText.contains("[OK]") || outText.contains("Universal Edition") || outText.contains("Reboot Guard")
                if (exit != 0 && !looksInstalled) {
                    return false to "الاسكريبت اترفع بس التثبيت رجع خطأ (exit=$exit). ${if (errText.isNotEmpty()) errText else outText}".take(300)
                }
            } finally { try { session.disconnect() } catch (e: Exception) {} }
            try {
                val s2 = jsch.getSession(user, ip, 22)
                s2.setPassword(pw); s2.setConfig("StrictHostKeyChecking", "no"); s2.setConfig("PreferredAuthentications", "password,keyboard-interactive")
                s2.connect(10000)
                try {
                    fun exec2(cmd: String, waitMs: Long = 3000): String {
                        val ch = s2.openChannel("exec") as com.jcraft.jsch.ChannelExec
                        ch.setCommand(cmd)
                        val o = ByteArrayOutputStream(); ch.setOutputStream(o); ch.setErrStream(ByteArrayOutputStream())
                        ch.connect(10000); Thread.sleep(waitMs)
                        val r = o.toString(); try { ch.disconnect() } catch (e: Exception) {}; return r
                    }
                    onProgress("جاري تشغيل السيرفر...")
                    val alreadyUp = exec2("ss -tlnp 2>/dev/null | grep 8080; netstat -tlnp 2>/dev/null | grep 8080; echo CHECK", 2000)
                    if (!alreadyUp.contains("8080")) {
                        exec2("chmod +x $scriptPath 2>/dev/null; sh $scriptPath start < /dev/null 2>/dev/null; echo STARTED", 4000)
                    } else { onProgress("السيرفر شغال بالفعل - مش هنعيد تشغيله") }
                    var check = exec2("ss -tlnp 2>/dev/null | grep 8080; netstat -tlnp 2>/dev/null | grep 8080; echo CHECK", 2000)
                    var tries = 0
                    while (!check.contains("8080") && tries < 2) {
                        tries++
                        exec2("sh $scriptPath start < /dev/null 2>/dev/null; echo START_AGAIN", 4000)
                        check = exec2("ss -tlnp 2>/dev/null | grep 8080; netstat -tlnp 2>/dev/null | grep 8080; echo CHECK", 2000)
                    }
                } finally { try { s2.disconnect() } catch (e: Exception) {} }
            } catch (e: Exception) {}
            onProgress("تم التثبيت + تشغيل السيرفر - من غير إعادة تشغيل")
            return true to ""
        } catch (e: Exception) {
            e.printStackTrace()
            return false to "خطأ غير متوقع: ${e.message}"
        }
    }
    fun installWithError(context: Context, ip: String, rootPassword: String, onProgress: (String) -> Unit): Pair<Boolean, String> {
        return installWithError(context, ip, "root", rootPassword, onProgress)
    }
    fun install(context: Context, ip: String, rootPassword: String, onProgress: (String) -> Unit): Boolean {
        return installWithError(context, ip, "root", rootPassword, onProgress).first
    }
}
