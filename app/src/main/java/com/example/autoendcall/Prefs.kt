package com.example.autoendcall

import android.content.Context

object Prefs {
    private const val FILE = "settings"
    private const val KEY_MINUTES = "minutes"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_WARN = "warn"

    private fun sp(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun minutes(c: Context): Int = sp(c).getInt(KEY_MINUTES, 5)
    fun setMinutes(c: Context, v: Int) = sp(c).edit().putInt(KEY_MINUTES, v).apply()

    fun enabled(c: Context): Boolean = sp(c).getBoolean(KEY_ENABLED, false)
    fun setEnabled(c: Context, v: Boolean) = sp(c).edit().putBoolean(KEY_ENABLED, v).apply()

    /** Vibrate 30 seconds before the call is ended. */
    fun warn(c: Context): Boolean = sp(c).getBoolean(KEY_WARN, true)
    fun setWarn(c: Context, v: Boolean) = sp(c).edit().putBoolean(KEY_WARN, v).apply()
}
