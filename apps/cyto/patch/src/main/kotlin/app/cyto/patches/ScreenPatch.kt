package app.cyto.patches

import app.cyto.screen.bindings.ScreenUtil
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.patch

private val cocosActivity = klass("org.cocos2dx.lib.Cocos2dxActivity")
private val cocosOnCreate = cocosActivity.method("onCreate") { params("android.os.Bundle") }
private val cocosOnResume = cocosActivity.method("onResume") { params() }

private val videoActivity = klass("com.room8.Cyto.Cocos2dxVideo")
private val videoOnCreate = videoActivity.method("onCreate") { params("android.os.Bundle") }

val fullscreen = patch(CytoPatchStrings.fullscreen) {
    description(CytoPatchStrings.fullscreenDescription)
    compatibleWith(CYTO)

    execute {
        cocosOnCreate.after { ScreenUtil.applyImmersive(thisObject) }
        cocosOnResume.after { ScreenUtil.applyImmersive(thisObject) }
        videoOnCreate.after { ScreenUtil.applyImmersive(thisObject) }

        // Sticky immersive mode has to be re-applied whenever the window regains focus.
        for (activity in listOf(cocosActivity, videoActivity)) {
            activity.addMethod("onWindowFocusChanged", "(Z)V") {
                thisObject.callSuper("android.app.Activity", "onWindowFocusChanged", "(Z)V", param(0))
                whenTrue(param(0)) { ScreenUtil.applyImmersive(thisObject) }
                returnVoid()
            }
        }
    }
}
