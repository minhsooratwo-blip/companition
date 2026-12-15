package com.minhsoora.tracker.companion

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private lateinit var healthConnectBridge: HealthConnectBridge
    private lateinit var textStatus: TextView

    private val healthPermissionLauncher =
        registerForActivityResult(HealthConnectBridge.permissionRequestContract()) { granted ->
            Toast.makeText(
                this,
                "Da cap ${granted.size}/${HealthConnectBridge.REQUIRED_PERMISSIONS.size} quyen Health Connect",
                Toast.LENGTH_LONG
            ).show()
            refreshStatus()
        }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* no-op, just needed on API 33+ */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = Prefs(this)
        healthConnectBridge = HealthConnectBridge(this)
        textStatus = findViewById(R.id.textStatus)

        val editHost = findViewById<EditText>(R.id.editHost).apply { setText(prefs.agentHost) }
        val editPort = findViewById<EditText>(R.id.editPort).apply { setText(prefs.agentPort.toString()) }
        val editToken = findViewById<EditText>(R.id.editToken).apply { setText(prefs.token) }

        findViewById<Button>(R.id.buttonSave).setOnClickListener {
            prefs.agentHost = editHost.text.toString().ifBlank { "127.0.0.1" }
            prefs.agentPort = editPort.text.toString().toIntOrNull() ?: 8787
            prefs.token = editToken.text.toString()
            Toast.makeText(this, "Da luu cau hinh", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.buttonToggleService).setOnClickListener {
            if (prefs.token.isBlank()) {
                Toast.makeText(this, "Hay nhap COMPANION_APP_TOKEN va bam 'Luu cau hinh' truoc", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            if (prefs.serviceEnabled) {
                stopService(Intent(this, MonitorService::class.java))
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                ContextCompat.startForegroundService(this, Intent(this, MonitorService::class.java))
            }
            // onCreate/onDestroy of the service flip prefs.serviceEnabled;
            // give it a moment before refreshing the label.
            findViewById<Button>(R.id.buttonToggleService).postDelayed({ refreshStatus() }, 500)
        }

        findViewById<Button>(R.id.buttonHealthConnect).setOnClickListener {
            if (!HealthConnectBridge.isAvailable(this)) {
                Toast.makeText(
                    this,
                    "Thiet bi nay khong co Health Connect (can cai dat tu Play Store tren Android 13 tro xuong, hoac co san tren Android 14+)",
                    Toast.LENGTH_LONG
                ).show()
                return@setOnClickListener
            }
            healthPermissionLauncher.launch(HealthConnectBridge.REQUIRED_PERMISSIONS)
        }

        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun refreshStatus() {
        CoroutineScope(Dispatchers.Main).launch {
            val granted = try {
                healthConnectBridge.grantedPermissions()
            } catch (_: Exception) {
                emptySet()
            }
            val serviceLabel = if (prefs.serviceEnabled) "DANG CHAY" else "DA TAT"
            findViewById<Button>(R.id.buttonToggleService).text =
                if (prefs.serviceEnabled) "Tat dich vu theo doi" else "Bat dich vu theo doi"
            textStatus.text = buildString {
                append("Dich vu: $serviceLabel\n")
                append("Dia chi Agent: ${prefs.baseUrl()}\n")
                append("Health Connect: ${if (HealthConnectBridge.isAvailable(this@MainActivity)) "co san" else "KHONG co tren thiet bi nay"}\n")
                append("Quyen Health Connect da cap: ${granted.size}/${HealthConnectBridge.REQUIRED_PERMISSIONS.size}")
            }
        }
    }
}
