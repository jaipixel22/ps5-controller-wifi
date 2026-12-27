package com.ps5controller.ws

import android.util.Log
import com.google.gson.Gson
import com.ps5controller.net.InputMessage
import org.java_websocket.client.WebSocketClient
import org.java_websocket.handshake.ServerHandshake
import java.net.URI

class WsClient(
    private val serverUrl: String,
    private val onConnected: () -> Unit,
    private val onDisconnected: (String) -> Unit,
    private val onError: (String) -> Unit
) {
    companion object { private const val TAG = "WsClient" }
    private val gson = Gson()
    private var socket: WebSocketClient? = null
    private var isConnected = false

    fun connect() {
        Log.d(TAG, "Conectando a $serverUrl")
        socket = object : WebSocketClient(URI(serverUrl)) {
            override fun onOpen(handshakedata: ServerHandshake?) {
                isConnected = true
                Log.i(TAG, "Conectado")
                onConnected()
            }
            override fun onMessage(message: String?) { Log.d(TAG, "Msg: $message") }
            override fun onClose(code: Int, reason: String?, remote: Boolean) {
                isConnected = false
                onDisconnected(reason ?: "Cerrado")
            }
            override fun onError(ex: Exception?) {
                isConnected = false
                onError(ex?.message ?: "Error")
            }
        }
        socket?.connect()
    }

    fun send(message: InputMessage) {
        if (!isConnected || socket?.isOpen != true) return
        try { socket?.send(gson.toJson(message)) } catch (e: Exception) { Log.e(TAG, "Error send", e) }
    }

    fun disconnect() { isConnected = false; socket?.close(); socket = null }
    fun isConnected(): Boolean = isConnected && socket?.isOpen == true
}
