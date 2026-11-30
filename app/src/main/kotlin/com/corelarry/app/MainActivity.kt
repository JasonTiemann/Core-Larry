package com.corelarry.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.corelarry.app.ui.CoreLarryRoot
import com.corelarry.app.ui.CoreLarryTheme
import com.corelarry.app.work.WorkScheduler
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { CoreLarryTheme { CoreLarryRoot() } }
    }

    override fun onStart() {
        super.onStart()
        // Background Health Connect reads need an extra permission, so also sync whenever the app opens.
        WorkScheduler.syncHealthNow(this)
    }
}
