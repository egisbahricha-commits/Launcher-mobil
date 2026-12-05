package com.example.automation

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.local.DrivingModeConfigEntity
import com.example.data.local.JourneyHistoryEntity

/**
 * Combines active SmartCarMode configuration, Driving Safety simplification,
 * active Journey telemetry, and real Android ConnectivityManager status.
 */
class SmartDashboardManager {

    fun resolveDashboardState(
        activeMode: SmartCarMode,
        modeConfig: DrivingModeConfigEntity,
        isCarModeActive: Boolean,
        drivingMotionLock: Boolean,
        networkStatus: NetworkConnectivityStatus,
        activeJourney: JourneyHistoryEntity?,
        nowEpochMs: Long = System.currentTimeMillis()
    ): SmartDashboardState {
        val parsedWidgets = DashboardWidgetType.parseCsv(modeConfig.dashboardWidgetsCsv)
            .ifEmpty { DashboardWidgetType.entries.toSet() }

        val safetySimplified = drivingMotionLock || (isCarModeActive && activeMode != SmartCarMode.PARKING_MODE)
        val elapsedSec = if (activeJourney != null && activeJourney.isActive) {
            ((nowEpochMs - activeJourney.startedAtEpochMs).coerceAtLeast(0L)) / 1000L
        } else {
            null
        }

        return SmartDashboardState(
            activeMode = activeMode,
            visibleWidgets = parsedWidgets,
            recommendedThemeId = modeConfig.cockpitThemeMode,
            modeBannerText = "${modeConfig.displayName} • ${activeMode.subtitle}",
            isSafetySimplifiedUi = safetySimplified,
            networkStatus = networkStatus,
            activeJourneyElapsedSeconds = elapsedSec,
            activeJourneyTitle = activeJourney?.title
        )
    }

    fun readRealConnectivityStatus(context: Context): NetworkConnectivityStatus {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return NetworkConnectivityStatus.OFFLINE
        val network = cm.activeNetwork ?: return NetworkConnectivityStatus.OFFLINE
        val caps = cm.getNetworkCapabilities(network) ?: return NetworkConnectivityStatus.OFFLINE
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        if (!hasInternet) return NetworkConnectivityStatus.OFFLINE
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkConnectivityStatus.ONLINE_WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkConnectivityStatus.ONLINE_CELLULAR
            else -> NetworkConnectivityStatus.ONLINE_OTHER
        }
    }
}
