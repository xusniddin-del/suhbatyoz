package uz.vector.suhbatyoz

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import android.telephony.TelephonyManager
import android.view.accessibility.AccessibilityEvent
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Qo'ng'iroq boshlanishini sezadi, suhbatni yozib oladi va yozish davomida
 * telefon tepasida OVOZSIZ "Suhbat yozib olinmoqda" bildirishnomasini ko'rsatadi.
 */
class CallRecordService : AccessibilityService() {

    companion object {
        const val CHANNEL_ID = "rec_silent"
        const val NOTIF_ID = 1001
    }

    private var recorder: MediaRecorder? = null
    private var file: File? = null
    private var incoming = false
    private var lastNumber: String? = null
    private val handler = Handler(Looper.getMainLooper())

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val state = i.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
            @Suppress("DEPRECATION")
            val num = i.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
            if (!num.isNullOrBlank()) lastNumber = num
            when (state) {
                TelephonyManager.EXTRA_STATE_RINGING -> if (recorder == null) incoming = true
                TelephonyManager.EXTRA_STATE_OFFHOOK -> startRecording()
                TelephonyManager.EXTRA_STATE_IDLE -> stopRecording()
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        createChannel()
        val filter = IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(receiver, filter)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onDestroy() {
        stopRecording()
        try { unregisterReceiver(receiver) } catch (e: Exception) { }
        super.onDestroy()
    }

    // ---------------- Yozish ----------------

    private fun startRecording() {
        if (recorder != null) return
        if (!getSharedPreferences("s", MODE_PRIVATE).getBoolean("enabled", true)) return
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return

        val dir = getExternalFilesDir("Calls") ?: File(filesDir, "Calls")
        dir.mkdirs()
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val out = File(dir, "${stamp}_${if (incoming) "IN" else "OUT"}_${clean(lastNumber)}.m4a")

        // Android 10+ da VOICE_CALL oddiy ilovalarga yopiq, shuning uchun mos manbani tanlaymiz
        val sources = if (Build.VERSION.SDK_INT >= 29) {
            intArrayOf(MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC)
        } else {
            intArrayOf(
                MediaRecorder.AudioSource.VOICE_CALL,
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                MediaRecorder.AudioSource.MIC
            )
        }

        for (src in sources) {
            val r = newRecorder()
            try {
                r.setAudioSource(src)
                r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                r.setAudioEncodingBitRate(64000)
                r.setAudioSamplingRate(44100)
                r.setOutputFile(out.absolutePath)
                r.prepare()
                r.start()
                recorder = r
                file = out
                showNotification(lastNumber)
                return
            } catch (e: Exception) {
                try { r.release() } catch (x: Exception) { }
                out.delete()
            }
        }
    }

    private fun newRecorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this)
        else @Suppress("DEPRECATION") MediaRecorder()

    private fun stopRecording() {
        val r = recorder
        if (r == null) {
            incoming = false
            lastNumber = null
            return
        }
        recorder = null
        try { r.stop() } catch (e: Exception) { }
        try { r.release() } catch (e: Exception) { }
        cancelNotification()

        val f = file
        file = null
        val known = lastNumber
        incoming = false
        lastNumber = null

        if (f == null) return
        if (f.length() < 1024) { f.delete(); return }
        // Raqam noma'lum bo'lsa (ko'pincha chiquvchi qo'ng'iroq) — jurnaldan olamiz
        if (known.isNullOrBlank()) handler.postDelayed({ renameFromCallLog(f) }, 1500)
    }

    private fun renameFromCallLog(f: File) {
        if (checkSelfPermission(Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) return
        try {
            contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls.NUMBER),
                null, null,
                CallLog.Calls.DATE + " DESC"
            )?.use { c ->
                if (c.moveToFirst()) {
                    val n = c.getString(0)
                    if (!n.isNullOrBlank() && f.name.endsWith("_unknown.m4a")) {
                        val nf = File(f.parentFile, f.name.replace("_unknown.m4a", "_${clean(n)}.m4a"))
                        f.renameTo(nf)
                    }
                }
            }
        } catch (e: Exception) { }
    }

    private fun clean(n: String?): String {
        val s = n?.filter { it.isDigit() || it == '+' } ?: ""
        return if (s.isEmpty()) "unknown" else s
    }

    // ---------------- Ovozsiz bildirishnoma ----------------

    private fun nm() = getSystemService(NOTIFICATION_SERVICE) as NotificationManager

    private fun createChannel() {
        val ch = NotificationChannel(
            CHANNEL_ID,
            "Yozib olish holati",
            NotificationManager.IMPORTANCE_LOW   // ovozsiz, lekin tepada ko'rinadi
        ).apply {
            description = "Suhbat yozilayotganini ko'rsatadi (ovozsiz, tebranishsiz)"
            setSound(null, null)
            enableVibration(false)
            enableLights(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm().createNotificationChannel(ch)
    }

    private fun showNotification(number: String?) {
        val pi = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_rec)
            .setContentTitle("🔴 Suhbat yozib olinmoqda")
            .setContentText(if (number.isNullOrBlank()) "Qo'ng'iroq yozilyapti" else number)
            .setColor(0xFFEF4444.toInt())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setWhen(System.currentTimeMillis())
            .setCategory(Notification.CATEGORY_STATUS)
            .setContentIntent(pi)
            .build()
        try { nm().notify(NOTIF_ID, n) } catch (e: Exception) { }
    }

    private fun cancelNotification() {
        try { nm().cancel(NOTIF_ID) } catch (e: Exception) { }
    }
}
