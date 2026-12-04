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
        }
    }
}

@Composable fun Hero() {
    Canvas(Modifier.fillMaxWidth().height(170.dp)) {
        val w = size.width; val h = size.height
        val line = Color(0xFFBDBDC3)
        fun bud(cx: Float, flip: Float) {
            val c = Offset(cx, h * 0.34f)
            drawCircle(line, 34.dp.toPx(), c, style = Stroke(2.5f))
            drawCircle(line, 21.dp.toPx(), c, style = Stroke(2.5f))
            drawRoundRect(line, Offset(cx - 9.dp.toPx() + flip * 16.dp.toPx(), h * 0.34f),
                Size(18.dp.toPx(), 78.dp.toPx()), CornerRadius(9.dp.toPx()), style = Stroke(2.5f))
            drawCircle(Red, 4.dp.toPx(), c)
        }
        bud(w * 0.32f, -1f); bud(w * 0.68f, 1f)
    }
}

@Composable fun Battery(label: String, p: Int, m: Modifier = Modifier) {
    Column(m, horizontalAlignment = Alignment.CenterHorizontally) {
        M(label, 11, Grey)
        M(if (p < 0) "--" else "$p%", 18, w = FontWeight.Medium)
        Spacer(Modifier.height(4.dp))
        Box(Modifier.width(56.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFFD5D5D9))) {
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Column(Modifier.fillMaxWidth().padding(top = 16.dp).clickable { go("devices") }, horizontalAlignment = Alignment.CenterHorizontally) {
            M(st.name.lowercase(), 20, w = FontWeight.Medium)
            M(if (st.connecting) "connecting…" else if (st.connected) "● connected" else "○ tap to connect", 11,
                if (st.connected) Color(0xFF2E9E3E) else Grey)
        }
        if (st.msg.isNotEmpty()) M(st.msg, 11, Red, m = Modifier.padding(top = 6.dp))
        Hero()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Battery("L", st.left); Battery("CASE", st.case); Battery("R", st.right)
        }
        Spacer(Modifier.height(20.dp))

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
                        M(n.short.uppercase(), 11, if (sel) Ink else Grey, FontWeight.Medium)
                    }
                }
            }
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
        NavRow("Devices", "Pick realme / boAt earbuds") { go("devices") }
        NavRow("Protocol & debug", "Command table, battery rule, packet log") { go("protocol") }
        Spacer(Modifier.height(24.dp))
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
    var brand by remember { mutableStateOf(if (st.brand == Brand.DEMO) Brand.REALME else st.brand) }
    val bonded = try { BluetoothAdapter.getDefaultAdapter()?.bondedDevices?.toList() ?: emptyList() } catch (e: Exception) { emptyList() }
    Page("Devices", back) {
        M("EARPHONE BRAND", 11, Grey, m = Modifier.padding(start = 4.dp, bottom = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Brand.values().filter { it != Brand.DEMO }.forEach { b ->
                Box(Modifier.clip(RoundedCornerShape(20.dp)).background(if (brand == b) Ink else Color.White)
                    .clickable { brand = b }.padding(horizontal = 18.dp, vertical = 10.dp)) {
                    M(b.label, 13, if (brand == b) Color.White else Ink)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        M("PAIRED DEVICES — TAP TO CONNECT", 11, Grey, m = Modifier.padding(start = 4.dp, bottom = 8.dp))
        if (bonded.isEmpty()) M("No paired devices. Pair your earbuds in Android Bluetooth settings, then come back (and allow Nearby devices permission).", 12, Grey)
        bonded.forEach { d ->
            val sel = st.address == d.address && st.brand != Brand.DEMO
            Card2(Modifier.padding(bottom = 8.dp), { EarbudsRepo.select(d.address, d.name ?: d.address, brand); back() }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { M(d.name ?: d.address, 14); M(d.address, 11, Grey) }
                    if (sel) M("●", 14, Red)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        NavRow("Use demo earbuds", "Try every control without hardware") { EarbudsRepo.useDemo(); back() }
    }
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
