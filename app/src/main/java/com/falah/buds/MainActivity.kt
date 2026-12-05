package com.falah.buds

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Bg = Color(0xFFEDEDEF)
val Ink = Color(0xFF111111)
val Grey = Color(0xFF8E8E93)
val Red = Color(0xFFE5252A)
val Mono = FontFamily.Monospace

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= 31) add(Manifest.permission.BLUETOOTH_CONNECT)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (perms.isNotEmpty())
            registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }.launch(perms.toTypedArray())
        setContent { MaterialTheme(colorScheme = lightColorScheme(primary = Red)) { App() } }
    }
}

@Composable fun M(t: String, s: Int = 14, c: Color = Ink, w: FontWeight = FontWeight.Normal, m: Modifier = Modifier) =
    Text(t, modifier = m, color = c, fontSize = s.sp, fontFamily = Mono, fontWeight = w)

@Composable fun Card2(m: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        m.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(16.dp),
        content = content
    )
}

@Composable fun Page(title: String, back: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            M("←", 24, m = Modifier.clickable { back() }.padding(end = 16.dp))
            M(title, 20, w = FontWeight.Medium)
        }
        Spacer(Modifier.height(16.dp))
        content()
    }
}

@Composable fun SwitchRow(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { M(title, 14); M(sub, 11, Grey) }
        Switch(on, onChange, colors = SwitchDefaults.colors(checkedTrackColor = Red, checkedThumbColor = Color.White))
    }
}

@Composable fun Chip(t: String, sel: Boolean, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(20.dp)).background(if (sel) Ink else Color.White)
        .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp)) {
        M(t, 12, if (sel) Color.White else Ink)
    }
}

@Composable fun App() {
    val st by EarbudsRepo.state.collectAsState()
    var screen by remember { mutableStateOf("home") }
    BackHandler(screen != "home") { screen = "home" }
    val back = { screen = "home" }
    Box(Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding()) {
        when (screen) {
            "home" -> Home(st) { screen = it }
            "eq" -> EqScreen(st, back)
            "buttons" -> ButtonsScreen(st, back)
            "camera" -> CameraScreen(st, back)
            "findbuds" -> FindBudsScreen(st, back)
            "findphone" -> FindPhoneScreen(back)
            "devices" -> DevicesScreen(st, back)
            "protocol" -> ProtocolScreen(st, back)
            "calib" -> CalibScreen(st, back)
        }
    }
}

@Composable fun Bud(flip: Boolean) {
    Canvas(Modifier.size(width = 90.dp, height = 130.dp)) {
        val line = Color(0xFFB4B4BA); val sw = Stroke(2.5f)
        val hc = Offset(size.width / 2, 34.dp.toPx())
        val dx = if (flip) 14.dp.toPx() else -14.dp.toPx()
        drawRoundRect(Color.White, Offset(hc.x + dx - 9.dp.toPx(), hc.y), Size(18.dp.toPx(), 86.dp.toPx()), CornerRadius(9.dp.toPx()))
        drawRoundRect(line, Offset(hc.x + dx - 9.dp.toPx(), hc.y), Size(18.dp.toPx(), 86.dp.toPx()), CornerRadius(9.dp.toPx()), style = sw)
        drawCircle(Color.White, 30.dp.toPx(), hc)
        drawCircle(line, 30.dp.toPx(), hc, style = sw)
        drawCircle(line, 18.dp.toPx(), hc, style = sw)
        drawCircle(Red, 4.dp.toPx(), Offset(hc.x, hc.y - 22.dp.toPx()))
    }
}

@Composable fun BudCol(label: String, p: Int, flip: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Bud(flip)
        M(label, 11, Grey)
        M(if (p < 0) "--" else "$p%", 17, w = FontWeight.Medium)
        Spacer(Modifier.height(4.dp))
        Box(Modifier.width(48.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFFD5D5D9))) {
            if (p > 0) Box(Modifier.fillMaxWidth(p.coerceAtMost(100) / 100f).fillMaxHeight().background(if (p <= 20) Red else Ink))
        }
    }
}

@Composable fun Tile(title: String, sub: String, on: Boolean, m: Modifier, onClick: () -> Unit) {
    Column(m.height(92.dp).clip(RoundedCornerShape(24.dp)).background(Color.White).clickable(onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            M(title, 13, w = FontWeight.Medium, m = Modifier.weight(1f))
            Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(if (on) Red else Color(0xFFD5D5D9)))
        }
        M(sub, 12, Grey)
    }
}

