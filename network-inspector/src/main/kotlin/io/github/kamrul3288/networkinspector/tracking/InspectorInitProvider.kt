package io.github.kamrul3288.networkinspector.tracking

import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.database.Cursor
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import io.github.kamrul3288.networkinspector.NetworkInspector
import io.github.kamrul3288.networkinspector.R

/**
 * Runs with the process (merged from this library's manifest): screen tracking, and a "Network Inspector"
 * launcher shortcut (long-press the app icon) unless the host sets `ni_show_shortcut` to false.
 * No database work happens here — the store opens on the first network call.
 */
internal class InspectorInitProvider : ContentProvider() {

    override fun onCreate(): Boolean {
        val application = context?.applicationContext as? Application ?: return true
        ScreenTracker.install(application)
        if (Build.VERSION.SDK_INT >= 25 && application.resources.getBoolean(R.bool.ni_show_shortcut)) {
            // ShortcutManager is a binder call: keep it off the main thread.
            Thread({ runCatching { publishShortcut(application) } }, "network-inspector-init").start()
        }
        return true
    }

    private fun publishShortcut(context: Context) {
        if (Build.VERSION.SDK_INT < 25) return
        val manager = context.getSystemService(ShortcutManager::class.java) ?: return
        val shortcut = ShortcutInfo.Builder(context, SHORTCUT_ID)
            .setShortLabel(context.getString(R.string.ni_shortcut_short))
            .setLongLabel(context.getString(R.string.ni_title))
            .setIcon(Icon.createWithResource(context, R.drawable.ni_ic_shortcut))
            .setIntent(NetworkInspector.launchIntent(context).setAction(Intent.ACTION_VIEW))
            .build()
        // Adds or updates only this shortcut; the app's own dynamic shortcuts are left alone.
        if (Build.VERSION.SDK_INT >= 30) manager.pushDynamicShortcut(shortcut) else manager.addDynamicShortcuts(listOf(shortcut))
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    private companion object {
        const val SHORTCUT_ID = "network_inspector"
    }
}
