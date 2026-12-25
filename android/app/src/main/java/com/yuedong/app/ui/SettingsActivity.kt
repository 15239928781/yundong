package com.yuedong.app.ui

import android.os.Bundle
import android.widget.EditText
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.yuedong.app.R
import com.yuedong.app.YuedongApp

class SettingsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        val prefs = YuedongApp.instance.repo.prefs
        findViewById<TextView>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<EditText>(R.id.etServer).setText(prefs.serverUrl)
        findViewById<Switch>(R.id.switchCountdown).isChecked = prefs.countdownEnabled
        findViewById<Switch>(R.id.switchSimDefault).isChecked = prefs.simulationDefault
        findViewById<TextView>(R.id.btnTest).setOnClickListener {
            prefs.serverUrl = findViewById<EditText>(R.id.etServer).text.toString()
            findViewById<TextView>(R.id.tvTestResult).text = "正在测试…"
            Thread {
                val result = YuedongApp.instance.repo.testServer()
                runOnUiThread { findViewById<TextView>(R.id.tvTestResult).text = result }
            }.start()
        }
        findViewById<TextView>(R.id.btnSave).setOnClickListener {
            prefs.serverUrl = findViewById<EditText>(R.id.etServer).text.toString()
            prefs.countdownEnabled = findViewById<Switch>(R.id.switchCountdown).isChecked
            prefs.simulationDefault = findViewById<Switch>(R.id.switchSimDefault).isChecked
            Toast.makeText(this, "设置已保存", Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}
