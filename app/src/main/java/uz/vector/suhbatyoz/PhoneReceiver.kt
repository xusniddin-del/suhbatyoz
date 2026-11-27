package uz.vector.suhbatyoz

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

/**
 * Qo'ng'iroq holatini ushlaydi. Accessibility ishlatmaydi — bu oddiy,
 * standart usul. Qo'ng'iroq boshlanganda RecorderService'ni uyg'otadi,
 * tugaganda to'xtatadi.
 */
class PhoneReceiver : BroadcastReceiver() {

    companion object {
        @Volatile var wasRinging = false
        @Volatile var offhook = false
        @Volatile var lastNumber: String? = null
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val prefs = ctx.getSharedPreferences("s", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("enabled", true)) return

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
        @Suppress("DEPRECATION")
        val num = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
        if (!num.isNullOrBlank()) lastNumber = num

        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                wasRinging = true
            }
            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                if (!offhook) {
                    offhook = true
                    val svc = Intent(ctx, RecorderService::class.java)
                        .putExtra(RecorderService.EX_ACTION, RecorderService.A_START)
                        .putExtra(RecorderService.EX_NUMBER, lastNumber)
                        .putExtra(RecorderService.EX_INCOMING, wasRinging)
                    try { ContextCompat.startForegroundService(ctx, svc) } catch (e: Exception) { }
                }
            }
            TelephonyManager.EXTRA_STATE_IDLE -> {
                if (offhook) {
                    val svc = Intent(ctx, RecorderService::class.java)
                        .putExtra(RecorderService.EX_ACTION, RecorderService.A_STOP)
                    try {
                        ctx.startService(svc)
                    } catch (e: Exception) {
                        try { ContextCompat.startForegroundService(ctx, svc) } catch (x: Exception) { }
                    }
                }
                offhook = false
                wasRinging = false
                lastNumber = null
            }
        }
    }
}
