package com.kurixutian.pulso.ui

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.kurixutian.pulso.data.HIMIG_EXCLUDED_PACKAGES
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads launchable installed apps on [Dispatchers.IO] for the Apps & Guard screen.
 * Excludes Pulso EQ itself and permanently excluded Himig packages.
 */
object InstalledAppsLoader {
    suspend fun load(app: Application): List<InstalledAppEntry> = withContext(Dispatchers.IO) {
        val pm = app.packageManager
        val queryIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(queryIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(queryIntent, 0)
        }
        val ownPkg = app.packageName
        resolved.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == ownPkg || pkg in HIMIG_EXCLUDED_PACKAGES) return@mapNotNull null
            val label = info.loadLabel(pm).toString().ifBlank { pkg }
            InstalledAppEntry(packageName = pkg, label = label)
        }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
    }
}
