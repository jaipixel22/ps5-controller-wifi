package com.ps5controller.net

import com.google.gson.annotations.SerializedName

sealed class InputMessage {
    data class ButtonEvent(val type: String = "button", val button: String, val pressed: Boolean) : InputMessage()
    data class StickEvent(val type: String = "stick", val stick: String, val x: Int, val y: Int) : InputMessage()
    data class TriggerEvent(val type: String = "trigger", val trigger: String, val value: Int) : InputMessage()
    data class Heartbeat(val type: String = "heartbeat") : InputMessage()
    data class Reset(val type: String = "reset") : InputMessage()
}
