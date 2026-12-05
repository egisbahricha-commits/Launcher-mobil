package com.example.voice

import com.example.engine.MoodCategory
import com.example.engine.TimePeriod

/**
 * Runtime contract bridging ActionExecutor to DRIVE AI subsystems (Music, Launcher, Bluetooth, Weather, Memory).
 * Abstracted cleanly so multi-command orchestration and error recovery are 100% JVM unit-testable.
 */
interface ActionExecutionEnvironment {
    suspend fun playMusic(mood: MoodCategory?, genre: String?, timePeriod: TimePeriod?, providerId: String?): ActionStepResult
    suspend fun pauseMusic(): ActionStepResult
    suspend fun nextTrack(): ActionStepResult
    suspend fun previousTrack(): ActionStepResult
    suspend fun setVolume(absolutePercent: Int?, deltaPercent: Int?): ActionStepResult
    suspend fun changeMood(mood: MoodCategory?, genre: String?): ActionStepResult
    suspend fun selectMusicProvider(providerId: String?): ActionStepResult
    suspend fun activateSmartDj(mood: MoodCategory?): ActionStepResult

    suspend fun openApp(appName: String?): ActionStepResult
    suspend fun openNavigation(preferredAppName: String?, destinationQuery: String?): ActionStepResult
    suspend fun openMusicApp(providerId: String?): ActionStepResult
    suspend fun openSettings(): ActionStepResult

    suspend fun getTimeInfo(): ActionStepResult
    suspend fun getWeatherInfo(): ActionStepResult
    suspend fun getBluetoothStatus(): ActionStepResult
    suspend fun getPlaybackStatus(): ActionStepResult

    suspend fun goHome(): ActionStepResult
    suspend fun changeTheme(themeMode: String?): ActionStepResult
    suspend fun showDashboard(): ActionStepResult

    suspend fun setCarMode(enabled: Boolean): ActionStepResult
    suspend fun setAutoMusic(enabled: Boolean): ActionStepResult

    suspend fun rememberPreference(key: String?, value: String?, providerId: String?, genre: String?, appName: String?): ActionStepResult
    suspend fun resetMusicPreferences(): ActionStepResult
    suspend fun getAssistantStatus(): ActionStepResult

    // V5 Smart Car Automation hooks (default implementations keep legacy test fakes compatible)
    suspend fun setDrivingMode(modeId: String?, tripTypeId: String?): ActionStepResult =
        ActionStepResult(RegisteredIntent.SET_DRIVING_MODE, "Ubah Mode Berkendara", true, "Mode berkendara diubah ke ${modeId ?: "DAILY_DRIVE"}.")

    suspend fun startJourney(tripTypeId: String?, destinationName: String?): ActionStepResult =
        ActionStepResult(RegisteredIntent.START_JOURNEY, "Mulai Perjalanan", true, "Perjalanan dimulai (${tripTypeId ?: "SHORT_TRIP"}).")

    suspend fun endJourney(): ActionStepResult =
        ActionStepResult(RegisteredIntent.END_JOURNEY, "Akhiri Perjalanan", true, "Perjalanan diakhiri.")

    suspend fun openNavigationCenter(): ActionStepResult =
        ActionStepResult(RegisteredIntent.OPEN_NAVIGATION_CENTER, "Buka Pusat Navigasi", true, "Pusat Navigasi dibuka.")

    suspend fun openAutomationCenter(): ActionStepResult =
        ActionStepResult(RegisteredIntent.OPEN_AUTOMATION_CENTER, "Buka Pusat Otomatisasi", true, "Automation Center dibuka.")

    suspend fun disableSmartDj(): ActionStepResult =
        ActionStepResult(RegisteredIntent.DISABLE_SMART_DJ, "Nonaktifkan Smart DJ", true, "Smart DJ dinonaktifkan.")
}

/**
 * Executes validated multi-command plans sequentially, keeping independent steps resilient
 * and returning honest step-by-step outcomes.
 */
