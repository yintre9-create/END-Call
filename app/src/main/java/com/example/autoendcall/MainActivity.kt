package com.example.autoendcall

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var minutesInput: EditText
    private lateinit var enableSwitch: SwitchCompat
    private lateinit var warnBox: CheckBox
    private lateinit var status: TextView

    private val requiredPerms: Array<String>
        get() = buildList {
            add(Manifest.permission.READ_PHONE_STATE)
            add(Manifest.permission.ANSWER_PHONE_CALLS)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        }.toTypedArray()

    private val permLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (missingPerms().isEmpty()) {
                turnOn()
            } else {
                enableSwitch.isChecked = false
                Toast.makeText(this, R.string.perm_denied, Toast.LENGTH_LONG).show()
            }
            refreshStatus()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        minutesInput = findViewById(R.id.minutes)
        enableSwitch = findViewById(R.id.enable)
        warnBox = findViewById(R.id.warn)
        status = findViewById(R.id.status)

        minutesInput.setText(Prefs.minutes(this).toString())
        warnBox.isChecked = Prefs.warn(this)
        enableSwitch.isChecked = Prefs.enabled(this) && missingPerms().isEmpty()

        findViewById<Button>(R.id.save).setOnClickListener { saveMinutes() }

        warnBox.setOnCheckedChangeListener { _, checked -> Prefs.setWarn(this, checked) }

        enableSwitch.setOnCheckedChangeListener { _, checked ->
            if (checked) {
                if (!saveMinutes()) { enableSwitch.isChecked = false; return@setOnCheckedChangeListener }
                val missing = missingPerms()
                if (missing.isEmpty()) turnOn() else permLauncher.launch(missing)
            } else {
                Prefs.setEnabled(this, false)
                CallTimerService.stop(this)
            }
            refreshStatus()
        }

        // Make sure the service is running if it was enabled before.
        if (enableSwitch.isChecked) CallTimerService.start(this)
        refreshStatus()
    }

    private fun saveMinutes(): Boolean {
        val m = minutesInput.text.toString().trim().toIntOrNull()
        if (m == null || m < 1 || m > 600) {
            minutesInput.error = getString(R.string.minutes_error)
            return false
        }
        Prefs.setMinutes(this, m)
        if (Prefs.enabled(this)) CallTimerService.start(this) // refresh notification text
        Toast.makeText(this, getString(R.string.saved, m), Toast.LENGTH_SHORT).show()
        refreshStatus()
        return true
    }

    private fun turnOn() {
        Prefs.setEnabled(this, true)
        CallTimerService.start(this)
    }

    private fun missingPerms(): Array<String> = requiredPerms.filter {
        ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
    }.toTypedArray()

    private fun refreshStatus() {
        status.text = if (Prefs.enabled(this))
            getString(R.string.status_on, Prefs.minutes(this))
        else
            getString(R.string.status_off)
    }
}
