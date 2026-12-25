package com.yuedong.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.yuedong.app.R
import com.yuedong.app.YuedongApp
import org.json.JSONArray
import org.json.JSONObject

class PrivacyActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_privacy)
        findViewById<TextView>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<TextView>(R.id.tvPermissions).text = permissionText()
        findViewById<TextView>(R.id.btnExport).setOnClickListener { exportData() }
        findViewById<TextView>(R.id.btnDeleteData).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("删除全部运动数据？")
                .setMessage("此操作会删除本机记录，并在服务器可达时同步删除。")
                .setPositiveButton("删除") { _, _ ->
                    Thread {
                        val message = YuedongApp.instance.repo.deleteAllLocalAndRemote()
                        runOnUiThread {
                            findViewById<TextView>(R.id.tvPermissions).text = permissionText() + "\n" + message
                        }
                    }.start()
                }
                .setNegativeButton("取消", null)
                .show()
        }
    }

    private fun permissionText(): String {
        fun state(permission: String) =
            if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) "已允许" else "未允许"
        return """
            权限状态
            定位：${state(Manifest.permission.ACCESS_FINE_LOCATION)}
            身体活动：${state(Manifest.permission.ACTIVITY_RECOGNITION)}
            通知：${if (android.os.Build.VERSION.SDK_INT < 33) "系统默认" else state(Manifest.permission.POST_NOTIFICATIONS)}
        """.trimIndent()
    }

    private fun exportData() {
        val repo = YuedongApp.instance.repo
        val json = JSONObject()
            .put("profile", RepositoryJson.profile(repo))
            .put("workouts", JSONArray(repo.workouts().map { it.clientId }))
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, json.toString(2))
        startActivity(Intent.createChooser(send, "导出个人数据"))
    }
}

private object RepositoryJson {
    fun profile(repo: com.yuedong.app.data.Repository): JSONObject {
        val p = repo.profile()
        return JSONObject()
            .put("nickname", p.nickname)
            .put("heightCm", p.heightCm)
            .put("weightKg", p.weightKg)
    }
}
