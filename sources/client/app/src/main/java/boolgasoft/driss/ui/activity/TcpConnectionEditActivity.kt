package boolgasoft.driss.ui.activity

import android.os.Bundle
import android.widget.EditText
import boolgasoft.driss.R
import boolgasoft.driss.pref.TcpConnectPref

class TcpConnectionEditActivity : ConnectionEditActivity() {

    private lateinit var mTcpConnPref: TcpConnectPref
    private lateinit var mHostEditText: EditText
    private lateinit var mPortEditText: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        // has to be called before "super.onCreate"
        setContentView(R.layout.activity_tcp_connection_edit)

        super.onCreate(savedInstanceState)
        // the manifest's label follows the phone's language before Android 13, not the one
        // chosen in the settings
        setTitle(R.string.text_remote_computer)

        mTcpConnPref = connPref as TcpConnectPref

        mHostEditText = findViewById(R.id.host)
        mPortEditText = findViewById(R.id.port)
    }

    // The port in ASCII digits whatever the phone's language: formatted for the locale, it
    // would come out in Arabic or Persian digits in a field that must stay ASCII.
    @Suppress("SetTextI18n")
    override fun onResume() {
        super.onResume()

        mHostEditText.setText(mTcpConnPref.host)
        mPortEditText.setText(mTcpConnPref.port.toString())
    }

    override fun onPause() {
        super.onPause()

        mTcpConnPref.host = mHostEditText.text.toString()
        mTcpConnPref.port = mPortEditText.text.toString().toInt()
    }
}
