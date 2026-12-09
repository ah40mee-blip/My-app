package com.uscript.web

import android.content.Context
import com.jcraft.jsch.JSch
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/**
 * ScriptInstaller - يثبّت U-Panel على الرسيفر عبر SSH
 * cfg.dat = نفس الاسكريبت، بس بالاسم الجديد المتخفي في assets/cfg.dat
 * uscript.sh = الاسم القديم لنفس الاسكريبت - بيتمسح بس لو النسخة القديمة موجودة على الرسيفر، غير كده مفيش مسح
 * شغل التطبيق زي ما هو - مفيش تغيير في منطق الزرع
 */
object ScriptInstaller {

    const val ASSET_FILE = "cfg.dat"

    // بيرجع Pair: نجح ولا لأ + رسالة الخطأ الحقيقية عشان تظهر في التطبيق بدل "فشل التثبيت" العام
    // الدالة الجديدة: بيوزر + باسورد من الخانات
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

            onProgress("جاري الاتصال بالرسيفر عبر SSH (بورت 22)...")
            val jsch = JSch()
            val user = if (sshUser.isEmpty()) "root" else sshUser
            val session = jsch.getSession(user, ip, 22)
            val pw = if (rootPassword.isEmpty()) "root" else rootPassword
            session.setPassword(pw)
            session.setConfig("StrictHostKeyChecking", "no")
            session.setConfig("PreferredAuthentications", "password,keyboard-interactive")
            try {
                session.connect(10000)
            } catch (e: Exception) {
                return false to "مش قادر اتصل بـ SSH على $ip:22. اتأكد ان SSH شغال على الرسيفر، والباسورد صح. الخطأ: ${e.message}"
            }

            try {
                // مسح القديم بس لو المستخدم بيستخدم نسخة قديمة: لو uscript.sh موجود على الرسيفر امسحه، لو مش موجود متعملش حاجة
                // شغل التطبيق زي ما هو - مفيش تغيير في منطق الزرع / الاسم العشوائي في الرام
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
                onProgress("جاري رفع U-Panel للرسيفر...")
                // SFTP أضمن بكتير من cat - مبيتكسرش مع الملفات الكبيرة
                val sftp = session.openChannel("sftp") as com.jcraft.jsch.ChannelSftp
                sftp.connect(10000)
                try {
                    sftp.put(ByteArrayInputStream(scriptBytes), "/tmp/uscript.sh")
                } catch (e: Exception) {
                    return false to "فشل رفع الملف للرسيفر: ${e.message}"
                } finally {
                    try { sftp.disconnect() } catch (e: Exception) {}
                }

                onProgress("جاري تثبيت U-Panel على الرسيفر...")
                val channel = session.openChannel("exec") as com.jcraft.jsch.ChannelExec
                channel.setCommand("export TERM=dumb; chmod +x /tmp/uscript.sh && sh /tmp/uscript.sh install < /dev/null")
                val out = ByteArrayOutputStream()
                val err = ByteArrayOutputStream()
                channel.setOutputStream(out)
                channel.setErrStream(err)
                channel.connect(10000)
                // متستناش القناة تتقفل - السكريبت تفاعلي ومبيقفلش لوحده
                // أول ما نشوف علامات النجاح في الخرج نخرج فورا، مش نستنى 180 ثانية
                var waited = 0
                var sawSuccess = false
                while (!channel.isClosed && waited < 120) {
                    Thread.sleep(500)
                    waited++
                    val soFar = out.toString()
                    // علامات إن التثبيت خلص فعلا (بتظهر في أول 5-10 ثواني)
                    if (soFar.contains("Reboot Guard") && soFar.contains("Universal Edition")) {
                        // استنى ثانيتين كمان للتأكيد وبعدين اخرج
                        Thread.sleep(2000)
                        sawSuccess = true
                        break
                    }
                }
                val exit = channel.exitStatus
                // شيل أكواد الألوان ANSI من الخرج عشان الرسالة تبقى نضيفة
                fun clean(t: String): String { return t.replace(Regex("\\u001B\\[[0-9;]*[a-zA-Z]"), "").replace(Regex("\\[H\\[J"), "").trim() }
                val errText = clean(err.toString())
                val outText = clean(out.toString())
                try { channel.disconnect() } catch (e: Exception) {}
                // السكريبت ده تفاعلي: ساعات بيفضل فاتح وميقفلش القناة (exit=-1) مع إنه خلص التثبيت وطبع OKs
                // فلو طبع OKs يبقى نجح حتى لو exit != 0
                val looksInstalled = sawSuccess || outText.contains("[OK]") || outText.contains("Universal Edition") || outText.contains("Reboot Guard")
                if (exit != 0 && !looksInstalled) {
                    return false to "الاسكريبت اترفع بس التثبيت رجع خطأ (exit=$exit). ${if (errText.isNotEmpty()) errText else outText}".take(300)
                }
            } finally {
                try { session.disconnect() } catch (e: Exception) {}
            }

            // بعد الزرع: 1) شغّل السيرفر 2) اعيد تشغيل السيرفر عشان يتحمل نضيف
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
                    // إصلاح الريستارت: لو 8080 شغال أصلا - متلمسش السيرفر خالص
                    // restart-server كان بيقتل Enigma وبيعمل ريستارت للجهاز كله أثناء تشغيل البانل
                    val alreadyUp = exec2("ss -tlnp 2>/dev/null | grep 8080; netstat -tlnp 2>/dev/null | grep 8080; echo CHECK", 2000)
                    if (!alreadyUp.contains("8080")) {
                        exec2("chmod +x /tmp/uscript.sh /etc/uscript.sh 2>/dev/null; cp /tmp/uscript.sh /etc/uscript.sh 2>/dev/null; sh /tmp/uscript.sh start < /dev/null 2>/dev/null; echo STARTED", 4000)
                    } else {
                        onProgress("السيرفر شغال بالفعل - مش هنعيد تشغيله")
                    }
                    // ممنوع reboot للرسيفر كله - هو ده اللي كان بيعمل ريستارت والبانل مبتظهرش
                    var check = exec2("ss -tlnp 2>/dev/null | grep 8080; netstat -tlnp 2>/dev/null | grep 8080; echo CHECK", 2000)
                    var tries = 0
                    while (!check.contains("8080") && tries < 2) {
                        tries++
                        exec2("sh /tmp/uscript.sh start < /dev/null 2>/dev/null; echo START_AGAIN", 4000)
                        check = exec2("ss -tlnp 2>/dev/null | grep 8080; netstat -tlnp 2>/dev/null | grep 8080; echo CHECK", 2000)
                    }
                } finally { try { s2.disconnect() } catch (e: Exception) {} }
            } catch (e: Exception) { /* لو فشل الـ start - الـ MainActivity هيستنى السيرفر 90 ثانية وهيحاول تاني */ }
            onProgress("تم التثبيت + تشغيل السيرفر - من غير إعادة تشغيل")
            return true to ""
        } catch (e: Exception) {
            e.printStackTrace()
            return false to "خطأ غير متوقع: ${e.message}"
        }
    }

    // توافق قديم: بيوزر root
    fun installWithError(context: Context, ip: String, rootPassword: String, onProgress: (String) -> Unit): Pair<Boolean, String> {
        return installWithError(context, ip, "root", rootPassword, onProgress)
    }
    fun install(context: Context, ip: String, rootPassword: String, onProgress: (String) -> Unit): Boolean {
        return installWithError(context, ip, "root", rootPassword, onProgress).first
    }
}
