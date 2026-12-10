package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.core.ads.AdManager
import com.example.core.audio.BackgroundMusicManager
import com.example.core.audio.SoundManager
import com.example.core.audio.VoiceManager
import com.example.core.firebase.configureAppCheck

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before any UI or Firebase AI operations
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            TinyTrailsApp()
        }
    }

    override fun onResume() {
        super.onResume()
        AdManager.getInstance(applicationContext).attachActivity(this)
        BackgroundMusicManager.getInstance(applicationContext).start()
    }

    override fun onPause() {
        super.onPause()
        AdManager.getInstance(applicationContext).detachActivity(this)
        BackgroundMusicManager.getInstance(applicationContext).stop()
    }

    override fun onDestroy() {
        super.onDestroy()
        AdManager.getInstance(applicationContext).detachActivity(this)
        if (isFinishing) {
            AdManager.getInstance(applicationContext).destroyNativeAd()
            SoundManager.getInstance(applicationContext).shutdown()
            VoiceManager.getInstance(applicationContext).shutdown()
        }
        BackgroundMusicManager.getInstance(applicationContext).stop()
    }
}
