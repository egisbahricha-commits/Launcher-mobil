package com.example.automation

import com.example.data.local.AutomationDao
import com.example.data.local.AutomationRuleEntity

data class AutomationEvaluationContext(
    val triggerType: AutomationTriggerType,
    val triggerValue: String = "",
    val activeMode: SmartCarMode = SmartCarMode.DAILY_DRIVE,
    val currentHour: Int = 12,
    val isCarModeActive: Boolean = false,
    val isAutoMusicOn: Boolean = true,
    val isSimulated: Boolean = false,
    val nowEpochMs: Long = System.currentTimeMillis()
)

data class MatchedAutomationAction(
    val rule: AutomationRuleEntity,
    val actionType: AutomationActionType,
    val actionParam: String
)

/**
 * Deterministic IF–THEN Automation Rule Engine with priority ordering,
 * time-window checking (including overnight spans), mode conditions, and cycle protection.
 */
class AutomationRuleEngine(
    private val cooldownMs: Long = 3_500L
) {
    private val lastExecutedByRuleId = mutableMapOf<String, Long>()

    fun defaultBuiltInRules(): List<AutomationRuleEntity> = listOf(
        AutomationRuleEntity(
            id = "rule_bt_car_mode",
            name = "Bluetooth Mobil -> Car Mode",
            description = "IF Bluetooth kendaraan terdaftar terhubung THEN aktifkan Car Mode",
            triggerType = AutomationTriggerType.BLUETOOTH_CONNECTED.id,
            triggerValue = "",
            actionType = AutomationActionType.ACTIVATE_CAR_MODE.id,
            actionParam = "DAILY_DRIVE",
            priority = 100,
            isEnabled = true,
            isBuiltIn = true
        ),
        AutomationRuleEntity(
            id = "rule_car_auto_music",
            name = "Car Mode + Auto Music -> Smart DJ",
            description = "IF Car Mode aktif dan Auto Music ON THEN jalankan Smart DJ",
            triggerType = AutomationTriggerType.CAR_MODE_ACTIVATED.id,
            triggerValue = "",
            requiresAutoMusicOn = true,
            actionType = AutomationActionType.START_SMART_DJ.id,
            actionParam = "AUTO",
            priority = 90,
            isEnabled = true,
            isBuiltIn = true
        ),
        AutomationRuleEntity(
            id = "rule_night_drive_theme",
            name = "Night Drive -> Tema Malam & Musik Malam",
            description = "IF pengguna memilih Night Drive THEN gunakan tema Amber Night dan putar musik malam",
            triggerType = AutomationTriggerType.DRIVING_MODE_CHANGED.id,
            triggerValue = SmartCarMode.NIGHT_DRIVE.id,
            actionType = AutomationActionType.CHANGE_THEME.id,
            actionParam = "AMBER_CRUISE",
            priority = 80,
            isEnabled = true,
            isBuiltIn = true
        ),
        AutomationRuleEntity(
            id = "rule_rainy_weather_mode",
            name = "Cuaca Hujan -> Rainy Drive & Musik Hujan",
            description = "IF cuaca hujan THEN aktifkan Rainy Drive dan musik suasana hujan",
            triggerType = AutomationTriggerType.WEATHER_CHANGED.id,
            triggerValue = "RAINY",
            actionType = AutomationActionType.SET_DRIVING_MODE.id,
            actionParam = SmartCarMode.RAINY_DRIVE.id,
            priority = 75,
            isEnabled = true,
            isBuiltIn = true
        ),
        AutomationRuleEntity(
            id = "rule_voice_open_maps",
            name = "Suara \"Hey Monyet, buka Maps\" -> Navigasi",
            description = "IF pengguna berkata buka Maps THEN luncurkan aplikasi navigasi pilihan",
            triggerType = AutomationTriggerType.VOICE_COMMAND.id,
            triggerValue = "buka maps",
            actionType = AutomationActionType.OPEN_NAVIGATION.id,
            actionParam = "DEFAULT",
            priority = 85,
            isEnabled = true,
            isBuiltIn = true
        ),
        AutomationRuleEntity(
            id = "rule_bt_disconnect_exit",
            name = "Bluetooth Terputus -> Keluar Car Mode & Jeda Musik",
            description = "IF Bluetooth kendaraan terputus THEN keluar ke mode biasa dengan aman",
            triggerType = AutomationTriggerType.BLUETOOTH_DISCONNECTED.id,
            triggerValue = "",
            actionType = AutomationActionType.EXIT_CAR_MODE.id,
            actionParam = "SAFE_EXIT",
            priority = 95,
            isEnabled = true,
            isBuiltIn = true
        )
    )

    suspend fun ensureSeeded(dao: AutomationDao): List<AutomationRuleEntity> {
        val current = dao.getAutomationRulesOnce()
        if (current.isEmpty()) {
            val defaults = defaultBuiltInRules()
            dao.upsertAutomationRules(defaults)
            return defaults
        }
        return current
    }

    suspend fun restoreDefaults(dao: AutomationDao): List<AutomationRuleEntity> {
        dao.clearAllAutomationRules()
        val defaults = defaultBuiltInRules()
        dao.upsertAutomationRules(defaults)
        clearCooldownCache()
        return defaults
    }

    fun evaluate(
        rules: List<AutomationRuleEntity>,
        context: AutomationEvaluationContext,
        bypassCooldown: Boolean = false
    ): List<MatchedAutomationAction> {
        val sorted = rules
            .filter { it.isEnabled }
            .sortedByDescending { it.priority }

        val matched = mutableListOf<MatchedAutomationAction>()
        for (rule in sorted) {
            if (!matchesRule(rule, context)) continue

            if (!bypassCooldown) {
                val lastExec = lastExecutedByRuleId[rule.id] ?: 0L
                if (context.nowEpochMs - lastExec < cooldownMs) {
                    continue
                }
            }
            lastExecutedByRuleId[rule.id] = context.nowEpochMs
            matched.add(
                MatchedAutomationAction(
                    rule = rule,
                    actionType = AutomationActionType.fromId(rule.actionType),
                    actionParam = rule.actionParam
                )
            )
        }
        return matched
    }

    fun clearCooldownCache() {
        lastExecutedByRuleId.clear()
    }

    private fun matchesRule(rule: AutomationRuleEntity, context: AutomationEvaluationContext): Boolean {
        val ruleTrigger = AutomationTriggerType.fromId(rule.triggerType)
        if (ruleTrigger != context.triggerType) return false

        if (rule.triggerValue.isNotBlank()) {
            val expected = rule.triggerValue.trim().lowercase()
            val actual = context.triggerValue.trim().lowercase()
            if (ruleTrigger == AutomationTriggerType.VOICE_COMMAND) {
                if (!actual.contains(expected)) return false
            } else if (actual != expected && !actual.contains(expected)) {
                return false
            }
        }

        if (!rule.conditionModeId.isNullOrBlank() &&
            !rule.conditionModeId.equals(context.activeMode.id, ignoreCase = true)
        ) {
            return false
        }

        if (rule.requiresAutoMusicOn && !context.isAutoMusicOn) {
            return false
        }

        val start = rule.activeStartHour
        val end = rule.activeEndHour
        if (start != null && end != null && !isHourWithinWindow(context.currentHour, start, end)) {
            return false
        }

        return true
    }

    internal fun isHourWithinWindow(hour: Int, startHour: Int, endHour: Int): Boolean {
        val h = ((hour % 24) + 24) % 24
        val s = ((startHour % 24) + 24) % 24
        val e = ((endHour % 24) + 24) % 24
        return if (s <= e) {
            h in s..e
        } else {
            // Overnight range, e.g., 21..5
            h >= s || h <= e
        }
    }
}
