package com.ps5controller

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AlertDialog
import com.ps5controller.input.ControllerView
import com.ps5controller.net.InputMessage
import com.ps5controller.ws.WsClient
import java.util.Timer
import kotlin.concurrent.scheduleAtFixedRate

class MainActivity : AppCompatActivity() {
    private lateinit var editIp: EditText
    private lateinit var txtStatus: TextView
    private lateinit var btnConnect: Button
    private lateinit var btnEdit: Button
    private lateinit var btnConfig: Button
    private lateinit var controllerView: ControllerView
    private var wsClient: WsClient? = null
    private var isConnected = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private var heartbeatTimer: Timer? = null

    companion object {
        private const val PREFS = "ps5_controller_prefs"
        private const val KEY_EDIT_MODE = "edit_mode"
        private const val KEY_LAYOUT_PREFIX = "layout_"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        editIp = findViewById(R.id.editIp)
        txtStatus = findViewById(R.id.txtStatus)
        btnConnect = findViewById(R.id.btnConnect)
        btnEdit = findViewById(R.id.btnEdit)
        btnConfig = findViewById(R.id.btnConfig)
        controllerView = findViewById(R.id.controllerView)
        controllerView.onInputEvent = { msg -> sendMessage(msg) }
        btnConnect.setOnClickListener { if (isConnected) disconnect() else connect() }
        btnEdit.setOnClickListener { toggleEditMode() }
        btnConfig.setOnClickListener { showAxisConfigDialog() }

        // Cargar layout guardado
        controllerView.onLayoutChanged = { saveLayout() }
        loadLayout()
        loadAxisConfig()
    }

    private fun showAxisConfigDialog() {
        val cbLeftX = CheckBox(this).apply { text = "Invertir Stick L — X (izquierda)"; setOnCheckedChangeListener { _, c -> controllerView.invertLeftX = c } }
        val cbLeftY = CheckBox(this).apply { text = "Invertir Stick L — Y (arriba/abajo)"; setOnCheckedChangeListener { _, c -> controllerView.invertLeftY = c } }
        val cbRightX = CheckBox(this).apply { text = "Invertir Stick R — X (izquierda)"; setOnCheckedChangeListener { _, c -> controllerView.invertRightX = c } }
        val cbRightY = CheckBox(this).apply { text = "Invertir Stick R — Y (arriba/abajo)"; setOnCheckedChangeListener { _, c -> controllerView.invertRightY = c } }

        // Marcar los actuales
        cbLeftX.isChecked = controllerView.invertLeftX
        cbLeftY.isChecked = controllerView.invertLeftY
        cbRightX.isChecked = controllerView.invertRightX
        cbRightY.isChecked = controllerView.invertRightY

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 24)
            addView(cbLeftX); addView(cbLeftY); addView(cbRightX); addView(cbRightY)
        }

        AlertDialog.Builder(this)
            .setTitle("⚙ Inversión de ejes")
            .setView(container)
            .setPositiveButton("Guardar") { _, _ -> saveAxisConfig() }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun saveAxisConfig() {
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean("invert_left_x", controllerView.invertLeftX)
            .putBoolean("invert_left_y", controllerView.invertLeftY)
            .putBoolean("invert_right_x", controllerView.invertRightX)
            .putBoolean("invert_right_y", controllerView.invertRightY)
            .apply()
    }

    private fun loadAxisConfig() {
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        controllerView.invertLeftX = prefs.getBoolean("invert_left_x", true)
        controllerView.invertLeftY = prefs.getBoolean("invert_left_y", false)
        controllerView.invertRightX = prefs.getBoolean("invert_right_x", true)
        controllerView.invertRightY = prefs.getBoolean("invert_right_y", false)
    }

    private fun toggleEditMode() {
        controllerView.editMode = !controllerView.editMode
        if (controllerView.editMode) {
            btnEdit.text = "Listo"
            btnEdit.setBackgroundColor(android.graphics.Color.parseColor("#FF6600"))
            Toast.makeText(this, "Arrastra los controles a tu gusto. Toca 'Listo' para guardar.", Toast.LENGTH_LONG).show()
        } else {
            btnEdit.text = "Editar"
            btnEdit.setBackgroundColor(android.graphics.Color.parseColor("#00AA66"))
            saveLayout()
            Toast.makeText(this, "Posiciones guardadas ✔", Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveLayout() {
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        val offsets = controllerView.getOffsets()
        for ((id, off) in offsets) {
            editor.putFloat(KEY_LAYOUT_PREFIX + id + "_x", off.first)
            editor.putFloat(KEY_LAYOUT_PREFIX + id + "_y", off.second)
        }
        editor.putBoolean(KEY_EDIT_MODE, controllerView.editMode)
        editor.apply()
    }

    private fun loadLayout() {
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val ids = listOf("stick_left", "stick_right", "dpad", "abxy", "lt", "lb", "rb", "rt", "start", "select")
        val saved = mutableMapOf<String, Pair<Float, Float>>()
        for (id in ids) {
            val x = prefs.getFloat(KEY_LAYOUT_PREFIX + id + "_x", 0f)
            val y = prefs.getFloat(KEY_LAYOUT_PREFIX + id + "_y", 0f)
            if (x != 0f || y != 0f) saved[id] = Pair(x, y)
        }
        if (saved.isNotEmpty()) controllerView.loadOffsets(saved)
    }

    override fun onDestroy() { super.onDestroy(); disconnect(); saveLayout() }

    private fun connect() {
        val ip = editIp.text.toString().trim()
        if (ip.isBlank()) { Toast.makeText(this, "Ingresa IP del PC", Toast.LENGTH_SHORT).show(); return }
        setStatus("Conectando...", "#FFAA00")
        btnConnect.isEnabled = false
        wsClient = WsClient("ws://$ip:9000",
            onConnected = { mainHandler.post { isConnected = true; setStatus("Conectado ✔", "#00FF88"); btnConnect.text = "Desconectar"; btnConnect.isEnabled = true; startHeartbeat() } },
            onDisconnected = { r -> mainHandler.post { onDisconnect(r) } },
            onError = { e -> mainHandler.post { setStatus("Error: $e", "#FF4444"); btnConnect.isEnabled = true } }
        )
        wsClient?.connect()
    }

    private fun disconnect() {
        stopHeartbeat(); wsClient?.disconnect(); wsClient = null; isConnected = false
        setStatus("Desconectado", "#FF4444"); btnConnect.text = "Conectar"; btnConnect.isEnabled = true
    }

    private fun onDisconnect(reason: String) {
        stopHeartbeat(); isConnected = false
        setStatus("Desconectado", "#FF4444"); btnConnect.text = "Conectar"; btnConnect.isEnabled = true
    }

    private fun sendMessage(msg: InputMessage) { if (isConnected) wsClient?.send(msg) }

    private fun startHeartbeat() {
        stopHeartbeat()
        heartbeatTimer = Timer()
        heartbeatTimer?.scheduleAtFixedRate(3000, 3000) { sendMessage(InputMessage.Heartbeat()) }
    }
    private fun stopHeartbeat() { heartbeatTimer?.cancel(); heartbeatTimer = null }

    private fun setStatus(text: String, color: String) {
        mainHandler.post { txtStatus.text = text; txtStatus.setTextColor(android.graphics.Color.parseColor(color)) }
    }
}