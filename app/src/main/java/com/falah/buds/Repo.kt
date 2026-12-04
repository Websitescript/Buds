package com.falah.buds

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class State(
    val brand: Brand = Brand.DEMO,
    val address: String = "",
    val name: String = "Wireless Earphones",
    val connected: Boolean = false,
    val connecting: Boolean = false,
    val left: Int = -1, val right: Int = -1, val case: Int = -1,
    val noise: Noise = Noise.OFF,
    val ven: Boolean = false, val spatial: Boolean = false, val game: Boolean = false,
    val camShutter: Boolean = false, val camOpen: Boolean = false,
    val eq: String = "Balanced",
    val buttons: Map<String, String> = emptyMap(),
    val msg: String = "",
    val ringing: String = "",
    val log: List<String> = emptyList()
)

object EarbudsRepo {
    private lateinit var ctx: Context
    val state = MutableStateFlow(State())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var link: RfcommLink? = null
    private val p get() = ctx.getSharedPreferences("buds", Context.MODE_PRIVATE)

    fun init(c: Context) {
        ctx = c.applicationContext
        val brand = runCatching { Brand.valueOf(p.getString("brand", "DEMO")!!) }.getOrDefault(Brand.DEMO)
        val btn = (p.getString("buttons", "") ?: "").split(";").filter { it.contains("=") }
            .associate { it.substringBefore("=") to it.substringAfter("=") }
        state.value = State(
            brand = brand,
            address = p.getString("addr", "") ?: "",
            name = p.getString("name", "Wireless Earphones") ?: "Wireless Earphones",
            noise = runCatching { Noise.valueOf(p.getString("noise", "OFF")!!) }.getOrDefault(Noise.OFF),
            ven = p.getBoolean("ven", false), spatial = p.getBoolean("spatial", false),
            game = p.getBoolean("game", false), camShutter = p.getBoolean("camShutter", false),
            camOpen = p.getBoolean("camOpen", false),
            eq = p.getString("eq", "Balanced") ?: "Balanced", buttons = btn
        )
        if (brand == Brand.DEMO) demoOn()
    }

    private fun save() {
        val s = state.value
        p.edit().putString("brand", s.brand.name).putString("addr", s.address).putString("name", s.name)
            .putString("noise", s.noise.name).putBoolean("ven", s.ven).putBoolean("spatial", s.spatial)
            .putBoolean("game", s.game).putBoolean("camShutter", s.camShutter).putBoolean("camOpen", s.camOpen)
            .putString("eq", s.eq)
            .putString("buttons", s.buttons.entries.joinToString(";") { "${it.key}=${it.value}" })
            .apply()
    }

    private fun upd(f: (State) -> State) {
        state.update(f); save(); Widgets.refresh(ctx)
    }

    private fun log(line: String) = state.update { it.copy(log = (listOf(line) + it.log).take(60)) }
    private fun note(m: String) { state.update { it.copy(msg = m) }; log("! $m") }

    // ---- command table (user-editable in Protocol screen) ----
    fun cmd(k: String): String {
        val v = p.getString("cmd.${state.value.brand.name}.$k", "") ?: ""
        return if (v.isNotBlank()) v else (DEFAULTS[state.value.brand]?.get(k) ?: "")
    }
    fun setCmd(k: String, v: String) { p.edit().putString("cmd.${state.value.brand.name}.$k", v).apply() }

    private fun send(key: String, tokens: Map<String, String> = emptyMap()): Boolean {
        if (state.value.brand == Brand.DEMO) return true
        var h = cmd(key)
        if (h.isBlank()) { note("'$key' isn't mapped yet — open Protocol"); return false }
        tokens.forEach { (k, v) -> h = h.replace("{$k}", v) }
        val b = parseHex(h)
        if (b == null) { note("Bad hex for '$key'"); return false }
        val ok = link?.send(b) ?: false
        if (ok) { log("TX $key ${b.hex()}"); state.update { it.copy(msg = "") } } else note("Couldn't send — not connected")
        return ok
    }

    // ---- connection ----
    suspend fun ensureConnected(): Boolean {
        val s = state.value
        if (s.brand == Brand.DEMO) return true
        if (link?.isConnected == true) return true
        if (s.address.isBlank()) { note("No device selected — open Devices"); return false }
        upd { it.copy(connecting = true) }
        val dev = try { BluetoothAdapter.getDefaultAdapter()?.getRemoteDevice(s.address) } catch (e: Exception) { null }
        if (dev == null) { upd { it.copy(connecting = false) }; note("Bluetooth unavailable"); return false }
        val uuid = runCatching { UUID.fromString(cmd("uuid").trim().ifBlank { SPP }) }.getOrDefault(UUID.fromString(SPP))
        val l = RfcommLink(dev, uuid, ::onRx) { upd { it.copy(connected = false) } }
        val ok = l.connect()
        link = if (ok) l else null
        upd { it.copy(connecting = false, connected = ok) }
        if (ok) {
            state.update { it.copy(msg = "") }
            for (k in listOf("init_1", "init_2")) { if (cmd(k).isNotBlank()) { send(k); delay(1500) } }
        } else note("Couldn't connect (wrong UUID/out of range?)")
        return ok
    }

