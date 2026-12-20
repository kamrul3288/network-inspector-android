package io.github.kamrul3288.networkinspector.tracking

import android.app.Activity
import android.app.Application
import android.os.Bundle

/**
 * Remembers which screen is in front, so each call can say where it was made: the most recently resumed
 * app Fragment (bottom sheets included) when the app uses AndroidX Fragment, otherwise the Activity.
 * Framework/library classes (androidx.*, com.google.*, the inspector's own screens) are ignored.
 */
internal object ScreenTracker {

    @Volatile var current: String? = null
        private set

    private val resumedFragments = LinkedHashSet<String>()
    private var resumedActivity: String? = null
    private var installed = false

    private val hasAndroidXFragment: Boolean by lazy {
        runCatching { Class.forName("androidx.fragment.app.FragmentActivity") }.isSuccess
    }

    @Synchronized
    fun install(application: Application) {
        if (installed) return
        installed = true
        application.registerActivityLifecycleCallbacks(activityCallbacks)
    }

    internal fun fragmentResumed(className: String, simpleName: String) {
        if (isTracked(className)) update { resumedFragments.remove(simpleName); resumedFragments.add(simpleName) }
    }

    internal fun fragmentPaused(simpleName: String) = update { resumedFragments.remove(simpleName) }

    private val activityCallbacks = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
            if (hasAndroidXFragment) FragmentTracking.register(activity)
        }

        override fun onActivityResumed(activity: Activity) {
            if (isTracked(activity.javaClass.name)) update { resumedActivity = activity.javaClass.simpleName }
        }

        override fun onActivityStarted(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    @Synchronized
    private fun update(change: () -> Unit) {
        change()
        current = resumedFragments.lastOrNull() ?: resumedActivity
    }

    private fun isTracked(className: String): Boolean =
        !className.startsWith("androidx.") &&
            !className.startsWith("com.google.") &&
            !className.startsWith("io.github.kamrul3288.networkinspector.ui.")
}
