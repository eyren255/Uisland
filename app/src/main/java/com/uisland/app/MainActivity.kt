package com.uisland.app

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.ComponentName
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.view.View
import android.view.animation.PathInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.animation.doOnEnd
import com.uisland.app.ui.CompanionApp
import com.uisland.app.ui.theme.UislandTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        splashScreen.setOnExitAnimationListener { splashView ->
            val icon = splashView.iconView
            val fade = ObjectAnimator.ofFloat(splashView, View.ALPHA, 1f, 0f)
            val glide = icon?.let {
                ObjectAnimator.ofFloat(it, View.TRANSLATION_Y, 0f, -it.height * 0.25f)
            }
            AnimatorSet().apply {
                duration = 220L
                interpolator = PathInterpolator(0.23f, 1f, 0.32f, 1f)
                if (glide != null) playTogether(fade, glide) else play(fade)
                doOnEnd { splashView.remove() }
                start()
            }
        }

        val prefs = IslandPrefs.getInstance(this)
        setContent {
            UislandTheme {
                CompanionApp(prefs)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Recover from silent One UI Device Care NotificationListener unbinds
        runCatching {
            NotificationListenerService.requestRebind(
                ComponentName(this, IslandNotificationListener::class.java),
            )
        }
    }
}
