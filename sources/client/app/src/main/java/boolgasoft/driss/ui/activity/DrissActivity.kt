package boolgasoft.driss.ui.activity

import android.content.res.Resources
import androidx.appcompat.app.AppCompatActivity
import boolgasoft.driss.App
import boolgasoft.driss.ui.Skin

/**
 * Every screen of the app: its theme gets the skin chosen in the settings, before anything
 * is drawn, and the screen is drawn again when the skin changes while it is behind another.
 */
abstract class DrissActivity : AppCompatActivity() {

    /** The main screen has its own variant of each skin (its bars, its window). */
    protected open val isControlScreen: Boolean get() = false

    private var mSkin: Skin? = null

    // Called whenever the theme is set (from the manifest, then by AppCompat): the skin is laid
    // over it each time, so that nothing of the theme's own colours remains.
    override fun onApplyThemeResource(theme: Resources.Theme, resid: Int, first: Boolean) {
        super.onApplyThemeResource(theme, resid, first)
        val lSkin = Skin.current(App.getPreferences())
        theme.applyStyle(lSkin.style, true)
        if (isControlScreen) {
            theme.applyStyle(lSkin.controlStyle, true)
        }
        mSkin = lSkin
    }

    override fun onResume() {
        super.onResume()
        if (mSkin != Skin.current(App.getPreferences())) {
            recreate()
        }
    }
}
