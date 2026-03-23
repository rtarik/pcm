package io.github.rtarik.pcm.platform

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import java.lang.ref.WeakReference

@SuppressLint("StaticFieldLeak")
object AndroidContext {
    lateinit var appContext: Context
        private set

    /** Weak reference to the current Activity (for APIs that require it, e.g. rewarded ads). */
    private var activityRef: WeakReference<Activity>? = null
    val activity: Activity? get() = activityRef?.get()

    fun init(context: Context) {
        appContext = context.applicationContext
        if (context is Activity) {
            activityRef = WeakReference(context)
        }
    }
}