class ActionExecutor(
    private val env: ActionExecutionEnvironment
) {
    suspend fun executePlan(plan: ValidatedVoicePlan): ExecutionReport {
        if (!plan.isValidated || plan.actions.isEmpty() ||
            plan.actions.all { it.intent == RegisteredIntent.UNSUPPORTED }
        ) {
            val step = ActionStepResult(
                intent = RegisteredIntent.UNSUPPORTED,
                label = RegisteredIntent.UNSUPPORTED.indonesianTitle,
                success = false,
                detail = plan.spokenReplyId
            )
            return ExecutionReport(
                steps = listOf(step),
                overallSuccess = false,
                hasPartialFailure = false,
                spokenSummary = plan.spokenReplyId
            )
        }

        val results = mutableListOf<ActionStepResult>()
        for (action in plan.actions) {
            val stepResult = try {
                executeSingleAction(action)
            } catch (e: Exception) {
                ActionStepResult(
                    intent = action.intent,
                    label = action.intent.indonesianTitle,
                    success = false,
                    detail = e.localizedMessage ?: "Gagal menjalankan ${action.intent.indonesianTitle}."
                )
            }
            results.add(stepResult)
        }

        val anySuccess = results.any { it.success }
        val anyFailure = results.any { !it.success }
        val overallSuccess = anySuccess && !anyFailure
        val hasPartial = anySuccess && anyFailure

        val spoken = when {
            results.size == 1 && results.first().success -> {
                // Prefer actual factual detail for INFO / MEMORY / VOLUME if available, otherwise keep warm reply
                val single = results.first()
                if (single.intent.category == CommandCategory.INFORMATION ||
                    single.intent == RegisteredIntent.SET_VOLUME ||
                    single.intent.category == CommandCategory.MEMORY
                ) {
                    single.detail
                } else {
                    plan.spokenReplyId.ifBlank { single.detail }
                }
            }
            results.size == 1 && !results.first().success -> results.first().detail
            hasPartial -> {
                val failedLabels = results.filterNot { it.success }.joinToString(", ") { it.detail }
                val okLabels = results.filter { it.success }.joinToString(", ") { it.label }
                "Berhasil: $okLabels. Namun gagal: $failedLabels"
            }
            !anySuccess -> results.joinToString(" ") { it.detail }
            else -> plan.spokenReplyId.ifBlank {
                results.joinToString(". ") { it.detail }
            }
        }

        return ExecutionReport(
            steps = results,
            overallSuccess = overallSuccess,
            hasPartialFailure = hasPartial,
            spokenSummary = spoken
        )
    }

    private suspend fun executeSingleAction(action: VoiceActionCommand): ActionStepResult {
        return when (action.intent) {
            RegisteredIntent.PLAY_MUSIC -> env.playMusic(action.mood, action.genre, action.timePeriod, action.providerId)
            RegisteredIntent.PAUSE_MUSIC -> env.pauseMusic()
            RegisteredIntent.NEXT_TRACK -> env.nextTrack()
            RegisteredIntent.PREVIOUS_TRACK -> env.previousTrack()
            RegisteredIntent.SET_VOLUME -> env.setVolume(action.volumePercent, action.volumeDelta)
            RegisteredIntent.CHANGE_MOOD -> env.changeMood(action.mood, action.genre)
            RegisteredIntent.SELECT_MUSIC_PROVIDER -> env.selectMusicProvider(action.providerId)
            RegisteredIntent.ACTIVATE_SMART_DJ -> env.activateSmartDj(action.mood)
            RegisteredIntent.DISABLE_SMART_DJ -> env.disableSmartDj()
            RegisteredIntent.OPEN_APP -> env.openApp(action.appName)
            RegisteredIntent.OPEN_NAVIGATION -> env.openNavigation(action.appName, action.destinationQuery)
            RegisteredIntent.OPEN_NAVIGATION_CENTER -> env.openNavigationCenter()
            RegisteredIntent.OPEN_MUSIC_APP -> env.openMusicApp(action.providerId)
            RegisteredIntent.OPEN_SETTINGS -> env.openSettings()
            RegisteredIntent.GET_TIME -> env.getTimeInfo()
            RegisteredIntent.GET_WEATHER -> env.getWeatherInfo()
            RegisteredIntent.GET_BLUETOOTH_STATUS -> env.getBluetoothStatus()
            RegisteredIntent.GET_PLAYBACK_STATUS -> env.getPlaybackStatus()
            RegisteredIntent.GO_HOME -> env.goHome()
            RegisteredIntent.CHANGE_THEME -> env.changeTheme(action.themeMode)
            RegisteredIntent.SHOW_DASHBOARD -> env.showDashboard()
            RegisteredIntent.ENABLE_CAR_MODE -> env.setCarMode(true)
            RegisteredIntent.DISABLE_CAR_MODE -> env.setCarMode(false)
            RegisteredIntent.ENABLE_AUTO_MUSIC -> env.setAutoMusic(true)
            RegisteredIntent.DISABLE_AUTO_MUSIC -> env.setAutoMusic(false)
            RegisteredIntent.SET_DRIVING_MODE -> env.setDrivingMode(action.drivingModeId, action.tripTypeId)
            RegisteredIntent.START_JOURNEY -> env.startJourney(action.tripTypeId, action.destinationQuery)
            RegisteredIntent.END_JOURNEY -> env.endJourney()
            RegisteredIntent.OPEN_AUTOMATION_CENTER -> env.openAutomationCenter()
            RegisteredIntent.REMEMBER_PREFERENCE -> env.rememberPreference(
                key = action.memoryKey,
                value = action.memoryValue,
                providerId = action.providerId,
                genre = action.genre,
                appName = action.appName
            )
            RegisteredIntent.RESET_MUSIC_PREFERENCES -> env.resetMusicPreferences()
            RegisteredIntent.SHOW_STATUS -> env.getAssistantStatus()
            RegisteredIntent.UNSUPPORTED -> ActionStepResult(
                intent = RegisteredIntent.UNSUPPORTED,
                label = RegisteredIntent.UNSUPPORTED.indonesianTitle,
                success = false,
                detail = "Maaf, perintah '${action.rawClause}' belum didukung MONYET AI."
            )
        }
    }
}
