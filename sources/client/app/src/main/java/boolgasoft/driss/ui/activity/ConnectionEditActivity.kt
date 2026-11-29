package boolgasoft.driss.ui.activity

import android.os.Bundle
import android.text.InputType
import android.view.MenuItem
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import boolgasoft.driss.R
import boolgasoft.driss.pref.ConnectPref
import kotlin.math.max

abstract class ConnectionEditActivity : DrissActivity() {

    private lateinit var mNameEditText: EditText
    private lateinit var mPasswordEditText: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // the subclass sets its content before calling this
        keepContentClearOfSystemBars()

        supportActionBar?.setDisplayHomeAsUpEnabled(true) // show back button

        findViewById<Button>(R.id.save).setOnClickListener { finish() }

        mNameEditText = findViewById(R.id.name)
        mPasswordEditText = findViewById(R.id.password)
        findViewById<CheckBox>(R.id.showPassword).setOnCheckedChangeListener { _, checked ->
            val lSelection = mPasswordEditText.selectionEnd
            mPasswordEditText.inputType = InputType.TYPE_CLASS_TEXT or
                    if (checked) InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD else InputType.TYPE_TEXT_VARIATION_PASSWORD
            mPasswordEditText.setSelection(max(0, lSelection))
        }
    }

    override fun onResume() {
        super.onResume()

        mNameEditText.setText(connPref.name)
        mPasswordEditText.setText(connPref.password)
    }

    override fun onPause() {
        super.onPause()

        connPref.name = mNameEditText.text.toString()
        connPref.password = mPasswordEditText.text.toString()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
        }
        return true
    }

    companion object {
        /** The connection being edited, set by the list before it opens this screen. */
        lateinit var connPref: ConnectPref
    }
}
