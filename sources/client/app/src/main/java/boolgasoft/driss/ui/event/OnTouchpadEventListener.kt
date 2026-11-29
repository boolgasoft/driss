package boolgasoft.driss.ui.event

import android.view.View

fun interface OnTouchpadEventListener {
    fun onTouchpadEvent(view: View, event: TouchpadEvent)
}
