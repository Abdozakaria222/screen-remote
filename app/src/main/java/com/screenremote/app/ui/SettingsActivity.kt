package com.screenremote.app.ui

import android.os.Bundle
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import com.screenremote.app.R
import com.screenremote.app.store.Settings

class SettingsActivity : AppCompatActivity() {

    private lateinit var settings: Settings

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        settings = Settings(this)

        val haptics = findViewById<SwitchCompat>(R.id.swHaptics)
        val keepAlive = findViewById<SwitchCompat>(R.id.swKeepAlive)
        val accel = findViewById<SwitchCompat>(R.id.swAccel)
        val seekInitial = findViewById<SeekBar>(R.id.seekInitial)
        val seekInterval = findViewById<SeekBar>(R.id.seekInterval)
        val txtInitial = findViewById<TextView>(R.id.txtInitial)
        val txtInterval = findViewById<TextView>(R.id.txtInterval)

        haptics.isChecked = settings.haptics
        keepAlive.isChecked = settings.keepAlive
        accel.isChecked = settings.acceleration

        seekInitial.progress = (settings.repeatInitialDelay - 100).coerceIn(0, seekInitial.max)
        seekInterval.progress = (settings.repeatInterval - 40).coerceIn(0, seekInterval.max)
        txtInitial.text = "مهلة بدء التكرار: ${settings.repeatInitialDelay} ms"
        txtInterval.text = "الفاصل بين التكرارات: ${settings.repeatInterval} ms"

        haptics.setOnCheckedChangeListener { _, v -> settings.haptics = v }
        keepAlive.setOnCheckedChangeListener { _, v -> settings.keepAlive = v }
        accel.setOnCheckedChangeListener { _, v -> settings.acceleration = v }

        seekInitial.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val value = 100 + progress
                settings.repeatInitialDelay = value
                txtInitial.text = "مهلة بدء التكرار: $value ms"
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        seekInterval.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val value = 40 + progress
                settings.repeatInterval = value
                txtInterval.text = "الفاصل بين التكرارات: $value ms"
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
    }
}
