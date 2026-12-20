package io.github.kamrul3288.networkinspector.tracking

import android.app.Activity
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentManager

/**
 * The only class that touches AndroidX Fragment (a compileOnly dependency). ScreenTracker loads it only
 * after checking that the host app has Fragment on its classpath.
 */
internal object FragmentTracking {

    private val callbacks = object : FragmentManager.FragmentLifecycleCallbacks() {
        override fun onFragmentResumed(fm: FragmentManager, f: Fragment) {
            ScreenTracker.fragmentResumed(f.javaClass.name, f.javaClass.simpleName)
        }

        override fun onFragmentPaused(fm: FragmentManager, f: Fragment) {
            ScreenTracker.fragmentPaused(f.javaClass.simpleName)
        }
    }

    fun register(activity: Activity) {
        if (activity is FragmentActivity) {
            activity.supportFragmentManager.registerFragmentLifecycleCallbacks(callbacks, true)
        }
    }
}
