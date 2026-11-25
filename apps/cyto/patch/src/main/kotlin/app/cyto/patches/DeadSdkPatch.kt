package app.cyto.patches

import app.reseam.patch.alwaysReturn
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.patch

private const val STR = "java.lang.String"
private const val MAP = "java.util.Map"
private const val CONTEXT = "android.content.Context"
private const val ACTIVITY = "android.app.Activity"

private val chartboost = klass("com.chartboost.sdk.Chartboost")
private val chartboostCalls = listOf(
    chartboost.method("cacheInterstitial") { params() },
    chartboost.method("cacheInterstitial") { params(STR) },
    chartboost.method("onCreate") { params(ACTIVITY, STR, STR, "com.chartboost.sdk.ChartboostDelegate") },
    chartboost.method("onDestroy") { params(ACTIVITY) },
    chartboost.method("onStart") { params(ACTIVITY) },
    chartboost.method("onStop") { params(ACTIVITY) },
    chartboost.method("showInterstitial") { params() },
    chartboost.method("showInterstitial") { params(STR) },
    chartboost.method("startSession") { params() },
)
private val chartboostBack = chartboost.method("onBackPressed") { params() }

private val flurry = klass("com.flurry.android.FlurryAgent")
private val flurryCalls = listOf(
    flurry.method("endTimedEvent") { params(STR) },
    flurry.method("endTimedEvent") { params(STR, MAP) },
    flurry.method("logEvent") { params(STR) },
    flurry.method("logEvent") { params(STR, MAP) },
    flurry.method("logEvent") { params(STR, MAP, "Z") },
    flurry.method("logEvent") { params(STR, "Z") },
    flurry.method("onEndSession") { params(CONTEXT) },
    flurry.method("onError") { params(STR, STR, STR) },
    flurry.method("onError") { params(STR, STR, "java.lang.Throwable") },
    flurry.method("onEvent") { params(STR) },
    flurry.method("onEvent") { params(STR, MAP) },
    flurry.method("onPageView") { params() },
    flurry.method("onStartSession") { params(CONTEXT, STR) },
)

private val ezi = klass("com.ezibyte.social.EziSocialManager")
private val eziLogging = listOf(
    ezi.method("logEvent") { params(STR) },
    ezi.method("logEventForValue") { params(STR, "D") },
    ezi.method("logPurchase") { params(STR, "D") },
)

val deadSdks = patch(CytoPatchStrings.deadSdks) {
    description(CytoPatchStrings.deadSdksDescription)
    compatibleWith(CYTO)

    execute {
        (chartboostCalls + flurryCalls + eziLogging).forEach { it.alwaysReturn() }
        chartboostBack.alwaysReturn(false)
    }
}
