package uz.vector.suhbatyoz

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.CallLog
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Faqat qo'ng'iroq davomida ishlaydigan foreground xizmat. Suhbatni yozadi va
 * yozish davomida telefon tepasida OVOZSIZ "Suhbat yozib olinmoqda"
 * bildirishnomasini ko'rsatadi. Qo'ng'iroq tugashi bilan o'zini to'xtatadi.
 */
class RecorderService : Service() {

    companion object {
        const val CH = "rec_silent"
        const val NID = 1001
        const val EX_ACTION = "action"
        const val EX_NUMBER = "number"
        const val EX_INCOMING = "incoming"
        const val A_START = "start"
        const val A_STOP = "stop"
        @Volatile var recording = false
    }

    private var recorder: MediaRecorder? = null
    private var file: File? = null
    private var number: String? = null
    private var startAt = 0L
    private val h = Handler(Looper.getMainLooper())

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // startForegroundService() chaqirilgani uchun 5 soniya ichida albatta
        // startForeground() chaqirilishi shart — shuning uchun har ikki holatda ham oldin shuni bajaramiz.
        startForegroundSafe()
        when (intent?.getStringExtra(EX_ACTION)) {
            A_START -> {
                number = intent.getStringExtra(EX_NUMBER)
                val incoming = intent.getBooleanExtra(EX_INCOMING, false)
                start(incoming)
            }
            else -> stopAll()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        stopAll()
        super.onDestroy()
    }

    // ---------------- Yozish ----------------

    private fun start(incoming: Boolean) {
        if (recorder != null) return
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            stopAll(); return
        }
        val dir = getExternalFilesDir("Calls") ?: File(filesDir, "Calls")
        dir.mkdirs()
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val out = File(dir, "${stamp}_${if (incoming) "IN" else "OUT"}_${clean(number)}.m4a")

        // Android 10+ da qo'ng'iroq liniyasi oddiy ilovalarga yopiq, shuning uchun mos manbani tanlaymiz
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
                recording = true
                startAt = System.currentTimeMillis()
                updateNotif()
                return
            } catch (e: Exception) {
                try { r.release() } catch (x: Exception) { }
                out.delete()
            }
        }
        stopAll()
    }

    private fun newRecorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this)
        else @Suppress("DEPRECATION") MediaRecorder()

    private fun stopAll() {
        val r = recorder
        recorder = null
        recording = false
        if (r != null) {
            try { r.stop() } catch (e: Exception) { }
            try { r.release() } catch (e: Exception) { }
        }
        val f = file
        file = null
        val known = number
        number = null

        if (f != null) {
            if (f.length() < 1024) f.delete()
            else if (known.isNullOrBlank()) h.postDelayed({ renameFromLog(f) }, 1500)
        }

        try {
            if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE)
            else @Suppress("DEPRECATION") stopForeground(true)
        } catch (e: Exception) { }
        stopSelf()
    }

    private fun renameFromLog(f: File) {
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
            CH,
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

    private fun buildNotif(): Notification {
        val pi = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val b = Notification.Builder(this, CH)
            .setSmallIcon(R.drawable.ic_rec)
            .setContentTitle("🔴 Suhbat yozib olinmoqda")
            .setContentText(if (number.isNullOrBlank()) "Qo'ng'iroq yozilyapti" else number)
            .setColor(0xFFEF4444.toInt())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_STATUS)
            .setContentIntent(pi)
        if (recording) b.setUsesChronometer(true).setWhen(startAt).setShowWhen(true)
        return b.build()
    }

    private fun startForegroundSafe() {
        val n = buildNotif()
        try {
            if (Build.VERSION.SDK_INT >= 30)
                startForeground(NID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            else startForeground(NID, n)
        } catch (e: Exception) {
            try { startForeground(NID, n) } catch (x: Exception) { }
        }
    }

    private fun updateNotif() {
        try { nm().notify(NID, buildNotif()) } catch (e: Exception) { }
    }
}
