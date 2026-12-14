package com.barname.prism

import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.barname.prism.ui.PrismApp

class MainActivity : ComponentActivity() {
    private val app get() = application as PrismApplication

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= 28) {
            // Let the play surface run under a camera cutout in landscape.
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        // Hardware volume keys adjust music volume, not the ringer.
        volumeControlStream = AudioManager.STREAM_MUSIC
        hideSystemBars()

        val reducedMotion = Settings.Global.getFloat(
            contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
        ) == 0f

        // The opening light show plays once per launch, not on rotation.
        val showIntro = savedInstanceState == null
        setContent {
            PrismApp(app.controller, app.field, reducedMotion, showIntro = showIntro)
        }
    }

    override fun onStart() {
        super.onStart()
        app.engine.start()
    }

    override fun onStop() {
        app.field.releaseAll(System.nanoTime())
        app.engine.stop()
        app.controller.save()
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
