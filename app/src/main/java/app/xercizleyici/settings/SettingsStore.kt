package app.xercizleyici.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** App settings in the Preferences DataStore file `settings`. */
class SettingsStore(context: Context) {
    private val store: DataStore<Preferences> = dataStoreFor(context.applicationContext)

    val settings: Flow<AppSettings> = store.data.map { it.toAppSettings() }.distinctUntilChanged()

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.edit { prefs ->
            val next = transform(prefs.toAppSettings())
            prefs.write(next)
        }
    }

    private object Keys {
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        val periodStartDay = intPreferencesKey("period_start_day")
        val pendingPeriodStartDay = intPreferencesKey("pending_period_start_day")
        val budgetAlertsEnabled = booleanPreferencesKey("budget_alerts_enabled")
        val subscriptionReminderEnabled = booleanPreferencesKey("subscription_reminder_enabled")
        val monthSummaryEnabled = booleanPreferencesKey("month_summary_enabled")
        val eveningReminderEnabled = booleanPreferencesKey("evening_reminder_enabled")
        val eveningReminderMinutes = intPreferencesKey("evening_reminder_minutes")
        val walletExpenseNotificationsEnabled = booleanPreferencesKey("wallet_expense_notifications_enabled")
        val biometricLockEnabled = booleanPreferencesKey("biometric_lock_enabled")
        val backupFolderUri = stringPreferencesKey("backup_folder_uri")
        val lastBackupAt = longPreferencesKey("last_backup_at")
        val lastBackupFailed = booleanPreferencesKey("last_backup_failed")
        val budgetAlert80PeriodStart = longPreferencesKey("budget_alert_80_period_start")
        val budgetAlert100PeriodStart = longPreferencesKey("budget_alert_100_period_start")
        val setupStepsSkipped = stringSetPreferencesKey("setup_steps_skipped")
        val autoDetectBanks = booleanPreferencesKey("auto_detect_banks")
        val manualBankPick = booleanPreferencesKey("manual_bank_pick")
        val backgroundStepSeen = booleanPreferencesKey("background_step_seen")
    }

    private fun Preferences.toAppSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            onboardingDone = this[Keys.onboardingDone] ?: d.onboardingDone,
            periodStartDay = this[Keys.periodStartDay] ?: d.periodStartDay,
            pendingPeriodStartDay = this[Keys.pendingPeriodStartDay],
            budgetAlertsEnabled = this[Keys.budgetAlertsEnabled] ?: d.budgetAlertsEnabled,
            subscriptionReminderEnabled = this[Keys.subscriptionReminderEnabled] ?: d.subscriptionReminderEnabled,
            monthSummaryEnabled = this[Keys.monthSummaryEnabled] ?: d.monthSummaryEnabled,
            eveningReminderEnabled = this[Keys.eveningReminderEnabled] ?: d.eveningReminderEnabled,
            eveningReminderMinutes = this[Keys.eveningReminderMinutes] ?: d.eveningReminderMinutes,
            walletExpenseNotificationsEnabled =
                this[Keys.walletExpenseNotificationsEnabled] ?: d.walletExpenseNotificationsEnabled,
            biometricLockEnabled = this[Keys.biometricLockEnabled] ?: d.biometricLockEnabled,
            backupFolderUri = this[Keys.backupFolderUri],
            lastBackupAt = this[Keys.lastBackupAt],
            lastBackupFailed = this[Keys.lastBackupFailed] ?: d.lastBackupFailed,
            budgetAlert80PeriodStart = this[Keys.budgetAlert80PeriodStart],
            budgetAlert100PeriodStart = this[Keys.budgetAlert100PeriodStart],
            setupStepsSkipped = this[Keys.setupStepsSkipped]
                ?.mapNotNull { it.toIntOrNull() }?.toSet() ?: d.setupStepsSkipped,
            autoDetectBanks = this[Keys.autoDetectBanks] ?: d.autoDetectBanks,
            manualBankPick = this[Keys.manualBankPick] ?: d.manualBankPick,
            backgroundStepSeen = this[Keys.backgroundStepSeen] ?: d.backgroundStepSeen,
        )
    }

    private fun MutablePreferences.write(s: AppSettings) {
        this[Keys.onboardingDone] = s.onboardingDone
        this[Keys.periodStartDay] = s.periodStartDay
        setOrRemove(Keys.pendingPeriodStartDay, s.pendingPeriodStartDay)
        this[Keys.budgetAlertsEnabled] = s.budgetAlertsEnabled
        this[Keys.subscriptionReminderEnabled] = s.subscriptionReminderEnabled
        this[Keys.monthSummaryEnabled] = s.monthSummaryEnabled
        this[Keys.eveningReminderEnabled] = s.eveningReminderEnabled
        this[Keys.eveningReminderMinutes] = s.eveningReminderMinutes
        this[Keys.walletExpenseNotificationsEnabled] = s.walletExpenseNotificationsEnabled
        this[Keys.biometricLockEnabled] = s.biometricLockEnabled
        setOrRemove(Keys.backupFolderUri, s.backupFolderUri)
        setOrRemove(Keys.lastBackupAt, s.lastBackupAt)
        this[Keys.lastBackupFailed] = s.lastBackupFailed
        setOrRemove(Keys.budgetAlert80PeriodStart, s.budgetAlert80PeriodStart)
        setOrRemove(Keys.budgetAlert100PeriodStart, s.budgetAlert100PeriodStart)
        this[Keys.setupStepsSkipped] = s.setupStepsSkipped.map { it.toString() }.toSet()
        this[Keys.autoDetectBanks] = s.autoDetectBanks
        this[Keys.manualBankPick] = s.manualBankPick
        this[Keys.backgroundStepSeen] = s.backgroundStepSeen
    }

    private fun <T> MutablePreferences.setOrRemove(key: Preferences.Key<T>, value: T?) {
        if (value == null) remove(key) else this[key] = value
    }

    private companion object {
        // DataStore allows one active instance per file in a process.
        private val instances = mutableMapOf<String, DataStore<Preferences>>()

        fun dataStoreFor(context: Context): DataStore<Preferences> {
            val file = context.preferencesDataStoreFile("settings")
            return synchronized(instances) {
                instances.getOrPut(file.absolutePath) {
                    PreferenceDataStoreFactory.create(produceFile = { file })
                }
            }
        }
    }
}
