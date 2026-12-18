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
        when (prefs.getString(SihalaImeService.KEY_THEME, Themes.SIHALA_BLUE.id)) {
            Themes.MIDNIGHT_DARK.id -> themeGroup.check(R.id.radioThemeDark)
            Themes.PURE_LIGHT.id -> themeGroup.check(R.id.radioThemeLight)
            Themes.EMERALD_LANKA.id -> themeGroup.check(R.id.radioThemeEmerald)
            else -> themeGroup.check(R.id.radioThemeBlue)
        }
        themeGroup.setOnCheckedChangeListener { _, checkedId ->
            val id = when (checkedId) {
                R.id.radioThemeDark -> Themes.MIDNIGHT_DARK.id
                R.id.radioThemeLight -> Themes.PURE_LIGHT.id
                R.id.radioThemeEmerald -> Themes.EMERALD_LANKA.id
                else -> Themes.SIHALA_BLUE.id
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
