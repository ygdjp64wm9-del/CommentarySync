package com.example.commentarysync

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    private lateinit var syncManager: AutoSyncManager
    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        statusText = TextView(this).apply {
            textSize = 20f
            setPadding(40, 80, 40, 40)
            text = "جاري تشغيل خادم المزامنة..."
        }
        setContentView(statusText)

        syncManager = AutoSyncManager(port = 8080) { status ->
            runOnUiThread {
                statusText.text = status
            }
        }
        syncManager.start()
    }

    override fun onDestroy() {
        syncManager.stop()
        super.onDestroy()
    }
}
