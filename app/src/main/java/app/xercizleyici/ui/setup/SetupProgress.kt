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
            s.copy(setupStepsSkipped = skipped, onboardingDone = s.onboardingDone || last)
        }
        return if (last) SetupNext.Finished else SetupNext.Step(step + 1)
    }

    companion object {
        const val LAST_STEP = 3
    }
}
