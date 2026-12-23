package com.companion.bluecat

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var tvSizeLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        tvSizeLabel = findViewById(R.id.tvSizeLabel)

        findViewById<Button>(R.id.btnOverlayPerm).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            } else {
                Toast.makeText(this, "Overlay permission already enabled!", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.btnVideoPerm).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        findViewById<Button>(R.id.btnStart).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Please allow Display Over Other Apps first", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val svc = Intent(this, PetOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(svc)
            } else {
                startService(svc)
            }
            tvStatus.text = "Companion is running on your screen!"
        }

        findViewById<Button>(R.id.btnStop).setOnClickListener {
            stopService(Intent(this, PetOverlayService::class.java))
            tvStatus.text = "Companion stopped"
        }

        findViewById<Button>(R.id.btnTestWake).setOnClickListener {
            sendBroadcast(Intent(PetOverlayService.ACTION_TEST_WAKE).setPackage(packageName))
        }
        findViewById<Button>(R.id.btnTestBye).setOnClickListener {
            sendBroadcast(Intent(PetOverlayService.ACTION_TEST_BYE).setPackage(packageName))
        }
        findViewById<Button>(R.id.btnTestSleep).setOnClickListener {
            sendBroadcast(Intent(PetOverlayService.ACTION_TEST_SLEEP).setPackage(packageName))
        }

        val seekSize = findViewById<SeekBar>(R.id.seekSize)
        val currentPct = (PetPreferences.getScale(this) * 100).toInt()
        seekSize.progress = (currentPct - 70).coerceIn(0, 70)
        seekSize.max = 70
        tvSizeLabel.text = "Pet Size: $currentPct%"
        seekSize.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val pct = 70 + progress
                tvSizeLabel.text = "Pet Size: $pct%"
                PetPreferences.setScalePercent(this@MainActivity, pct)
                sendBroadcast(Intent(PetOverlayService.ACTION_RELOAD_PREFS).setPackage(packageName))
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        val switchBattery = findViewById<Switch>(R.id.switchBatteryPet)
        switchBattery.isChecked = PetPreferences.isBatteryPetEnabled(this)
        switchBattery.setOnCheckedChangeListener { _, checked ->
            PetPreferences.setBatteryPetEnabled(this, checked)
            sendBroadcast(Intent(PetOverlayService.ACTION_RELOAD_PREFS).setPackage(packageName))
        }

        val switchBubbles = findViewById<Switch>(R.id.switchSpeechBubble)
        switchBubbles.isChecked = PetPreferences.isBubblesEnabled(this)
        switchBubbles.setOnCheckedChangeListener { _, checked ->
            PetPreferences.setBubblesEnabled(this, checked)
            sendBroadcast(Intent(PetOverlayService.ACTION_RELOAD_PREFS).setPackage(packageName))
        }
    }

    override fun onResume() {
        super.onResume()
        val hasOverlay = Settings.canDrawOverlays(this)
        tvStatus.text = when {
            PetPreferences.isRunning(this) -> "Companion is running smoothly"
            hasOverlay -> "Ready! Tap Start Companion"
            else -> "Step 1: Allow Display Over Other Apps"
        }
    }
}
