package boolgasoft.driss.ui.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import boolgasoft.driss.ui.skinColor

/** The app's colours, for everything drawn in Compose: the skin's, as the action bar's. */
@Composable
fun DrissTheme(content: @Composable () -> Unit) {
    val lContext = LocalContext.current
    MaterialTheme(colorScheme = lightColorScheme(
        primary = Color(lContext.skinColor(androidx.appcompat.R.attr.colorPrimary)),
        secondary = Color(lContext.skinColor(androidx.appcompat.R.attr.colorAccent)),
    ), content = content)
}
