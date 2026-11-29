package boolgasoft.driss.pref

import android.content.SharedPreferences
import boolgasoft.driss.protocol.CommandConnection
import java.io.IOException

abstract class ConnectPref : Comparable<ConnectPref> {

    var name = ""
    var password = CommandConnection.DEFAULT_PASSWORD

    open fun save(editor: SharedPreferences.Editor, position: Int) {
        editor.putString("connection_${position}_name", name)
        editor.putString("connection_${position}_password", password)
    }

    @Throws(IOException::class)
    abstract fun connect(): CommandConnection

    override fun compareTo(other: ConnectPref): Int = name.compareTo(other.name)

    companion object {
        fun load(preferences: SharedPreferences, position: Int): ConnectPref {
            val lConnection = TcpConnectPref.load(preferences, position)
            lConnection.name = preferences.getString("connection_${position}_name", null) ?: ""
            lConnection.password = preferences.getString("connection_${position}_password", null) ?: ""
            return lConnection
        }
    }
}
