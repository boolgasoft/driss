package boolgasoft.driss.ui.activity

import android.os.Bundle
import android.view.MenuItem
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import boolgasoft.driss.App
import boolgasoft.driss.R
import boolgasoft.driss.ui.settings.DrissTheme
import boolgasoft.driss.ui.settings.SettingsScreen

/** The settings, in Compose; the action bar stays the app's. */
class GeneralSettingsActivity : DrissActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // the manifest's label follows the phone's language before Android 13, not the one
        // chosen in the settings
        setTitle(R.string.text_settings)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        setContent {
            DrissTheme {
                Surface {
                    SettingsScreen(App.getPreferences())
                }
            }
        }
        keepContentClearOfSystemBars()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
        }
        return true
    }
}
