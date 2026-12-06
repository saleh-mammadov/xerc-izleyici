package app.xercizleyici

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.viewmodel.compose.viewModel
import app.xercizleyici.ui.capture.CaptureScreen
import app.xercizleyici.ui.capture.CaptureViewModel
import app.xercizleyici.ui.theme.XercTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            XercTheme {
                val viewModel: CaptureViewModel = viewModel(
                    factory = CaptureViewModel.Factory(applicationContext),
                )
                CaptureScreen(viewModel)
            }
        }
    }
}
