package com.arabaos.launcher.apps

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppEntry(val label: String, val component: ComponentName, val icon: ImageBitmap) {
    val packageName get() = component.packageName
}

object AppRepo {
    const val YT_MUSIC = "com.google.android.apps.youtube.music"
    const val SPOTIFY = "com.spotify.music"

    private fun entries(context: Context, pkg: String? = null): List<ResolveInfo> {
        val pm = context.packageManager
        return listOf(Intent.CATEGORY_LAUNCHER, Intent.CATEGORY_LEANBACK_LAUNCHER).flatMap { category ->
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(category).setPackage(pkg), 0)
        }.filter { it.activityInfo.exported && it.activityInfo.enabled &&
            it.activityInfo.packageName != context.packageName }
            .distinctBy { it.activityInfo.packageName to it.activityInfo.name }
    }

    suspend fun load(context: Context, allIcons: Boolean = false): List<AppEntry> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val rows = entries(context)
        (if (allIcons) rows else rows.distinctBy { it.activityInfo.packageName })
            .mapNotNull {
                runCatching {
                    AppEntry(it.loadLabel(pm).toString(), ComponentName(it.activityInfo.packageName, it.activityInfo.name),
                        it.loadIcon(pm).toBitmap(96, 96).asImageBitmap())
                }.getOrNull()
            }.sortedBy { it.label.lowercase() }
    }

    fun isInstalled(context: Context, pkg: String): Boolean =
        context.packageManager.getLaunchIntentForPackage(pkg) != null

    private val icons = java.util.concurrent.ConcurrentHashMap<String, ComponentName>()
    internal fun resolve(context: Context, pkg: String): ComponentName? {
        icons[pkg]?.let { component ->
            if (runCatching {
                val info = context.packageManager.getActivityInfo(component, 0)
                info.exported && info.enabled && info.applicationInfo.enabled
            }.getOrDefault(false)) return component
            icons.remove(pkg, component)
        }
        val pm = context.packageManager
        val icon = runCatching {
            pm.getLaunchIntentForPackage(pkg)?.component ?: pm.getLeanbackLaunchIntentForPackage(pkg)?.component
        }.getOrNull() ?: return null
        if (icon.packageName != pkg) return null
        icons[pkg] = icon
        return icon
    }

    suspend fun prepareIcons(context: Context) = withContext(Dispatchers.IO) {
        com.arabaos.launcher.update.CompanionApp.values().forEach { resolve(context, it.pkg) }
    }

    /** Start the activity behind the installed icon, including launcher aliases.
     * If an update replaced an alias, resolve the new icon in the same package. */
    fun launch(context: Context, pkg: String, selected: ComponentName? = null, adjacent: Boolean = false): Boolean {
        fun start(component: ComponentName): Boolean {
            if (component.packageName != pkg) return false
            val target = Intent.makeMainActivity(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (adjacent) target.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
            return runCatching { context.startActivity(target) }.isSuccess
        }
        val icon = selected ?: resolve(context, pkg)
        if (icon != null && start(icon)) return true
        icons.remove(pkg)
        // A package update can rename a launcher activity, including aliases.
        val candidates = runCatching { entries(context, pkg) }.getOrDefault(emptyList())
        for (entry in candidates) {
            val other = ComponentName(entry.activityInfo.packageName, entry.activityInfo.name)
            if (other != icon && start(other)) {
                icons[pkg] = other
                return true
            }
        }
        return false
    }
}
