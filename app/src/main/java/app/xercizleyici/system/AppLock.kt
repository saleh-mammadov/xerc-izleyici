package app.xercizleyici.system

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * App lock timing (spec 7.11): when enabled, the main app needs unlocking on process start and after more
 * than [timeoutMs] in the background. Turning the lock on while the app is open does not lock at once.
 * Pure state machine; [MainActivity][app.xercizleyici.MainActivity] drives it from `onStart`/`onStop`.
 * Cash entry (`QuickEntryActivity`) never uses it.
 */
class AppLock(
    private val clock: () -> Long = { SystemClock.elapsedRealtime() },
    private val timeoutMs: Long = 60_000L,
) {
    private var unlocked = false
    private var backgroundSince: Long? = null

    /** The app left the foreground (not a configuration change). */
    fun onBackground() {
        if (unlocked && backgroundSince == null) backgroundSince = clock()
    }

    /** The app came back to the foreground. */
    fun onForeground() {
        val since = backgroundSince ?: return
        backgroundSince = null
        if (clock() - since > timeoutMs) unlocked = false
    }

    /** True when the lock screen must be shown now. With the lock disabled the session counts as unlocked. */
    fun needsUnlock(enabled: Boolean): Boolean {
        if (!enabled) {
            unlocked = true
            return false
        }
        return !unlocked
    }

    fun onUnlocked() {
        unlocked = true
        backgroundSince = null
    }

    companion object {
        /** Process-wide instance so rotation keeps the state and a new process starts locked. */
        val shared: AppLock by lazy { AppLock() }
    }
}

/**
 * The system BiometricPrompt (fingerprint, falling back to the phone PIN/pattern/password). Create it in
 * `onCreate` so the prompt reconnects to the new activity after a configuration change.
 */
class AppLockPrompt(activity: FragmentActivity, onSuccess: () -> Unit) {
    private val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                // Stay locked; "Kilidi aç" shows the prompt again.
                Log.w(TAG, "Authentication error $errorCode")
            }
        },
    )

    fun show(title: String, subtitle: String) {
        try {
            val builder = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
            } else {
                @Suppress("DEPRECATION")
                builder.setDeviceCredentialAllowed(true)
            }
            prompt.authenticate(builder.build())
        } catch (e: Exception) {
            Log.w(TAG, "BiometricPrompt failed", e)
        }
    }

    companion object {
        private const val TAG = "AppLockPrompt"

        /** False when the phone has no screen lock, so there is nothing to authenticate with. */
        fun canAuthenticate(context: Context): Boolean {
            val km = context.getSystemService(KeyguardManager::class.java) ?: return false
            return km.isDeviceSecure
        }
    }
}
