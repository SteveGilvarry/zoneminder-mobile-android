package com.zoneminder.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.zoneminder.mobile.ui.tv.ZmTvApp
import com.zoneminder.mobile.ui.theme.MissionControlTheme

/**
 * Android TV (leanback) surface. Reuses the same [MainViewModel] (auth, monitors, live streaming,
 * layout) as the phone/tablet app — only the UI differs: a focus-driven live wall for the 10-foot
 * experience, mirroring the tvOS app.
 */
class TvActivity : ComponentActivity() {
    private val viewModel by viewModels<MainViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MissionControlTheme {
                ZmTvApp(viewModel = viewModel)
            }
        }
    }
}