    fun connectNow() { scope.launch { ensureConnected() } }

    fun select(address: String, name: String, brand: Brand) {
        link?.close(); link = null
        upd { it.copy(brand = brand, address = address, name = name, connected = false, left = -1, right = -1, case = -1, msg = "") }
        connectNow()
    }

    fun useDemo() {
        link?.close(); link = null
        upd { it.copy(brand = Brand.DEMO, address = "", name = "Demo Buds", msg = "") }
        demoOn()
    }

    private fun demoOn() { upd { it.copy(connected = true, left = 100, right = 96, case = 82, name = "Demo Buds") } }

    // ---- RX ----
    private fun onRx(b: ByteArray) {
        val hex = b.hex()
        log("RX $hex")
        val fp = cmd("rx_find_phone").filter { it.isLetterOrDigit() }.uppercase()
        if (fp.isNotEmpty() && hex.contains(fp)) FindPhone.start(ctx)
        val rule = cmd("bat_rule")   // e.g.  "AA:5,6,7"  = frame header : left idx, right idx, case idx
        if (rule.contains(":")) {
            val hdr = rule.substringBefore(":").filter { it.isLetterOrDigit() }.uppercase()
            val idx = rule.substringAfter(":").split(",").mapNotNull { it.trim().toIntOrNull() }
            if (hex.startsWith(hdr) && idx.size == 3 && b.size > idx.max()) {
                fun v(i: Int): Int { val x = b[i].toInt() and 0x7F; return if (x in 0..100) x else -1 }
                upd { it.copy(left = v(idx[0]), right = v(idx[1]), case = v(idx[2])) }
            }
        }
    }

    // ---- actions ----
    fun setNoise(n: Noise, done: () -> Unit = {}) {
        scope.launch {
            if (ensureConnected() && send("noise_${n.name}")) upd { it.copy(noise = n) }
            done()
        }
    }

    fun setFlag(k: String, on: Boolean) {
        scope.launch {
            if (!ensureConnected()) return@launch
            val base = when (k) { "camShutter" -> "cam_shutter"; "camOpen" -> "cam_open"; else -> k }
            if (!send(base + if (on) "_on" else "_off")) return@launch
            upd {
                when (k) {
                    "ven" -> it.copy(ven = on); "spatial" -> it.copy(spatial = on); "game" -> it.copy(game = on)
                    "camShutter" -> it.copy(camShutter = on); else -> it.copy(camOpen = on)
                }
            }
        }
    }

    fun setEq(name: String) {
        scope.launch { if (ensureConnected() && send("eq_$name")) upd { it.copy(eq = name) } }
    }

    fun btn(s: State, side: String, g: String): BtnAction {
        val d = when (g) { "double" -> BtnAction.PLAY_PAUSE; "triple" -> BtnAction.NEXT; else -> BtnAction.NOISE }
        return runCatching { BtnAction.valueOf(s.buttons["${side}_$g"] ?: d.name) }.getOrDefault(d)
    }

    fun setButton(side: String, g: String, a: BtnAction) {
        scope.launch {
            if (!ensureConnected()) return@launch
            val tok = mapOf(
                "S" to "%02X".format(if (side == "L") 0 else 1),
                "G" to "%02X".format(GESTURES.indexOfFirst { it.first == g }),
                "A" to "%02X".format(a.ordinal)
            )
            if (send("btn", tok)) upd { it.copy(buttons = it.buttons + ("${side}_$g" to a.name)) }
        }
    }

    fun ring(side: String) {
        scope.launch { if (ensureConnected() && send("ring_$side")) upd { it.copy(ringing = side) } }
    }

    fun stopRing() {
        scope.launch { if (ensureConnected() && send("ring_stop")) upd { it.copy(ringing = "") } }
    }

    @SuppressLint("MissingPermission")
    fun listUuids() {
        scope.launch {
            val dev = runCatching { BluetoothAdapter.getDefaultAdapter()?.getRemoteDevice(state.value.address) }.getOrNull()
            if (dev == null) { note("Select a device first (Devices)"); return@launch }
            runCatching { dev.fetchUuidsWithSdp() }
            delay(3000)
            val u = runCatching { dev.uuids?.map { it.toString() } }.getOrNull() ?: emptyList()
            log("SDP UUIDs (${u.size}):\n" + u.joinToString("\n"))
        }
    }
}
