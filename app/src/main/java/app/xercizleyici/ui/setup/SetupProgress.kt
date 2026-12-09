package app.xercizleyici.ui.setup

import app.xercizleyici.settings.SettingsStore

sealed interface SetupNext {
    data class Step(val step: Int) : SetupNext
    data object Finished : SetupNext
}

/**
 * Setup guide bookkeeping (spec 7.12e.1): a step left without the permission is recorded in
 * `setupStepsSkipped` (the 7.8 banner reminds about it); the last step marks onboarding done.
 */
class SetupProgress(private val settings: SettingsStore) {
    suspend fun complete(step: Int, granted: Boolean): SetupNext {
        val last = step >= LAST_STEP
        settings.update { s ->
            val skipped = if (granted) s.setupStepsSkipped - step else s.setupStepsSkipped + step
            s.copy(setupStepsSkipped = skipped, onboardingDone = s.onboardingDone || last,
                backgroundStepSeen = s.backgroundStepSeen || step >= BACKGROUND_STEP)
        }
        return if (last) SetupNext.Finished else SetupNext.Step(step + 1)
    }

    /** Existing users (onboarding done before step 4 existed) get step 4 marked skipped, once. */
    suspend fun migrateBackgroundStep() {
        settings.update { s ->
            if (s.onboardingDone && !s.backgroundStepSeen) {
                s.copy(setupStepsSkipped = s.setupStepsSkipped + BACKGROUND_STEP, backgroundStepSeen = true)
            } else {
                s
            }
        }
    }

    companion object {
        const val LAST_STEP = 4
        const val BACKGROUND_STEP = 4
    }
}
