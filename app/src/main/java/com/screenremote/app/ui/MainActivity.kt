package com.screenremote.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.screenremote.app.R
import com.screenremote.app.discovery.DeviceDiscovery
import com.screenremote.app.model.DeviceType
import com.screenremote.app.model.DiscoveredDevice
import com.screenremote.app.model.SavedDevice
import com.screenremote.app.store.DeviceStore

class MainActivity : AppCompatActivity() {

    private lateinit var discovery: DeviceDiscovery
    private lateinit var adapter: DeviceListAdapter
    private lateinit var store: DeviceStore
    private lateinit var progress: ProgressBar
    private lateinit var empty: TextView
    private lateinit var scanButton: MaterialButton

    private var discovered: List<DiscoveredDevice> = emptyList()

    // الأنواع المتاحة للإضافة اليدوية
    private val manualTypes = listOf(
        DeviceType.ANDROID_TV, DeviceType.SAMSUNG, DeviceType.LG,
        DeviceType.ROKU, DeviceType.ENIGMA2
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        progress = findViewById(R.id.progress)
        empty = findViewById(R.id.empty)
        scanButton = findViewById(R.id.scanButton)
        store = DeviceStore(this)

        adapter = DeviceListAdapter(
            onClick = { openDevice(it) },
            onLongClick = { onLongPress(it) }
        )
        val list = findViewById<RecyclerView>(R.id.deviceList)
        list.layoutManager = LinearLayoutManager(this)
        list.adapter = adapter

        discovery = DeviceDiscovery(this)
        scanButton.setOnClickListener { startScan() }
        findViewById<View>(R.id.btnAddManual).setOnClickListener { showAddDialog() }
        findViewById<View>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        requestNotificationPermission()
        refreshList()
        startScan()
    }

    override fun onResume() {
        super.onResume()
        refreshList()
    }

    private fun startScan() {
        empty.visibility = View.GONE
        progress.visibility = View.VISIBLE
        scanButton.isEnabled = false

        discovery.stop()
        discovery.start { devices ->
            discovered = devices
            refreshList()
        }
        progress.postDelayed({
            progress.visibility = View.GONE
            scanButton.isEnabled = true
            refreshList()
        }, 27000)
    }

    /** الأجهزة المحفوظة أولاً ثم المكتشفة غير المحفوظة. */
    private fun refreshList() {
        val saved = store.list()
        val savedIps = saved.map { it.ip }.toSet()
        val combined = ArrayList<DiscoveredDevice>()
        saved.forEach { combined.add(it.toDiscovered()) }
        discovered.forEach { if (it.ip !in savedIps) combined.add(it) }
        adapter.submit(combined, savedIps)
        empty.visibility = if (combined.isEmpty() && progress.visibility == View.GONE)
            View.VISIBLE else View.GONE
    }

    private fun openDevice(device: DiscoveredDevice) {
        val saved = store.get(device.ip)
        val toSave = saved ?: SavedDevice(device.name, device.ip, device.port, device.type)
        store.save(toSave)
        store.setLast(device.ip)

        val intent = Intent(this, RemoteActivity::class.java).apply {
            putExtra(RemoteActivity.EXTRA_NAME, toSave.name)
            putExtra(RemoteActivity.EXTRA_IP, toSave.ip)
            putExtra(RemoteActivity.EXTRA_PORT, toSave.port)
            putExtra(RemoteActivity.EXTRA_TYPE, toSave.type.name)
            putExtra(RemoteActivity.EXTRA_USER, toSave.user)
            putExtra(RemoteActivity.EXTRA_PASS, toSave.password)
        }
        startActivity(intent)
    }

    private fun onLongPress(device: DiscoveredDevice) {
        val saved = store.get(device.ip)
        if (saved == null) {
            store.save(SavedDevice(device.name, device.ip, device.port, device.type))
            refreshList()
            Toast.makeText(this, "تم حفظ الجهاز", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle(saved.name)
            .setItems(arrayOf("إعادة تسمية", "حذف")) { _, which ->
                when (which) {
                    0 -> renameDialog(saved)
                    1 -> {
                        store.remove(saved.ip)
                        refreshList()
                    }
                }
            }
            .show()
    }

    private fun renameDialog(device: SavedDevice) {
        val input = EditText(this).apply { setText(device.name) }
        AlertDialog.Builder(this)
            .setTitle("إعادة تسمية")
            .setView(input)
            .setPositiveButton(getString(R.string.ok)) { _, _ ->
                val newName = input.text.toString().trim()
                if (newName.isNotEmpty()) {
                    store.rename(device.ip, newName)
                    refreshList()
                }
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }

    private fun showAddDialog() {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_add_device, null)
        val etName = view.findViewById<EditText>(R.id.etName)
        val etIp = view.findViewById<EditText>(R.id.etIp)
        val etPort = view.findViewById<EditText>(R.id.etPort)
        val etUser = view.findViewById<EditText>(R.id.etUser)
        val etPass = view.findViewById<EditText>(R.id.etPass)
        val spType = view.findViewById<Spinner>(R.id.spType)
        spType.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item,
            manualTypes.map { it.label }
        )

        AlertDialog.Builder(this)
            .setTitle("إضافة جهاز يدوياً")
            .setView(view)
            .setPositiveButton("إضافة") { _, _ ->
                val ip = etIp.text.toString().trim()
                if (ip.isEmpty()) {
                    Toast.makeText(this, "أدخل عنوان IP", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val type = manualTypes[spType.selectedItemPosition]
                val port = etPort.text.toString().trim().toIntOrNull() ?: 0
                val name = etName.text.toString().trim().ifEmpty { "${type.label} ($ip)" }
                val user = etUser.text.toString().trim().ifEmpty { null }
                val pass = etPass.text.toString().ifEmpty { null }
                store.save(SavedDevice(name, ip, port, type, user, pass))
                store.setLast(ip)
                refreshList()
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        discovery.stop()
    }
}
