@file:JvmName("PurchaseManager")

package com.room8.test.android

import app.reseam.runtime.Export

// libCyto.so exports its purchase callbacks as Java_com_room8_test_android_PurchaseManager_*, but the
// game's Java class is com.room8.Cyto.PurchaseManager, so the original natives never link and any
// purchase prompt crashes with UnsatisfiedLinkError. These declarations give the library the exact
// class and package name it expects. A patch redirects the game's calls here.

@Export external fun nativeNotifyPurchaseFinishedFailed(message: String?)

@Export external fun nativeNotifyPurchaseFinishedSuccess(productId: String?)

@Export external fun nativeNotifyPurchaseRestoreSuccess(productId: String?)

@Export external fun showNativeBlockAlert(title: String?, message: String?)
