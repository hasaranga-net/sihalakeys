package com.sihalakeys.ime

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.RadioGroup
import android.widget.Switch
import androidx.appcompat.app.AppCompatActivity

class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val prefs = getSharedPreferences(SihalaImeService.PREFS_NAME, MODE_PRIVATE)

        findViewById<Button>(R.id.btnEnableIme).setOnClickListener {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }

        findViewById<Button>(R.id.btnSelectIme).setOnClickListener {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
        }

        val modeGroup = findViewById<RadioGroup>(R.id.modeGroup)
        when (prefs.getString(SihalaImeService.KEY_MODE, "phonetic")) {
            "wijesekera" -> modeGroup.check(R.id.radioWijesekera)
            "english" -> modeGroup.check(R.id.radioEnglish)
            else -> modeGroup.check(R.id.radioPhonetic)
        }
        modeGroup.setOnCheckedChangeListener { _, checkedId ->
            val mode = when (checkedId) {
                R.id.radioWijesekera -> "wijesekera"
                R.id.radioEnglish -> "english"
                else -> "phonetic"
            }
            prefs.edit().putString(SihalaImeService.KEY_MODE, mode).apply()
        }

        val themeGroup = findViewById<RadioGroup>(R.id.themeGroup)
        when (prefs.getString(SihalaImeService.KEY_THEME, Themes.FLORIS_DARK.id)) {
            Themes.FLORIS_LIGHT.id -> themeGroup.check(R.id.radioThemeLight)
            Themes.FLORIS_AMOLED.id -> themeGroup.check(R.id.radioThemeAmoled)
            Themes.SIHALA_BLUE.id -> themeGroup.check(R.id.radioThemeBlue)
            Themes.EMERALD_LANKA.id -> themeGroup.check(R.id.radioThemeEmerald)
            else -> themeGroup.check(R.id.radioThemeFlorisDark)
        }
        themeGroup.setOnCheckedChangeListener { _, checkedId ->
            val id = when (checkedId) {
                R.id.radioThemeLight -> Themes.FLORIS_LIGHT.id
                R.id.radioThemeAmoled -> Themes.FLORIS_AMOLED.id
                R.id.radioThemeBlue -> Themes.SIHALA_BLUE.id
                R.id.radioThemeEmerald -> Themes.EMERALD_LANKA.id
                else -> Themes.FLORIS_DARK.id
            }
            prefs.edit().putString(SihalaImeService.KEY_THEME, id).apply()
        }

        val switchVibration = findViewById<Switch>(R.id.switchVibration)
        switchVibration.isChecked = prefs.getBoolean(SihalaImeService.KEY_VIBRATION, true)
        switchVibration.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(SihalaImeService.KEY_VIBRATION, isChecked).apply()
        }

        val switchHints = findViewById<Switch>(R.id.switchHints)
        switchHints.isChecked = prefs.getBoolean(SihalaImeService.KEY_HINTS, true)
        switchHints.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(SihalaImeService.KEY_HINTS, isChecked).apply()
        }
    }
}
