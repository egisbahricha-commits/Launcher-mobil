package com.example.launcher

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledAppInfo(
    val label: String,
    val packageName: String,
    val iconBitmap: Bitmap?
)

class InstalledAppsRepository(private val context: Context) {

    suspend fun loadLaunchableApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
        resolveInfos
            .filter { it.activityInfo?.packageName != context.packageName }
            .distinctBy { it.activityInfo.packageName }
            .map { info ->
                val label = info.loadLabel(pm)?.toString().orEmpty().ifBlank { info.activityInfo.packageName }
                val icon = try {
                    drawableToBitmap(info.loadIcon(pm))
                } catch (_: Exception) {
                    null
                }
                InstalledAppInfo(
                    label = label,
                    packageName = info.activityInfo.packageName,
                    iconBitmap = icon
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    fun launchApp(packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return false
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun findBestMatchingApp(query: String, installed: List<InstalledAppInfo>): InstalledAppInfo? {
        val q = query.trim().lowercase()
        if (q.isBlank()) return null
        return installed.firstOrNull { it.label.equals(q, ignoreCase = true) }
            ?: installed.firstOrNull { it.label.lowercase().startsWith(q) }
            ?: installed.firstOrNull { it.label.lowercase().contains(q) }
            ?: installed.firstOrNull { it.packageName.lowercase().contains(q) }
    }

    fun launchNavigation(preferredPackageName: String, destinationQuery: String? = null): Boolean {
        val pm = context.packageManager
        val geoUri = if (!destinationQuery.isNullOrBlank()) {
            android.net.Uri.parse("geo:0,0?q=${android.net.Uri.encode(destinationQuery)}")
        } else {
            android.net.Uri.parse("geo:0,0")
        }

        // 1. Try launching preferred navigation app directly if no destination query
        if (destinationQuery.isNullOrBlank() && preferredPackageName.isNotBlank()) {
            if (launchApp(preferredPackageName)) return true
        }

        // 2. Try geo intent targeted to preferred navigation package
        if (preferredPackageName.isNotBlank()) {
            val targeted = Intent(Intent.ACTION_VIEW, geoUri).apply {
                setPackage(preferredPackageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (targeted.resolveActivity(pm) != null) {
                try {
                    context.startActivity(targeted)
                    return true
                } catch (_: Exception) {
                }
            }
        }

        // 3. Fallback to system navigation chooser / any maps app
        val systemGeo = Intent(Intent.ACTION_VIEW, geoUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (systemGeo.resolveActivity(pm) != null) {
            try {
                context.startActivity(systemGeo)
                true
            } catch (_: Exception) {
                false
            }
        } else {
            false
        }
    }

    fun isDefaultLauncher(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                return roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            }
        }
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolveInfo = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        return resolveInfo?.activityInfo?.packageName == context.packageName
    }

    fun createRoleHomeIntent(): Intent? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                return roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)
            }
        }
        return null
    }

    fun openDefaultHomeSettings() {
        val intent = Intent(Settings.ACTION_HOME_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            val fallback = Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
        }
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap
        }
        val width = drawable.intrinsicWidth.coerceIn(48, 128)
        val height = drawable.intrinsicHeight.coerceIn(48, 128)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}
