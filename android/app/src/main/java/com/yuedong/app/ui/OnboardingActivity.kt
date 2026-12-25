package com.yuedong.app.ui

import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.yuedong.app.R
import com.yuedong.app.YuedongApp

class OnboardingActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (YuedongApp.instance.repo.prefs.onboardingDone) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }
        setContentView(R.layout.activity_onboarding)
        findViewById<TextView>(R.id.btnEnter).setOnClickListener {
            YuedongApp.instance.repo.prefs.onboardingDone = true
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }
    }
}
