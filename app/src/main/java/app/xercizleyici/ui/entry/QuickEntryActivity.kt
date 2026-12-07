package app.xercizleyici.ui.entry

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import app.xercizleyici.ui.theme.XercTheme

/**
 * Cash entry form (spec 7.4): always a new expense (editing lives in the category edit sheet). Opened from
 * the "Nağd xərc" launcher alias, the static shortcut, the Quick Settings tile, the widget and the app
 * itself. It never asks for the biometric lock and does no work in [onCreate] beyond setting content.
 */
class QuickEntryActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            XercTheme {
                EntryHost(onDone = ::finish)
            }
        }
    }

    companion object {
        fun newIntent(context: Context): Intent = Intent(context, QuickEntryActivity::class.java)
    }
}
