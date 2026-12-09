package app.xercizleyici.settings

data class AppSettings(
    val onboardingDone: Boolean = false,
    val periodStartDay: Int = 1,
    val pendingPeriodStartDay: Int? = null,
    val budgetAlertsEnabled: Boolean = true,
    val subscriptionReminderEnabled: Boolean = true,
    val monthSummaryEnabled: Boolean = true,
    val eveningReminderEnabled: Boolean = true,
    val eveningReminderMinutes: Int = 1260,
    val walletExpenseNotificationsEnabled: Boolean = true,
    val biometricLockEnabled: Boolean = false,
    val backupFolderUri: String? = null,
    val lastBackupAt: Long? = null,
    val lastBackupFailed: Boolean = false,
    val budgetAlert80PeriodStart: Long? = null,
    val budgetAlert100PeriodStart: Long? = null,
    val setupStepsSkipped: Set<Int> = emptySet(),
    val autoDetectBanks: Boolean = true,
    val manualBankPick: Boolean = true,
    /** Setup step 4 (background settings) was shown or migrated; makes the existing-user migration run once. */
    val backgroundStepSeen: Boolean = false,
)
