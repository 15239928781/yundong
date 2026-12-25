package com.yuedong.app.ui

import android.os.Bundle
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.yuedong.app.R
import com.yuedong.app.YuedongApp

class ProfileEditActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile_edit)
        val profile = YuedongApp.instance.repo.profile()
        findViewById<TextView>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<EditText>(R.id.etNickname).setText(profile.nickname)
        findViewById<EditText>(R.id.etGender).setText(profile.gender)
        findViewById<EditText>(R.id.etBirthday).setText(profile.birthday)
        findViewById<EditText>(R.id.etHeight).setText(profile.heightCm?.toString().orEmpty())
        findViewById<EditText>(R.id.etWeight).setText(profile.weightKg?.toString().orEmpty())
        findViewById<TextView>(R.id.btnSave).setOnClickListener {
            profile.nickname = findViewById<EditText>(R.id.etNickname).text.toString().ifBlank { "跃动用户" }
            profile.gender = findViewById<EditText>(R.id.etGender).text.toString().ifBlank { "unknown" }
            profile.birthday = findViewById<EditText>(R.id.etBirthday).text.toString()
            profile.heightCm = findViewById<EditText>(R.id.etHeight).text.toString().toDoubleOrNull()
            profile.weightKg = findViewById<EditText>(R.id.etWeight).text.toString().toDoubleOrNull()
            YuedongApp.instance.repo.saveProfile(profile)
            Thread { YuedongApp.instance.repo.syncNow() }.start()
            Toast.makeText(this, "资料已保存", Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}
