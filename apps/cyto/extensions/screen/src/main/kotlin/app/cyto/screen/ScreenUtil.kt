@file:JvmName("ScreenUtil")

package app.cyto.screen

import android.app.Activity
import android.os.Build
import app.reseam.runtime.Export

// Sticky immersive fullscreen (hide navigation/status bars) and draw into display cutouts.
// Everything is guarded: if a device refuses, the game just keeps its normal window.
@Suppress("DEPRECATION")
@Export
fun applyImmersive(activity: Activity?) {
    if (activity == null) return
    try {
        val window = activity.window
        if (Build.VERSION.SDK_INT >= 28) {
            val attrs = window.attributes
            attrs.layoutInDisplayCutoutMode = 1 // LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = attrs
        }
        if (Build.VERSION.SDK_INT >= 19) {
            // LAYOUT_STABLE | LAYOUT_HIDE_NAVIGATION | LAYOUT_FULLSCREEN | HIDE_NAVIGATION | FULLSCREEN | IMMERSIVE_STICKY
            window.decorView.systemUiVisibility = 0x1706
        }
    } catch (_: Throwable) {
    }
}
