package boolgasoft.driss.ui.activity

import android.os.Bundle
import android.view.MenuItem
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import boolgasoft.driss.R
import boolgasoft.driss.ui.settings.DrissTheme
import com.mikepenz.aboutlibraries.ui.compose.android.produceLibraries
import com.mikepenz.aboutlibraries.ui.compose.m3.LibrariesContainer

/**
 * Settings > About > Open source licenses: DRISS's own license and NOTICE, then the libraries
 * the app ships with their licenses, listed at build time by AboutLibraries.
 */
class LicensesActivity : DrissActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setTitle(R.string.text_open_source_licenses)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        setContent {
            DrissTheme {
                Surface {
                    LicensesScreen()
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

@Composable
private fun LicensesScreen() {
    val lLibraries by produceLibraries(R.raw.aboutlibraries)
    val lContext = LocalContext.current
    // NOTICE, the repository's, copied into the assets at build time
    val lNotice = lContext.assets.open("NOTICE").use { it.readBytes().toString(Charsets.UTF_8) }
    LibrariesContainer(lLibraries, Modifier.fillMaxSize(), header = {
        item {
            Column(Modifier.padding(16.dp)) {
                Text(stringResource(R.string.text_license_driss, stringResource(R.string.app_name)),
                    style = MaterialTheme.typography.bodyLarge)
                Text(lNotice, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(top = 12.dp))
            }
            HorizontalDivider()
        }
    })
}
