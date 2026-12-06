package com.lvbao.opennetcon

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.lvbao.opennetcon.ui.OpenNetConApp
import com.lvbao.opennetcon.ui.OpenNetConTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OpenNetConTheme {
                OpenNetConApp()
            }
        }
    }
}
