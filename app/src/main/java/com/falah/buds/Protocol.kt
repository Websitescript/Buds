package com.falah.buds

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

enum class Noise(val label: String, val short: String) {
    ANC("Noise cancellation", "ANC"),
    ADAPTIVE("Adaptive", "Adaptive"),
    TRANSPARENCY("Transparency", "Transp."),
    OFF("Off", "Off")
}

enum class Brand(val label: String, val modes: List<Noise>) {
    REALME("realme", listOf(Noise.ANC, Noise.OFF, Noise.TRANSPARENCY)),
    BOAT("boAt", listOf(Noise.ANC, Noise.OFF, Noise.TRANSPARENCY)),
    DEMO("Demo", listOf(Noise.ANC, Noise.ADAPTIVE, Noise.TRANSPARENCY, Noise.OFF))
}

enum class BtnAction(val label: String) {
    PLAY_PAUSE("Play / Pause"), NEXT("Next track"), PREV("Previous track"),
    NOISE("Switch noise control"), ASSIST("Voice assistant"), GAME("Game mode"), NONE("None")
}

val EQ_PRESETS = listOf("Balanced", "Clear Bass", "Bold", "Vocals", "Treble Boost", "Bass Boost")
val GESTURES = listOf("double" to "Double tap", "triple" to "Triple tap", "long" to "Long press")
const val SPP = "00001101-0000-1000-8000-00805f9b34fb"

/** Every command key a user can map in the Protocol screen. */
val COMMAND_KEYS: List<String> =
    listOf("uuid") +
    Noise.values().map { "noise_${it.name}" } +
    listOf("ven_on", "ven_off", "spatial_on", "spatial_off", "game_on", "game_off",
        "cam_shutter_on", "cam_shutter_off", "cam_open_on", "cam_open_off",
        "ring_L", "ring_R", "ring_stop", "btn") +
    EQ_PRESETS.map { "eq_$it" } +
    listOf("init_1", "init_2", "bat_rule", "rx_find_phone")

fun parseHex(s: String): ByteArray? {
    val c = s.filter { it.isLetterOrDigit() }
    if (c.isEmpty() || c.length % 2 != 0) return null
    return runCatching { ByteArray(c.length / 2) { c.substring(it * 2, it * 2 + 2).toInt(16).toByte() } }.getOrNull()
}

fun ByteArray.hex(): String = joinToString("") { "%02X".format(it) }

@SuppressLint("MissingPermission")
class RfcommLink(
    private val dev: BluetoothDevice,
    private val uuid: UUID,
    private val onRx: (ByteArray) -> Unit,
    private val onClosed: () -> Unit
) {
    private var sock: BluetoothSocket? = null
    val isConnected: Boolean get() = sock?.isConnected == true

    suspend fun connect(): Boolean = withContext(Dispatchers.IO) {
        try {
            val s = dev.createRfcommSocketToServiceRecord(uuid)
            s.connect()
            sock = s
            val t = Thread {
                try {
                    val buf = ByteArray(1024)
                    val input = s.inputStream
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        onRx(buf.copyOf(n))
                    }
                } catch (e: Exception) { }
                sock = null
                onClosed()
            }
            t.isDaemon = true
            t.start()
            true
        } catch (e: Exception) {
            false
        }
    }

    fun send(b: ByteArray): Boolean = try {
        val o = sock?.outputStream
        if (o == null) false else { o.write(b); o.flush(); true }
    } catch (e: Exception) { false }

    fun close() {
        try { sock?.close() } catch (e: Exception) { }
        sock = null
    }
}

/** Starting guesses from the public OPPO/OnePlus ("OPO") protocol research. Unverified on realme Buds T300. */
val DEFAULTS: Map<Brand, Map<String, String>> = mapOf(
    Brand.REALME to mapOf(
        "uuid" to "00001107-D102-11E1-9B23-00025B00A5A5",
        "init_1" to "AA070000000123000012",
        "init_2" to "AA0C0000008541050000B550A069",
        "noise_ANC" to "AA0A00000404440300010101",
        "noise_TRANSPARENCY" to "AA0A00000404420300010102",
        "noise_OFF" to "AA0A00000404400300010104"
    )
)
