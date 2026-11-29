package boolgasoft.driss.ui.activity

import android.app.Activity
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import kotlin.math.max

/**
 * From Android 15, an application targeting it is drawn under the system bars (edge to
 * edge), and from Android 16 it cannot refuse. The content gets as padding what covers it:
 *
 * - at the top, the theme's action bar: AppCompat no longer moves the content below it, the
 *   action bar overlaps it (measured, not assumed: before Android 15 the overlap is zero);
 * - on the sides and at the bottom, the navigation bar and a display cutout. Before Android
 *   15 the window keeps clear of them itself, and these insets are zero.
 *
 * To call once the content is set.
 */
fun Activity.keepContentClearOfSystemBars() {
    val lContent = findViewById<View>(android.R.id.content)
    val lActionBar: View? = findViewById(androidx.appcompat.R.id.action_bar_container)

    fun actionBarOverlap(): Int {
        if (lActionBar == null || !lActionBar.isShown) {
            return 0
        }
        val lBar = IntArray(2)
        val lContentAt = IntArray(2)
        lActionBar.getLocationInWindow(lBar)
        lContent.getLocationInWindow(lContentAt)
        return max(0, lBar[1] + lActionBar.height - lContentAt[1])
    }

    fun updateTop() {
        val lTop = actionBarOverlap()
        if (lContent.paddingTop != lTop) {
            lContent.updatePadding(top = lTop)
        }
    }

    ViewCompat.setOnApplyWindowInsetsListener(lContent) { lView, lInsets ->
        val lBars = lInsets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
        lView.updatePadding(left = lBars.left, right = lBars.right, bottom = lBars.bottom)
        lInsets
    }
    // the action bar's place is known only once laid out, and moves with it
    lActionBar?.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateTop() }
    lContent.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateTop() }
}