@Composable fun NavRow(title: String, sub: String, onClick: () -> Unit) {
    Card2(Modifier.padding(bottom = 8.dp), onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { M(title, 14); M(sub, 11, Grey) }
            M("›", 20, Grey)
        }
    }
}

@Composable fun Home(st: State, go: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Column(Modifier.fillMaxWidth().padding(top = 14.dp).clickable { go("devices") }, horizontalAlignment = Alignment.CenterHorizontally) {
            M(st.name.lowercase(), 18, w = FontWeight.Medium)
            M(if (st.connecting) "connecting…" else if (st.connected) "● connected" else "○ tap to connect", 11,
                if (st.connected) Color(0xFF2E9E3E) else Grey)
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            st.saved.forEach { d ->
                Chip("${d.brand.label} · ${d.name}".take(24), d.addr == st.address && st.brand != Brand.DEMO) { EarbudsRepo.switchTo(d.addr) }
            }
            Chip(if (st.saved.isEmpty()) "+ add headset" else "+", false) { go("devices") }
        }
        if (st.msg.isNotEmpty()) M(st.msg, 11, Red, m = Modifier.padding(horizontal = 20.dp))

        Box(Modifier.fillMaxWidth().height(250.dp)) {
            Canvas(Modifier.matchParentSize()) {
                val step = 16.dp.toPx()
                var y = step / 2
                while (y < size.height) {
                    var x = step / 2
                    while (x < size.width) { drawCircle(Color(0xFFD6D6DB), 1.3.dp.toPx(), Offset(x, y)); x += step }
                    y += step
                }
            }
            Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(40.dp)) {
                BudCol("L", st.left, false); BudCol("R", st.right, true)
            }
        }
        Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
            Row(Modifier.clip(RoundedCornerShape(20.dp)).background(Color.White).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(RoundedCornerShape(4.dp)).background(if (st.case >= 0) Color(0xFF2ECC40) else Color(0xFFBBBBBB)))
                Spacer(Modifier.width(8.dp))
                M("CASE  ${if (st.case < 0) "--" else "${st.case}%"}", 12, w = FontWeight.Medium)
            }
        }

        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).background(Color(0xFFF8F8F9)).padding(16.dp)) {
            Card2 {
                M("NOISE CONTROL", 11, Grey)
                M(st.noise.label, 18, w = FontWeight.Medium, m = Modifier.padding(vertical = 6.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color(0xFFE4E4E7)).padding(4.dp)) {
                    st.brand.modes.forEach { n ->
                        val sel = st.noise == n
                        Box(Modifier.weight(1f).height(44.dp)
                            .then(if (sel) Modifier.shadow(2.dp, RoundedCornerShape(24.dp)).background(Color.White, RoundedCornerShape(24.dp)) else Modifier)
                            .clip(RoundedCornerShape(24.dp)).clickable { EarbudsRepo.setNoise(n) },
                            contentAlignment = Alignment.Center) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (sel) { Box(Modifier.size(6.dp).clip(RoundedCornerShape(3.dp)).background(Red)); Spacer(Modifier.width(6.dp)) }
                                M(n.short.uppercase(), 11, if (sel) Ink else Grey, FontWeight.Medium)
                            }
                        }
                    }
                }
                M("Mode not switching? Calibrate →", 11, Red, m = Modifier.padding(top = 10.dp).clickable { go("calib") })
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Tile("Volume enhancer", if (st.ven) "On" else "Off", st.ven, Modifier.weight(1f)) { EarbudsRepo.setFlag("ven", !st.ven) }
                Tile("Spatial audio", if (st.spatial) "On" else "Off", st.spatial, Modifier.weight(1f)) { EarbudsRepo.setFlag("spatial", !st.spatial) }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Tile("EQ mode", st.eq, false, Modifier.weight(1f)) { go("eq") }
                Tile("Game mode", if (st.game) "Low latency" else "Off", st.game, Modifier.weight(1f)) { EarbudsRepo.setFlag("game", !st.game) }
            }
            Spacer(Modifier.height(20.dp))
            M("OTHER", 11, Grey, m = Modifier.padding(bottom = 8.dp, start = 4.dp))
            NavRow("Button settings", "Double tap · triple tap · long press") { go("buttons") }
            NavRow("Camera settings", "Shutter & camera shortcuts") { go("camera") }
            NavRow("Find my earbuds", "Ring left or right bud") { go("findbuds") }
            NavRow("Find my phone", "Ring this phone from your earbuds") { go("findphone") }
            NavRow("Headsets", "Add or switch realme / boAt") { go("devices") }
            NavRow("Protocol & debug", "Commands, battery rule, packet log") { go("protocol") }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable fun EqScreen(st: State, back: () -> Unit) = Page("EQ mode", back) {
    Card2 {
        EQ_PRESETS.forEach { e ->
            Row(Modifier.fillMaxWidth().clickable { EarbudsRepo.setEq(e) }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                M(e, 14, m = Modifier.weight(1f))
                if (st.eq == e) M("●", 14, Red)
            }
        }
    }
}

