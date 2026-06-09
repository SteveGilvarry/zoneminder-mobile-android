package com.zoneminder.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.zoneminder.mobile.ui.ZmMobileApp
import com.zoneminder.mobile.ui.theme.MissionControlTheme

class MainActivity : ComponentActivity() {
    private val viewModel by viewModels<MainViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            MissionControlTheme {
                ZmMobileApp(viewModel = viewModel)
            }
        }
    }
}
