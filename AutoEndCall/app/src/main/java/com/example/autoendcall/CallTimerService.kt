package com.example.autoendcall

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.telecom.TelecomManager
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.text.DateFormat
import java.util.Date

/**
 * Foreground service that watches the phone's call state.
 * When a call becomes active (OFFHOOK) it starts a timer; when the timer
 * runs out it hangs up via TelecomManager.endCall().
 */
class CallTimerService : Service() {

    companion object {
        private const val TAG = "AutoEndCall"
        private const val CHANNEL_ID = "call_timer"
        private const val NOTIF_ID = 1
        private const val WARN_BEFORE_MS = 30_000L

        fun start(c: Context) {
            ContextCompat.startForegroundService(c, Intent(c, CallTimerService::class.java))
        }

        fun stop(c: Context) {
            c.stopService(Intent(c, CallTimerService::class.java))
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var telephony: TelephonyManager
    private var callback: Any? = null           // TelephonyCallback or PhoneStateListener
    private var timerRunning = false

    private val endCallRunnable = Runnable { endCallNow() }
    private val warnRunnable = Runnable { vibrateWarning() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startInForeground(idleText())
        telephony = getSystemService(TelephonyManager::class.java)
        registerCallListener()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Settings may have changed; refresh the notification text.
        if (!timerRunning) updateNotification(idleText())
        return START_STICKY
    }

    override fun onDestroy() {
        cancelTimer()
        unregisterCallListener()
        super.onDestroy()
    }

    // ---- Call state -------------------------------------------------------

    private fun onCallState(state: Int) {
        Log.d(TAG, "call state = $state")
        when (state) {
            TelephonyManager.CALL_STATE_OFFHOOK -> if (!timerRunning) startTimer()
            TelephonyManager.CALL_STATE_IDLE -> {
                cancelTimer()
                updateNotification(idleText())
            }
            // RINGING: do nothing until the call is picked up
        }
    }

    @SuppressLint("MissingPermission")
    private fun registerCallListener() {
        if (!hasPerm(Manifest.permission.READ_PHONE_STATE)) {
            Log.w(TAG, "READ_PHONE_STATE not granted")
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val cb = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                override fun onCallStateChanged(state: Int) = onCallState(state)
            }
            telephony.registerTelephonyCallback(mainExecutor, cb)
            callback = cb
        } else {
            @Suppress("DEPRECATION")
            val l = object : PhoneStateListener() {
                @Deprecated("Deprecated in Java")
                override fun onCallStateChanged(state: Int, phoneNumber: String?) = onCallState(state)
            }
            @Suppress("DEPRECATION")
            telephony.listen(l, PhoneStateListener.LISTEN_CALL_STATE)
            callback = l
        }
    }

    private fun unregisterCallListener() {
        val cb = callback ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && cb is TelephonyCallback) {
            telephony.unregisterTelephonyCallback(cb)
        } else if (cb is PhoneStateListener) {
            @Suppress("DEPRECATION")
            telephony.listen(cb, PhoneStateListener.LISTEN_NONE)
        }
        callback = null
    }

    // ---- Timer -----------------------------------------------------------

    private fun startTimer() {
        val limitMs = Prefs.minutes(this) * 60_000L
        timerRunning = true
        handler.postDelayed(endCallRunnable, limitMs)
        if (Prefs.warn(this) && limitMs > WARN_BEFORE_MS) {
            handler.postDelayed(warnRunnable, limitMs - WARN_BEFORE_MS)
        }
        val endAt = DateFormat.getTimeInstance(DateFormat.MEDIUM).format(Date(System.currentTimeMillis() + limitMs))
        updateNotification(getString(R.string.notif_counting, endAt))
    }

    private fun cancelTimer() {
        handler.removeCallbacks(endCallRunnable)
        handler.removeCallbacks(warnRunnable)
        timerRunning = false
    }

    @SuppressLint("MissingPermission")
    private fun endCallNow() {
        timerRunning = false
        if (!hasPerm(Manifest.permission.ANSWER_PHONE_CALLS)) {
            Log.w(TAG, "ANSWER_PHONE_CALLS not granted – cannot end call")
            updateNotification(getString(R.string.notif_no_perm))
            return
        }
        try {
            val telecom = getSystemService(TelecomManager::class.java)
            @Suppress("DEPRECATION")
            val ok = telecom.endCall()
            Log.i(TAG, "endCall() returned $ok")
            updateNotification(getString(if (ok) R.string.notif_ended else R.string.notif_failed))
        } catch (e: Exception) {
            Log.e(TAG, "endCall failed", e)
            updateNotification(getString(R.string.notif_failed))
        }
    }

    private fun vibrateWarning() {
        val vib: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Vibrator::class.java)
        }
        vib.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 300, 200, 300), -1))
    }

    // ---- Notification ----------------------------------------------------

    private fun idleText() = getString(R.string.notif_idle, Prefs.minutes(this))

    private fun createChannel() {
        val ch = NotificationChannel(CHANNEL_ID, getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    private fun buildNotification(text: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_call)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(open)
            .build()
    }

    private fun startInForeground(text: String) {
        val n = buildNotification(text)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification(text))
    }

    private fun hasPerm(p: String) =
        ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED
}
