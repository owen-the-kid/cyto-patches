@file:JvmName("PendingIntents")

package app.cyto.compat

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import app.reseam.runtime.Export

// Apps targeting Android 12+ must say whether a PendingIntent is mutable. This game never needs to
// modify them, so add FLAG_IMMUTABLE (API 23+; older systems would only ignore it).
private fun immutable(flags: Int): Int =
    if (Build.VERSION.SDK_INT >= 23) flags or PendingIntent.FLAG_IMMUTABLE else flags

@Export
fun getBroadcast(context: Context, requestCode: Int, intent: Intent, flags: Int): PendingIntent? =
    PendingIntent.getBroadcast(context, requestCode, intent, immutable(flags))

@Export
fun getActivity(context: Context, requestCode: Int, intent: Intent, flags: Int): PendingIntent? =
    PendingIntent.getActivity(context, requestCode, intent, immutable(flags))
