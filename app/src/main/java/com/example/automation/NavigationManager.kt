package com.example.automation

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.example.data.local.AutomationDao
import com.example.data.local.FavoriteDestinationEntity
import com.example.launcher.InstalledAppsRepository

/**
 * Navigation Center coordinator supporting Google Maps, Waze, and any installed geo/map app,
 * favorite destination shortcuts, and permission-gated destination history.
 * Strictly launches official Android Intents without fabricating fake routes or ETAs.
 */
class NavigationManager {

    fun defaultFavoriteDestinations(): List<FavoriteDestinationEntity> = listOf(
        FavoriteDestinationEntity(
            id = "fav_home",
            label = "Rumah",
            queryOrAddress = "Rumah",
            preferredNavPackage = "com.google.android.apps.maps",
            category = "HOME"
        ),
        FavoriteDestinationEntity(
            id = "fav_office",
            label = "Kantor",
            queryOrAddress = "Kantor",
            preferredNavPackage = "com.google.android.apps.maps",
            category = "WORK"
        ),
        FavoriteDestinationEntity(
            id = "fav_spbu",
            label = "SPBU Terdekat",
            queryOrAddress = "SPBU terdekat",
            preferredNavPackage = "com.google.android.apps.maps",
            category = "FUEL"
        ),
        FavoriteDestinationEntity(
            id = "fav_rest_area",
            label = "Rest Area",
            queryOrAddress = "Rest Area terdekat",
            preferredNavPackage = "com.google.android.apps.maps",
            category = "REST"
        )
    )

    suspend fun ensureSeeded(dao: AutomationDao): List<FavoriteDestinationEntity> {
        val current = dao.getFavoriteDestinationsOnce()
        if (current.isEmpty()) {
            val defaults = defaultFavoriteDestinations()
            dao.upsertFavoriteDestinations(defaults)
            return defaults
        }
        return current
    }

    fun discoverNavigationApps(context: Context): List<NavigationAppCandidate> {
        val pm = context.packageManager
        val known = linkedMapOf(
            "com.google.android.apps.maps" to "Google Maps",
            "com.waze" to "Waze",
            "net.osmand" to "OsmAnd",
            "com.here.app.maps" to "HERE WeGo"
        )

        val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0"))
        val resolved = try {
            pm.queryIntentActivities(geoIntent, PackageManager.MATCH_ALL)
        } catch (_: Exception) {
            emptyList()
        }

        val candidates = mutableListOf<NavigationAppCandidate>()
        val seenPackages = mutableSetOf<String>()

        resolved.forEach { info ->
            val pkg = info.activityInfo?.packageName ?: return@forEach
            if (pkg == context.packageName || !seenPackages.add(pkg)) return@forEach
            val label = known[pkg] ?: info.loadLabel(pm)?.toString().orEmpty().ifBlank { pkg }
            candidates.add(NavigationAppCandidate(packageName = pkg, label = label, isInstalled = true))
        }

        known.forEach { (pkg, label) ->
            if (pkg !in seenPackages) {
                val installed = pm.getLaunchIntentForPackage(pkg) != null
                candidates.add(NavigationAppCandidate(packageName = pkg, label = label, isInstalled = installed))
            }
        }

        return candidates.sortedByDescending { it.isInstalled }
    }

    fun launchNavigation(
        appsRepository: InstalledAppsRepository,
        preferredPackage: String,
        query: String? = null
    ): Boolean {
        return appsRepository.launchNavigation(preferredPackage, query?.takeIf { it.isNotBlank() })
    }

    fun appendDestinationHistoryCsv(existingCsv: String, newQuery: String, maxEntries: Int = 8): String {
        val clean = newQuery.trim()
        if (clean.isEmpty()) return existingCsv
        val existing = parseDestinationHistoryCsv(existingCsv)
            .filterNot { it.equals(clean, ignoreCase = true) }
        return (listOf(clean) + existing).take(maxEntries).joinToString("||")
    }

    fun parseDestinationHistoryCsv(csv: String): List<String> {
        if (csv.isBlank()) return emptyList()
        return csv.split("||").map { it.trim() }.filter { it.isNotEmpty() }
    }
}
