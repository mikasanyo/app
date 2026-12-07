package com.fanlai.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.fanlai.app.ui.AppUpdateScreen
import com.fanlai.app.ui.theme.AppUpdateTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppUpdateTheme {
                AppUpdateScreen()
            }
        }
    }
}
