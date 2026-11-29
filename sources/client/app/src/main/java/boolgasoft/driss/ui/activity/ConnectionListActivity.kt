package boolgasoft.driss.ui.activity

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.ListView
import android.widget.RadioButton
import android.widget.TextView
import boolgasoft.driss.App
import boolgasoft.driss.R
import boolgasoft.driss.pref.ConnectPref
import boolgasoft.driss.pref.ConnectPrefList

class ConnectionListActivity : DrissActivity() {

    private lateinit var mConnPrefList: ConnectPrefList
    private lateinit var mConnListAdapter: ConnectionListAdapter
    private lateinit var mAlertDialog: AlertDialog
    private var mItemLongClickPosition = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // the manifest's label follows the phone's language before Android 13, not the one
        // chosen in the settings
        setTitle(R.string.text_remote_computers)
        setContentView(R.layout.activity_connection_list)
        keepContentClearOfSystemBars()

        supportActionBar?.setDisplayHomeAsUpEnabled(true) // show back button

        mConnPrefList = App.getConnectionPrefList()
        mConnListAdapter = ConnectionListAdapter(mConnPrefList)

        val lListView = findViewById<ListView>(R.id.list_view)
        lListView.adapter = mConnListAdapter
        // a text that stays while the list is empty, rather than a toast at each opening
        lListView.emptyView = findViewById(R.id.list_empty)
        lListView.setOnItemClickListener { _, _, position, _ -> useConnection(position) }
        lListView.setOnItemLongClickListener { _, _, position, _ ->
            mItemLongClickPosition = position
            mAlertDialog.show()
            true
        }

        mAlertDialog = AlertDialog.Builder(this)
            .setItems(R.array.connection_action_name) { _, which -> menu(which) }
            .create()
    }

    override fun onResume() {
        super.onResume()

        refresh()
    }

    override fun onPause() {
        super.onPause()

        mConnPrefList.save()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menu.add(Menu.NONE, NEW_MENU_ITEM_ID, Menu.NONE, R.string.text_new)

        return super.onCreateOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
        } else {
            addConnection()
        }
        return true
    }

    private fun menu(which: Int) {
        when (which) {
            0 -> useConnection(mItemLongClickPosition)
            1 -> edit(mConnPrefList.get(mItemLongClickPosition))
            2 -> removeConnection()
        }
    }

    private fun addConnection() {
        refresh()
        edit(mConnPrefList.add())
    }

    private fun edit(connection: ConnectPref) {
        ConnectionEditActivity.connPref = connection
        startActivity(Intent(this, TcpConnectionEditActivity::class.java))
    }

    private fun useConnection(position: Int) {
        mConnPrefList.use(position)
        refresh()
    }

    private fun removeConnection() {
        mConnPrefList.remove(mItemLongClickPosition)
        refresh()
    }

    private fun refresh() {
        mConnPrefList.sort()
        mConnListAdapter.notifyDataSetChanged()
    }

    private inner class ConnectionListAdapter(private val connections: ConnectPrefList) : BaseAdapter() {

        private var mUsedPosition = connections.getUsedPosition()

        override fun notifyDataSetChanged() {
            super.notifyDataSetChanged()
            mUsedPosition = connections.getUsedPosition()
        }

        override fun getCount(): Int = connections.getCount()

        override fun getItem(position: Int): ConnectPref = connections.get(position)

        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val lView = convertView
                ?: LayoutInflater.from(this@ConnectionListActivity).inflate(R.layout.list_view_item, parent, false)

            lView.findViewById<RadioButton>(R.id.use).isChecked = position == mUsedPosition
            lView.findViewById<ImageView>(R.id.icon).setImageResource(R.drawable.ic_wifi)
            lView.findViewById<TextView>(R.id.name).text = connections.get(position).name

            return lView
        }
    }

    private companion object {
        const val NEW_MENU_ITEM_ID = 0
    }
}
