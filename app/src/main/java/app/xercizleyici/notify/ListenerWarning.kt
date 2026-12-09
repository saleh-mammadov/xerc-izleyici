package app.xercizleyici.notify

import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import app.xercizleyici.MainActivity
import app.xercizleyici.R
import app.xercizleyici.settings.SettingsStore
import app.xercizleyici.work.ListenerHealth
import kotlinx.coroutines.runBlocking

/**
 * "Avtomatik qeyd dayanıb" notification: posted once per state change (not every 15 minutes),
 * cancelled when recording is healthy again, and not re-posted for the same state within 24 hours. Tapping opens the setup step that fixes the problem.
 */
object ListenerWarning {
    const val PREFS = "listener_warning"
    private const val KEY_LAST = "last_health"
    private const val KEY_POSTED_AT = "posted_at_"
    private const val REPOST_AFTER_MS = 24L * 60 * 60 * 1000
    const val ID = 1005
    const val EXTRA_SETUP_STEP = "setup_step"

    /** Test seam: replaces the real post. Returns whether something was posted. */
    @Volatile
    internal var poster: ((Context, ListenerHealth, Intent) -> Boolean)? = null

    /** Test seam: replaces the settings read. */
    @Volatile
    internal var onboardingDone: ((Context) -> Boolean)? = null

    /** Test seam: replaces the clock. */
    @Volatile
    internal var now: () -> Long = System::currentTimeMillis

    fun tapIntent(context: Context, health: ListenerHealth): Intent =
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_SETUP_STEP, if (health == ListenerHealth.STUCK) 4 else 1)

    fun update(context: Context, health: ListenerHealth) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val last = prefs.getString(KEY_LAST, null)
        // Nothing to warn about while the user is still in onboarding/setup.
        val onboarded = onboardingDone?.invoke(context)
            ?: runBlocking { SettingsStore(context).current().onboardingDone }
        if (health == ListenerHealth.OK || !onboarded) {
            if (last != null) {
                NotificationManagerCompat.from(context).cancel(ID)
                prefs.edit().remove(KEY_LAST).apply()
            }
            return
        }
        if (last == health.name) return
        // OK in between cancels the notification but keeps this: a flapping state is not re-announced within 24 h.
        val postedAt = prefs.getLong(KEY_POSTED_AT + health.name, 0L)
        if (postedAt != 0L && now() - postedAt < REPOST_AFTER_MS) return
        if (post(context, health)) {
            prefs.edit().putString(KEY_LAST, health.name).putLong(KEY_POSTED_AT + health.name, now()).apply()
        }
    }

    private fun post(context: Context, health: ListenerHealth): Boolean {
        val intent = tapIntent(context, health)
        poster?.let { return it(context, health, intent) }
        val text = context.getString(
            if (health == ListenerHealth.STUCK) R.string.warn_listener_stuck else R.string.warn_listener_access_off,
        )
        return Notifier.post(
            context, Channels.LISTENER, ID, context.getString(R.string.warn_listener_title), text,
            contentIntent = Notifier.activityIntent(context, intent, ID),
        )
    }
}
