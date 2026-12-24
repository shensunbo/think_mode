package com.example.thinkingmode

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.thinkingmode.reminder.Reminders
import com.example.thinkingmode.ui.ThinkingApp
import com.example.thinkingmode.ui.ThinkingTheme

class MainActivity : ComponentActivity() {
    private val model: ThoughtViewModel by viewModels()
    private var targetId by mutableStateOf<String?>(null)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Reminders.channel(this)
        targetId = intent.getStringExtra("record_id")
        setContent { ThinkingTheme { ThinkingApp(model, targetId) { targetId = null; intent.removeExtra("record_id") } } }
    }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); targetId = intent.getStringExtra("record_id") }
}
