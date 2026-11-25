package app.cyto.patches

import app.cyto.compat.bindings.PendingIntents
import app.reseam.patch.alwaysReturn
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.patch
import com.room8.test.android.bindings.PurchaseManager as PurchaseNatives

private const val ACTIVITY_CONFIG_CHANGES =
    "screenLayout|orientation|locale|screenSize|smallestScreenSize|keyboardHidden|keyboard|uiMode"

val androidCompat = patch(CytoPatchStrings.androidCompat) {
    description(CytoPatchStrings.androidCompatDescription)
    compatibleWith(CYTO)

    execute {
        manifest.edit {
            val sdk = findByTag("uses-sdk").firstOrNull() ?: error("manifest has no <uses-sdk>")
            if (sdk["android:maxSdkVersion"] != null) sdk.removeAttribute("android:maxSdkVersion")
            sdk.setInt("android:targetSdkVersion", TARGET_SDK)

            val application = findByTag("application").firstOrNull() ?: error("manifest has no <application>")
            application.setBool("android:extractNativeLibs", true)
            application.setBool("android:largeHeap", true)

            // Android 12+ requires android:exported on every component. Only the launcher is reachable from outside.
            for (activity in findByTag("activity")) {
                val name = activity["android:name"] ?: continue
                activity.setBool("android:exported", name.endsWith("Cocos2dxVideo"))
                if (name == "Cyto" || name.endsWith(".Cyto")) {
                    activity["android:configChanges"] = ACTIVITY_CONFIG_CHANGES
                }
            }
            for (receiver in findByTag("receiver")) receiver.setBool("android:exported", false)
        }

        // Android 11+ requires resources.arsc to be stored uncompressed for apps targeting it.
        files.read("resources.arsc")?.let { files.writeStored("resources.arsc", it) }

        val pending = listOf(PendingIntents.getBroadcast, PendingIntents.getActivity)
            .sumOf { bytecode.redirectCalls("android.app.PendingIntent", it.name, it) }
        log.info("Made $pending PendingIntent call sites immutable")
    }
}

private val purchaseManager = klass("com.room8.Cyto.PurchaseManager")
private val billingOnResume = purchaseManager.method("onResume") { params() }
private val billingOnActivityResult =
    purchaseManager.method("onActivityResult") { params("I", "I", "android.content.Intent") }

val fixPurchases = patch(CytoPatchStrings.fixPurchases) {
    description(CytoPatchStrings.fixPurchasesDescription)
    compatibleWith(CYTO)

    execute {
        // The native library only exports these under com.room8.test.android.PurchaseManager.
        val natives = listOf(
            PurchaseNatives.nativeNotifyPurchaseFinishedFailed,
            PurchaseNatives.nativeNotifyPurchaseFinishedSuccess,
            PurchaseNatives.nativeNotifyPurchaseRestoreSuccess,
            PurchaseNatives.showNativeBlockAlert,
        )
        val redirected = natives.sumOf { bytecode.redirectCalls("com.room8.Cyto.PurchaseManager", it.name, it) }
        log.info("Redirected $redirected purchase native calls")

        // The old Google Play billing bind is dead and crashes before Android 11. Never start it.
        billingOnResume.alwaysReturn()
        billingOnActivityResult.alwaysReturn()
    }
}