@Composable fun ButtonsScreen(st: State, back: () -> Unit) = Page("Button settings", back) {
    listOf("L" to "Left earbud", "R" to "Right earbud").forEach { (side, label) ->
        M(label.uppercase(), 11, Grey, m = Modifier.padding(bottom = 8.dp, start = 4.dp))
        Card2 {
            GESTURES.forEach { (g, gl) ->
                var open by remember { mutableStateOf(false) }
                Row(Modifier.fillMaxWidth().clickable { open = true }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    M(gl, 14, m = Modifier.weight(1f))
                    Box {
                        M(EarbudsRepo.btn(st, side, g).label, 13, Red)
                        DropdownMenu(open, { open = false }) {
                            BtnAction.values().forEach { a ->
                                DropdownMenuItem(text = { Text(a.label) }, onClick = { EarbudsRepo.setButton(side, g, a); open = false })
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable fun CameraScreen(st: State, back: () -> Unit) = Page("Camera settings", back) {
    val ctx = LocalContext.current
    Card2 {
        SwitchRow("Shutter with earbud tap", "Take a photo with a tap on your earbud", st.camShutter) { EarbudsRepo.setFlag("camShutter", it) }
        SwitchRow("Open camera with gesture", "Launch the camera from your earbuds", st.camOpen) { EarbudsRepo.setFlag("camOpen", it) }
    }
    Spacer(Modifier.height(12.dp))
    Button({ ctx.startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
        colors = ButtonDefaults.buttonColors(containerColor = Ink)) { M("Open camera", 13, Color.White) }
}

@Composable fun FindBudsScreen(st: State, back: () -> Unit) = Page("Find my earbuds", back) {
    Card2 {
        M("Take the earbuds out of your ears first. A loud tone will play.", 12, Grey)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button({ EarbudsRepo.ring("L") }, colors = ButtonDefaults.buttonColors(containerColor = Ink)) { M("Ring left", 13, Color.White) }
            Button({ EarbudsRepo.ring("R") }, colors = ButtonDefaults.buttonColors(containerColor = Ink)) { M("Ring right", 13, Color.White) }
        }
        if (st.ringing.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            M("Ringing ${if (st.ringing == "L") "left" else "right"} earbud…", 12, Red)
            Button({ EarbudsRepo.stopRing() }, colors = ButtonDefaults.buttonColors(containerColor = Red)) { M("Stop", 13, Color.White) }
        }
    }
}

@Composable fun FindPhoneScreen(back: () -> Unit) = Page("Find my phone", back) {
    val ctx = LocalContext.current
    val on by FindPhone.active.collectAsState()
    Card2 {
        M("When your earbuds send the Find-my-phone gesture (set it in Protocol → rx_find_phone), this phone rings at full volume even on silent.", 12, Grey)
        Spacer(Modifier.height(12.dp))
        Button({ if (on) FindPhone.stop(ctx) else FindPhone.start(ctx) },
            colors = ButtonDefaults.buttonColors(containerColor = if (on) Red else Ink)) {
            M(if (on) "Stop ringing" else "Test: ring this phone", 13, Color.White)
        }
    }
}

@SuppressLint("MissingPermission")
@Composable fun DevicesScreen(st: State, back: () -> Unit) {
    var brand by remember { mutableStateOf(Brand.REALME) }
    val bonded = try { BluetoothAdapter.getDefaultAdapter()?.bondedDevices?.toList() ?: emptyList() } catch (e: Exception) { emptyList() }
    Page("Headsets", back) {
        if (st.saved.isNotEmpty()) {
            M("MY HEADSETS — TAP TO SWITCH", 11, Grey, m = Modifier.padding(start = 4.dp, bottom = 8.dp))
            st.saved.forEach { d ->
                Card2(Modifier.padding(bottom = 8.dp), { EarbudsRepo.switchTo(d.addr); back() }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { M(d.name, 14); M(d.brand.label, 11, Grey) }
                        if (d.addr == st.address && st.brand != Brand.DEMO) M("●", 14, Red)
                        M("✕", 16, Grey, m = Modifier.clickable { EarbudsRepo.removeSaved(d.addr) }.padding(start = 14.dp))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        M("ADD A HEADSET", 11, Grey, m = Modifier.padding(start = 4.dp, bottom = 4.dp))
        M("Brand is detected from the device name. Use these only if it isn't.", 11, Grey, m = Modifier.padding(start = 4.dp, bottom = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Brand.values().filter { it != Brand.DEMO }.forEach { b -> Chip(b.label, brand == b) { brand = b } }
        }
        Spacer(Modifier.height(12.dp))
        if (bonded.isEmpty()) M("No paired devices. Pair your earbuds in Android Bluetooth settings first (and allow Nearby devices permission).", 12, Grey)
        bonded.forEach { d ->
            val nm = d.name ?: d.address
            val g = guessBrand(nm)
            val use = g ?: brand
            Card2(Modifier.padding(bottom = 8.dp), { EarbudsRepo.select(d.address, nm, use); back() }) {
                M(nm, 14)
                M("${d.address} · ${use.label}${if (g != null) " (auto)" else ""}", 11, Grey)
            }
        }
        Spacer(Modifier.height(12.dp))
        NavRow("Use demo earbuds", "Try every control without hardware") { EarbudsRepo.useDemo(); back() }
    }
}

@Composable fun CalibScreen(st: State, back: () -> Unit) = Page("Calibrate noise modes", back) {
    var last by remember { mutableStateOf(-1) }
    M("Tap a value, listen to your earbuds, then save it for the mode you heard. Do it once per mode.", 12, Grey)
    Spacer(Modifier.height(12.dp))
    Card2 {
        M("TRY VALUE", 11, Grey)
        Spacer(Modifier.height(6.dp))
        (0..7).chunked(4).forEach { row ->
            Row(Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { v -> Chip("0x0$v", last == v) { last = v; EarbudsRepo.tryNoiseValue(v) } }
            }
        }
    }
    if (last >= 0) {
        Spacer(Modifier.height(10.dp))
        Card2 {
            M("Tried 0x0$last — what did the earbuds do?", 12)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(Noise.ANC to "ANC", Noise.TRANSPARENCY to "Transp.", Noise.OFF to "Off").forEach { (n, l) ->
                    Button({ EarbudsRepo.saveNoiseValue(n, last) }, Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Ink)) { M("Save $l", 11, Color.White) }
                }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Button({ EarbudsRepo.resetNoise() }, colors = ButtonDefaults.buttonColors(containerColor = Color.White)) { M("Reset to defaults", 12) }
    Spacer(Modifier.height(10.dp))
    if (st.msg.isNotEmpty()) M(st.msg, 11, Red)
    M("LOG", 11, Grey, m = Modifier.padding(top = 8.dp))
    Card2 { st.log.take(8).forEach { M(it, 10) }; if (st.log.isEmpty()) M("—", 10, Grey) }
}

@Composable fun ProtocolScreen(st: State, back: () -> Unit) = Page("Protocol & debug", back) {
    M("Profile: ${st.brand.label}", 13, Red)
    Spacer(Modifier.height(6.dp))
    M("realme starts with guessed OPPO-protocol values (unverified on T300). Enter each command as hex; init_1/init_2 are sent after connecting. Blank = default/unmapped. 'btn' accepts {S} side, {G} gesture, {A} action tokens. " +
        "bat_rule looks like  AA:5,6,7  (frame header : left,right,case byte positions). rx_find_phone = hex the buds send for Find-my-phone.", 11, Grey)
    Spacer(Modifier.height(12.dp))
    COMMAND_KEYS.forEach { k ->
        var v by remember(k, st.brand) { mutableStateOf(EarbudsRepo.cmd(k)) }
        OutlinedTextField(v, { v = it; EarbudsRepo.setCmd(k, it) }, Modifier.fillMaxWidth().padding(bottom = 6.dp),
            label = { Text(k) }, singleLine = true, textStyle = androidx.compose.ui.text.TextStyle(fontFamily = Mono, fontSize = 13.sp))
    }
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button({ EarbudsRepo.connectNow() }, colors = ButtonDefaults.buttonColors(containerColor = Ink)) { M("Reconnect", 13, Color.White) }
        Button({ EarbudsRepo.listUuids() }, colors = ButtonDefaults.buttonColors(containerColor = Ink)) { M("Read UUIDs", 13, Color.White) }
    }
    Spacer(Modifier.height(12.dp))
    M("PACKET LOG (newest first)", 11, Grey)
    Card2 { st.log.forEach { M(it, 10) } ; if (st.log.isEmpty()) M("—", 10, Grey) }
}
