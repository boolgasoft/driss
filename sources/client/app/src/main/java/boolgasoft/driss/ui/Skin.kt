package boolgasoft.driss.ui

import android.content.Context
import android.content.SharedPreferences
import android.util.TypedValue
import androidx.annotation.AttrRes
import androidx.annotation.ColorInt
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import boolgasoft.driss.R
import boolgasoft.funcboard.compose.FunctionKeyStyle
import boolgasoft.funcboard.compose.LetterKeyStyle
import boolgasoft.funcboard.compose.PopupStyle

/**
 * The colour schemes the user chooses from (Settings > Appearance). Each is a pair of styles
 * in themes.xml that give every colour role of attrs.xml: [style] laid over every screen's
 * theme, [controlStyle] then over the main screen's.
 *
 * @property key what the preferences keep: never change it, a renamed key loses the choice
 */
enum class Skin(val key: String, val title: Int, val style: Int, val controlStyle: Int) {
    GRAPHITE("graphite", R.string.text_skin_graphite, R.style.Skin_Graphite, R.style.Skin_Graphite_Control),
    FULL_MOON("full_moon", R.string.text_skin_full_moon, R.style.Skin_FullMoon, R.style.Skin_FullMoon_Control);

    companion object {
        const val PREFERENCE = "skin"
        val DEFAULT = GRAPHITE

        /** The skin chosen; the default one for an unknown key (a skin removed since). */
        fun current(preferences: SharedPreferences): Skin {
            val lKey = preferences.getString(PREFERENCE, null)
            return entries.firstOrNull { it.key == lKey } ?: DEFAULT
        }
    }
}

/** A colour of the skin, from the theme of this context (an activity's, once skinned). */
@ColorInt
fun Context.skinColor(@AttrRes attr: Int): Int {
    val lValue = TypedValue()
    check(theme.resolveAttribute(attr, lValue, true)) { "Colour not in the theme: " + resources.getResourceName(attr) }
    return lValue.data
}

/** The keyboard's look, from the skin of this context: each option has its own role. */
class FuncboardSkin(val letters: LetterKeyStyle, val functions: FunctionKeyStyle, val popup: PopupStyle)

fun Context.funcboardSkin(): FuncboardSkin {
    fun c(attr: Int) = Color(skinColor(attr))
    return FuncboardSkin(
        letters = LetterKeyStyle(
            background = c(R.attr.drissLetter),
            content = c(R.attr.drissLetterContent),
            pressed = c(R.attr.drissLetterPressed),
            pressedContent = c(R.attr.drissLetterPressedContent),
            hint = c(R.attr.drissLetterHint),
        ),
        functions = FunctionKeyStyle(
            background = c(R.attr.drissFunction),
            content = c(R.attr.drissFunctionContent),
            pressed = c(R.attr.drissFunctionPressed),
            pressedContent = c(R.attr.drissFunctionPressedContent),
            hint = c(R.attr.drissFunctionHint),
            armed = c(R.attr.drissFunctionArmed),
            armedContent = c(R.attr.drissFunctionArmedContent),
            locked = c(R.attr.drissFunctionLocked),
            lockedContent = c(R.attr.drissFunctionLockedContent),
            longPressed = c(R.attr.drissFunctionLongPressed),
            longPressedContent = c(R.attr.drissFunctionLongPressedContent),
        ),
        popup = PopupStyle(
            background = c(R.attr.drissPopup),
            key = c(R.attr.drissPopupKey),
            keyContent = c(R.attr.drissPopupKeyContent),
            pressed = c(R.attr.drissPopupPressed),
            pressedContent = c(R.attr.drissPopupPressedContent),
            // As wide as the main screen's gaps.
            border = BorderStroke((resources.getDimension(R.dimen.driss_gap) / resources.displayMetrics.density).dp,
                c(R.attr.drissPopupBorder)),
        ),
    )
}
