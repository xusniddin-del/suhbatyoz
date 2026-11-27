package uz.vector.suhbatyoz

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

class MainActivity : Activity() {

    private val blue = Color.parseColor("#2563EB")
    private val bgc = Color.parseColor("#0B1020")
    private val cardc = Color.parseColor("#151C38")
    private val dark = Color.parseColor("#24305E")
    private val txt = Color.parseColor("#EEF2FF")
    private val mut = Color.parseColor("#93A0C4")

    private lateinit var root: LinearLayout
    private lateinit var statusBox: LinearLayout
    private lateinit var statsText: TextView
    private lateinit var listBox: LinearLayout

    private var player: MediaPlayer? = null
    private var playingPath: String? = null
    private val durCache = HashMap<String, Long>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bgc
        window.navigationBarColor = bgc

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(bgc)
        root = vbox()
        root.setPadding(dp(18), dp(24), dp(18), dp(32))
        scroll.addView(root)
        setContentView(scroll)

        buildHeader()
        statusBox = vbox()
        root.addView(statusBox)
        statsText = tv("", 13f, mut, true)
        statsText.setPadding(dp(4), dp(20), dp(4), dp(4))
        root.addView(statsText)
        listBox = vbox()
        root.addView(listBox)

        val note = tv(
            "Bildirishnoma ilova o'rnatilgan telefonda chiqadi. Ba'zi davlatlarda suhbatni yozish uchun suhbatdoshni ogohlantirish talab qilinadi.",
            11f, mut
        )
        note.setPadding(dp(4), dp(20), dp(4), 0)
        root.addView(note)
    }

    override fun onResume() {
        super.onResume()
        renderStatus()
        renderList()
    }

    override fun onPause() {
        super.onPause()
        stopPlayer()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        renderStatus()
    }

    // ---------------- UI yordamchilari ----------------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun vbox(): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        return l
    }

    private fun tv(s: String, size: Float, color: Int, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.typeface = Typeface.DEFAULT_BOLD
        return t
    }

    private fun rounded(color: Int, r: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = dp(r).toFloat()
        return g
    }

    private fun card(): LinearLayout {
        val c = vbox()
        c.background = rounded(cardc, 18)
        c.setPadding(dp(16), dp(14), dp(16), dp(14))
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(10)
        c.layoutParams = lp
        return c
    }

    private fun button(label: String, color: Int, onClick: () -> Unit): Button {
        val b = Button(this)
        b.text = label
        b.isAllCaps = false
        b.setTextColor(Color.WHITE)
        b.textSize = 14f
        b.typeface = Typeface.DEFAULT_BOLD
        b.background = rounded(color, 14)
        b.stateListAnimator = null
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48))
        lp.topMargin = dp(10)
        b.layoutParams = lp
        b.setOnClickListener { onClick() }
        return b
    }

    private fun iconBtn(label: String, color: Int, onClick: () -> Unit): TextView {
        val t = tv(label, 15f, Color.WHITE, true)
        t.gravity = Gravity.CENTER
        t.background = rounded(color, 12)
        val lp = LinearLayout.LayoutParams(dp(42), dp(42))
        lp.leftMargin = dp(6)
        t.layoutParams = lp
        t.setOnClickListener { onClick() }
        return t
    }

    private fun buildHeader() {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        val logo = tv("●", 20f, Color.parseColor("#EF4444"), true)
        logo.gravity = Gravity.CENTER
        logo.background = rounded(blue, 14)
        logo.layoutParams = LinearLayout.LayoutParams(dp(46), dp(46))
        val col = vbox()
        col.setPadding(dp(12), 0, 0, 0)
        col.addView(tv("SuhbatYoz", 20f, txt, true))
        col.addView(tv("Qo'ng'iroqlarni avtomatik yozib olish", 12f, mut))
        row.addView(logo)
        row.addView(col)
        root.addView(row)
    }

    // ---------------- Holat ----------------

    private fun neededPerms(): Array<String> {
        val p = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG
        )
        if (Build.VERSION.SDK_INT >= 33) p.add(Manifest.permission.POST_NOTIFICATIONS)
        return p.toTypedArray()
    }

    private fun permsOk() = neededPerms().all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    private fun serviceOn(): Boolean {
        val s = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return s.split(':').any { it.startsWith("$packageName/") && it.endsWith("CallRecordService") }
    }

    private fun batteryOk(): Boolean =
        (getSystemService(POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(packageName)

    private fun renderStatus() {
        statusBox.removeAllViews()
        val prefs = getSharedPreferences("s", MODE_PRIVATE)
        val p = permsOk()
        val s = serviceOn()
        val bat = batteryOk()
        val ready = p && s

        val main = card()
        main.background = rounded(if (ready) Color.parseColor("#123524") else Color.parseColor("#3A1620"), 18)
        main.addView(tv(if (ready) "🟢 Tayyor — qo'ng'iroqlar avtomatik yoziladi" else "🔴 Sozlash kerak", 15f, txt, true))
        val sub = tv(
            if (ready) "Suhbat paytida tepada ovozsiz «Suhbat yozib olinmoqda» bildirishnomasi turadi."
            else "Quyidagi qadamlarni bajaring — 1 daqiqa ham ketmaydi.",
            12f, mut
        )
        sub.setPadding(0, dp(4), 0, 0)
        main.addView(sub)
        statusBox.addView(main)

        val c1 = card()
        c1.addView(tv((if (p) "✅ " else "1️⃣ ") + "Ruxsatlar", 14f, txt, true))
        c1.addView(tv("Mikrofon, qo'ng'iroq holati, qo'ng'iroqlar jurnali, bildirishnoma", 12f, mut))
        if (!p) c1.addView(button("Ruxsat berish", blue) { requestPermissions(neededPerms(), 7) })
        statusBox.addView(c1)

        val c2 = card()
        c2.addView(tv((if (s) "✅ " else "2️⃣ ") + "Yozish xizmati", 14f, txt, true))
        c2.addView(
            tv(
                "Sozlamalar → Maxsus imkoniyatlar → SuhbatYoz → Yoqish.\n" +
                    "Yoqilmasa: «Ilova haqida» → ⋮ → «Cheklangan sozlamalarga ruxsat berish», keyin qayta urining.",
                12f, mut
            )
        )
        if (!s) {
            c2.addView(button("Xizmatni yoqish", blue) {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            })
            c2.addView(button("Ilova haqida (cheklangan sozlamalar)", dark) {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            })
        }
        statusBox.addView(c2)

        val c3 = card()
        c3.addView(tv((if (bat) "✅ " else "3️⃣ ") + "Fonda uzluksiz ishlash (tavsiya)", 14f, txt, true))
        c3.addView(tv("Telefon ilovani o'chirib qo'ymasligi uchun batareya cheklovini olib tashlang.", 12f, mut))
        if (!bat) c3.addView(button("Batareya cheklovini o'chirish", dark) {
            try {
                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
            } catch (e: Exception) { }
        })
        statusBox.addView(c3)

        val c4 = card()
        val sw = Switch(this)
        sw.text = "Avto-yozish yoqilgan"
        sw.setTextColor(txt)
        sw.textSize = 14f
        sw.isChecked = prefs.getBoolean("enabled", true)
        sw.setOnCheckedChangeListener { _, v -> prefs.edit().putBoolean("enabled", v).apply() }
        c4.addView(sw)
        statusBox.addView(c4)
    }

    // ---------------- Yozuvlar ro'yxati ----------------

    private fun files(): List<File> {
        val dir = getExternalFilesDir("Calls") ?: return emptyList()
        return (dir.listFiles() ?: arrayOf()).filter { it.isFile && it.length() > 0 }
            .sortedByDescending { it.lastModified() }
    }

    private fun duration(f: File): Long = durCache.getOrPut(f.absolutePath + ":" + f.length()) {
        try {
            val r = MediaMetadataRetriever()
            r.setDataSource(f.absolutePath)
            val d = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            r.release()
            d
        } catch (e: Exception) { 0L }
    }

    private fun mmss(ms: Long): String {
        val s = ms / 1000
        return if (s >= 3600) String.format(Locale.US, "%d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
        else String.format(Locale.US, "%02d:%02d", s / 60, s % 60)
    }

    private fun renderList() {
        listBox.removeAllViews()
        val fs = files()
        val total = fs.sumOf { duration(it) }
        statsText.text = "YOZUVLAR · ${fs.size} ta · jami ${mmss(total)}"

        if (fs.isEmpty()) {
            val c = card()
            c.addView(tv("Hali yozuv yo'q. Qo'ng'iroq qiling yoki qabul qiling — avtomatik yoziladi.", 13f, mut))
            listBox.addView(c)
            return
        }

        val inFmt = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
        val outFmt = SimpleDateFormat("dd.MM.yyyy  HH:mm", Locale.US)

        for (f in fs) {
            val parts = f.nameWithoutExtension.split("_")
            val date = try {
                outFmt.format(inFmt.parse(parts[0] + "_" + parts[1])!!)
            } catch (e: Exception) { "" }
            val dir = parts.getOrNull(2)
            val num = parts.getOrNull(3)?.takeIf { it.isNotBlank() && it != "unknown" } ?: "Noma'lum raqam"
            val arrow = if (dir == "IN") "↙ Kiruvchi" else "↗ Chiquvchi"

            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.background = rounded(cardc, 16)
            row.setPadding(dp(12), dp(10), dp(8), dp(10))
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.topMargin = dp(8)
            row.layoutParams = lp

            val playing = playingPath == f.absolutePath
            val play = iconBtn(if (playing) "❚❚" else "▶", blue) { togglePlay(f) }
            (play.layoutParams as LinearLayout.LayoutParams).leftMargin = 0

            val col = vbox()
            col.setPadding(dp(12), 0, dp(6), 0)
            col.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            col.addView(tv(num, 14f, txt, true))
            col.addView(tv("$arrow · $date · ${mmss(duration(f))}", 11.5f, mut))

            row.addView(play)
            row.addView(col)
            row.addView(iconBtn("⤴", dark) { share(f) })
            row.addView(iconBtn("🗑", dark) { confirmDelete(f) })
            listBox.addView(row)
        }
    }

    private fun togglePlay(f: File) {
        if (playingPath == f.absolutePath) {
            stopPlayer(); renderList(); return
        }
        stopPlayer()
        try {
            val mp = MediaPlayer()
            mp.setDataSource(f.absolutePath)
            mp.prepare()
            mp.start()
            mp.setOnCompletionListener { stopPlayer(); renderList() }
            player = mp
            playingPath = f.absolutePath
        } catch (e: Exception) {
            Toast.makeText(this, "Eshitib bo'lmadi", Toast.LENGTH_SHORT).show()
        }
        renderList()
    }

    private fun stopPlayer() {
        try { player?.stop() } catch (e: Exception) { }
        try { player?.release() } catch (e: Exception) { }
        player = null
        playingPath = null
    }

    private fun share(f: File) {
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.files", f)
            val i = Intent(Intent.ACTION_SEND)
            i.type = "audio/mp4"
            i.putExtra(Intent.EXTRA_STREAM, uri)
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(Intent.createChooser(i, "Yozuvni yuborish"))
        } catch (e: Exception) {
            Toast.makeText(this, "Yuborib bo'lmadi", Toast.LENGTH_SHORT).show()
        }
    }

    private fun confirmDelete(f: File) {
        AlertDialog.Builder(this)
            .setTitle("Yozuv o'chirilsinmi?")
            .setMessage(f.name)
            .setPositiveButton("O'chirish") { _, _ ->
                if (playingPath == f.absolutePath) stopPlayer()
                f.delete()
                renderList()
            }
            .setNegativeButton("Bekor", null)
            .show()
    }
}
