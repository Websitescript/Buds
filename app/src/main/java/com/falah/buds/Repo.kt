package com.falah.buds

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class Saved(val addr: String, val name: String, val brand: Brand)

data class State(
    val brand: Brand = Brand.DEMO,
    val address: String = "",
    val name: String = "Wireless Earphones",
    val saved: List<Saved> = emptyList(),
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

fun guessBrand(name: String): Brand? {
    val s = name.lowercase()
    return when {
        "realme" in s || "buds t" in s || "buds air" in s || "buds q" in s -> Brand.REALME
        "boat" in s || "airdopes" in s || "rockerz" in s || "nirvana" in s || "immortal" in s -> Brand.BOAT
        else -> null
    }
}

object EarbudsRepo {
    private lateinit var ctx: Context
    val state = MutableStateFlow(State())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var link: RfcommLink? = null
    private val p get() = ctx.getSharedPreferences("buds", Context.MODE_PRIVATE)
    private const val NOISE_BASE = "AA0A000004044003000101"   // + 1 byte mode value

    fun init(c: Context) {
        ctx = c.applicationContext
        val brand = runCatching { Brand.valueOf(p.getString("brand", "DEMO")!!) }.getOrDefault(Brand.DEMO)
        val btn = (p.getString("buttons", "") ?: "").split(";").filter { it.contains("=") }
            .associate { it.substringBefore("=") to it.substringAfter("=") }
        val saved = (p.getString("saved", "") ?: "").split(";").mapNotNull {
            val a = it.split("|")
            val b = if (a.size == 3) runCatching { Brand.valueOf(a[2]) }.getOrNull() else null
            if (b == null) null else Saved(a[0], a[1], b)
        }
        val addr = p.getString("addr", "") ?: ""
        val base = State(brand = brand, address = addr, name = p.getString("name", "Wireless Earphones") ?: "Wireless Earphones",
            buttons = btn, saved = saved)
        state.value = loadDev(addr, base)
        if (brand == Brand.DEMO) demoOn()
    }

    private fun loadDev(addr: String, s: State): State {
        val a = (p.getString("st.$addr", "") ?: "").split("|")
        if (a.size < 7) return s.copy(noise = Noise.OFF, ven = false, spatial = false, game = false, camShutter = false, camOpen = false, eq = "Balanced")
        return s.copy(noise = runCatching { Noise.valueOf(a[0]) }.getOrDefault(Noise.OFF),
            ven = a[1] == "true", spatial = a[2] == "true", game = a[3] == "true",
            camShutter = a[4] == "true", camOpen = a[5] == "true", eq = a[6])
    }

    private fun save() {
        val s = state.value
        p.edit().putString("brand", s.brand.name).putString("addr", s.address).putString("name", s.name)
            .putString("buttons", s.buttons.entries.joinToString(";") { "${it.key}=${it.value}" })
            .putString("saved", s.saved.joinToString(";") { "${it.addr}|${it.name.replace(Regex("[|;]"), " ")}|${it.brand.name}" })
            .putString("st.${s.address}", listOf(s.noise.name, s.ven, s.spatial, s.game, s.camShutter, s.camOpen, s.eq).joinToString("|"))
            .apply()
    }

    private fun upd(f: (State) -> State) { state.update(f); save(); Widgets.refresh(ctx) }
    private fun log(line: String) = state.update { it.copy(log = (listOf(line) + it.log).take(60)) }
    private fun note(m: String) { state.update { it.copy(msg = m) }; log("! $m") }

    // ---- command table ----
    fun cmd(k: String): String {
        val v = p.getString("cmd.${state.value.brand.name}.$k", "") ?: ""
        return if (v.isNotBlank()) v else (DEFAULTS[state.value.brand]?.get(k) ?: "")
    }
    fun setCmd(k: String, v: String) { p.edit().putString("cmd.${state.value.brand.name}.$k", v).apply() }

    private fun sendHex(label: String, h: String): Boolean {
        val b = parseHex(h)
        if (b == null) { note("Bad hex for '$label'"); return false }
        val ok = link?.send(b) ?: false
        if (ok) { log("TX $label ${b.hex()}"); state.update { it.copy(msg = "") } } else note("Couldn't send — not connected")
        return ok
    }

    private fun send(key: String, tokens: Map<String, String> = emptyMap()): Boolean {
        if (state.value.brand == Brand.DEMO) return true
        var h = cmd(key)
        if (h.isBlank()) { note("'$key' isn't mapped yet — open Protocol"); return false }
        tokens.forEach { (k, v) -> h = h.replace("{$k}", v) }
        return sendHex(key, h)
    }

    // ---- connection ----
    @SuppressLint("MissingPermission")
    private suspend fun pickUuid(dev: BluetoothDevice): UUID {
        val manual = p.getString("cmd.${state.value.brand.name}.uuid", "") ?: ""
        if (manual.isNotBlank()) { val u = runCatching { UUID.fromString(manual.trim()) }.getOrNull(); if (u != null) return u }
        var have = runCatching { dev.uuids?.map { it.uuid } }.getOrNull() ?: emptyList()
        if (have.isEmpty()) {
            runCatching { dev.fetchUuidsWithSdp() }
            delay(2500)
            have = runCatching { dev.uuids?.map { it.uuid } }.getOrNull() ?: emptyList()
        }
        val def = DEFAULTS[state.value.brand]?.get("uuid")?.let { runCatching { UUID.fromString(it) }.getOrNull() }
        if (def != null && (have.isEmpty() || def in have)) return def
        return have.firstOrNull { !it.toString().endsWith("-0000-1000-8000-00805f9b34fb") } ?: UUID.fromString(SPP)
    }

    suspend fun ensureConnected(): Boolean {
        val s = state.value
        if (s.brand == Brand.DEMO) return true
        if (link?.isConnected == true) return true
        if (s.address.isBlank()) { note("No headset selected — open Headsets"); return false }
        upd { it.copy(connecting = true) }
        val dev = try { BluetoothAdapter.getDefaultAdapter()?.getRemoteDevice(s.address) } catch (e: Exception) { null }
        if (dev == null) { upd { it.copy(connecting = false) }; note("Bluetooth unavailable"); return false }
        val uuid = pickUuid(dev)
        log("UUID $uuid")
        val l = RfcommLink(dev, uuid, ::onRx) { upd { it.copy(connected = false) } }
        val ok = l.connect()
        link = if (ok) l else null
        upd { it.copy(connecting = false, connected = ok) }
        if (ok) {
            state.update { it.copy(msg = "") }
            for (k in listOf("init_1", "init_2")) { if (cmd(k).isNotBlank()) { send(k); delay(1500) } }
        } else note("Couldn't connect (earbuds in use by another app/phone?)")
        return ok
    }

    fun connectNow() { scope.launch { ensureConnected() } }

    // ---- multiple headsets ----
    fun select(address: String, name: String, brand: Brand) {
        link?.close(); link = null
        val entry = Saved(address, name, brand)
        upd {
            loadDev(address, it.copy(brand = brand, address = address, name = name, connected = false,
                left = -1, right = -1, case = -1, msg = "", saved = it.saved.filter { s -> s.addr != address } + entry))
        }
        connectNow()
    }

    fun switchTo(addr: String) {
        state.value.saved.firstOrNull { it.addr == addr }?.let { select(it.addr, it.name, it.brand) }
    }

    fun removeSaved(addr: String) {
        val wasActive = state.value.address == addr
        upd { it.copy(saved = it.saved.filter { s -> s.addr != addr }) }
        if (wasActive) useDemo()
    }

    fun useDemo() {
        link?.close(); link = null
        upd { loadDev("", it.copy(brand = Brand.DEMO, address = "", name = "Demo Buds", msg = "")) }
        demoOn()
    }

    private fun demoOn() { upd { it.copy(connected = true, left = 100, right = 96, case = 82, name = "Demo Buds") } }

    // ---- RX ----
    private fun onRx(b: ByteArray) {
        val hex = b.hex()
        log("RX $hex")
        val fp = cmd("rx_find_phone").filter { it.isLetterOrDigit() }.uppercase()
        if (fp.isNotEmpty() && hex.contains(fp)) FindPhone.start(ctx)
        val rule = cmd("bat_rule")
        if (rule.contains(":")) {
            val hdr = rule.substringBefore(":").filter { it.isLetterOrDigit() }.uppercase()
            val idx = rule.substringAfter(":").split(",").mapNotNull { it.trim().toIntOrNull() }
            if (hex.startsWith(hdr) && idx.size == 3 && b.size > idx.max()) {
                fun v(i: Int): Int { val x = b[i].toInt() and 0x7F; return if (x in 0..100) x else -1 }
                upd { it.copy(left = v(idx[0]), right = v(idx[1]), case = v(idx[2])) }
            }
        }
    }

    // ---- noise-mode calibration ----
    fun tryNoiseValue(v: Int) {
        scope.launch { if (ensureConnected() && state.value.brand != Brand.DEMO) sendHex("try 0x%02X".format(v), NOISE_BASE + "%02X".format(v)) }
    }
    fun saveNoiseValue(n: Noise, v: Int) { setCmd("noise_${n.name}", NOISE_BASE + "%02X".format(v)); note("Saved ${n.label} = 0x%02X".format(v)) }
    fun resetNoise() { Noise.values().forEach { setCmd("noise_${it.name}", "") }; note("Noise commands reset to defaults") }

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

    fun setEq(name: String) { scope.launch { if (ensureConnected() && send("eq_$name")) upd { it.copy(eq = name) } } }

    fun btn(s: State, side: String, g: String): BtnAction {
        val d = when (g) { "double" -> BtnAction.PLAY_PAUSE; "triple" -> BtnAction.NEXT; else -> BtnAction.NOISE }
        return runCatching { BtnAction.valueOf(s.buttons["${side}_$g"] ?: d.name) }.getOrDefault(d)
    }

    fun setButton(side: String, g: String, a: BtnAction) {
        scope.launch {
            if (!ensureConnected()) return@launch
            val tok = mapOf("S" to "%02X".format(if (side == "L") 0 else 1),
                "G" to "%02X".format(GESTURES.indexOfFirst { it.first == g }), "A" to "%02X".format(a.ordinal))
            if (send("btn", tok)) upd { it.copy(buttons = it.buttons + ("${side}_$g" to a.name)) }
        }
    }

    fun ring(side: String) { scope.launch { if (ensureConnected() && send("ring_$side")) upd { it.copy(ringing = side) } } }
    fun stopRing() { scope.launch { if (ensureConnected() && send("ring_stop")) upd { it.copy(ringing = "") } } }

    @SuppressLint("MissingPermission")
    fun listUuids() {
        scope.launch {
            val dev = runCatching { BluetoothAdapter.getDefaultAdapter()?.getRemoteDevice(state.value.address) }.getOrNull()
            if (dev == null) { note("Select a headset first"); return@launch }
            runCatching { dev.fetchUuidsWithSdp() }
            delay(3000)
            val u = runCatching { dev.uuids?.map { it.toString() } }.getOrNull() ?: emptyList()
            log("SDP UUIDs (${u.size}):\n" + u.joinToString("\n"))
        }
    }
}
