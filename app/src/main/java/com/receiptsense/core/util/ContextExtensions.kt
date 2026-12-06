package com.receiptsense.core.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper

/** Unwraps the Activity behind a Compose context, which is often a ContextWrapper. */
fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
