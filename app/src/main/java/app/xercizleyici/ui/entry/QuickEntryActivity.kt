package app.xercizleyici.ui.entry

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import app.xercizleyici.ui.theme.XercTheme

/**
 * Cash entry form (spec §7.4). Opened from the "Nağd xərc" launcher alias, the static shortcut,
 * the Quick Settings tile, the widget and the app itself. It never asks for the biometric lock and
 * does no work in [onCreate] beyond reading the optional edit id and setting content.
 */
class QuickEntryActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val expenseId = intent.expenseIdOrNull()
        setContent {
            XercTheme {
                EntryHost(expenseId = expenseId, onDone = ::finish)
            }
        }
    }

    companion object {
        /** `Long` id of the expense to edit; absent for a new expense. */
        const val EXTRA_EXPENSE_ID = "app.xercizleyici.extra.EXPENSE_ID"

        fun newIntent(context: Context, expenseId: Long? = null): Intent =
            Intent(context, QuickEntryActivity::class.java).apply {
                if (expenseId != null) putExtra(EXTRA_EXPENSE_ID, expenseId)
            }

        internal fun Intent.expenseIdOrNull(): Long? =
            if (hasExtra(EXTRA_EXPENSE_ID)) getLongExtra(EXTRA_EXPENSE_ID, 0L) else null
    }
}
