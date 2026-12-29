package com.uisland.app.ui

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Rect
import android.os.PersistableBundle
internal fun copyOtp(context: Context, code: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText("OTP", code).apply {
        description.extras = PersistableBundle().apply {
            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
    }
    cm.setPrimaryClip(clip)
}

internal fun safeSendPendingIntent(context: Context, pendingIntent: PendingIntent?, popupBounds: Rect? = null): Boolean {
    pendingIntent ?: return false
    val balOpts = ActivityOptions.makeBasic().apply {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
        }
        if (popupBounds != null) setLaunchBounds(popupBounds)
    }.toBundle()
    val sent = runCatching {
        pendingIntent.send(context, 0, null, null, null, null, balOpts)
    }.isSuccess
    return sent || runCatching { pendingIntent.send() }.isSuccess
}

internal fun launchPopup(context: Context, pendingIntent: PendingIntent?) {
    pendingIntent ?: return
    val dm = context.resources.displayMetrics
    val w = (dm.widthPixels * 0.82f).toInt()
    val h = (dm.heightPixels * 0.52f).toInt()
    val left = (dm.widthPixels - w) / 2
    val top = (dm.heightPixels - h) / 2
    val bounds = Rect(left, top, left + w, top + h)
    if (!safeSendPendingIntent(context, pendingIntent, bounds)) {
        safeSendPendingIntent(context, pendingIntent, null)
    }
}