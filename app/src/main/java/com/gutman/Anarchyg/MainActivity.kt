package com.gutman.Anarchyg

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.gutman.Anarchyg.ui.MainApp
import com.gutman.Anarchyg.ui.theme.AnarchyGTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AnarchyGTheme {
                MainApp()
            }
        }
    }
}