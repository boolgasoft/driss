package boolgasoft.driss.pref

import android.content.SharedPreferences
import androidx.core.content.edit

class ConnectPrefList(private val preferences: SharedPreferences) {

    private val mConnections = ArrayList<ConnectPref>()

    var used: ConnectPref? = null
        private set

    init {
        for (lIdx in 0 until preferences.getInt("connection_count", 0)) {
            mConnections.add(ConnectPref.load(preferences, lIdx))
        }
        val lPosition = preferences.getInt("connection_use", -1)
        if (lPosition >= 0) {
            used = get(lPosition)
        }
    }

    fun save() {
        preferences.edit {
            putInt("connection_count", mConnections.size)
            putInt("connection_use", getUsedPosition())
            for (lIdx in mConnections.indices) {
                mConnections[lIdx].save(this, lIdx)
            }
        }
    }

    fun sort() {
        mConnections.sort()
    }

    fun add(): ConnectPref {
        val lConnection = TcpConnectPref()
        mConnections.add(lConnection)
        if (mConnections.size == 1) {
            used = lConnection
        }
        return lConnection
    }

    fun remove(position: Int) {
        if (mConnections.removeAt(position) === used) {
            used = null
        }
    }

    fun get(position: Int): ConnectPref = mConnections[position]

    fun getCount(): Int = mConnections.size

    fun use(position: Int) {
        used = get(position)
    }

    fun getUsedPosition(): Int = mConnections.indexOf(used)
}
