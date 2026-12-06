package com.lvbao.opennetcon.ui

import android.Manifest
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lvbao.opennetcon.AppViewModel
import com.lvbao.opennetcon.net.AccessPoint
import com.lvbao.opennetcon.net.LanDevice
import com.lvbao.opennetcon.net.Level
import com.lvbao.opennetcon.net.Net
import com.lvbao.opennetcon.net.NetScanner
import com.lvbao.opennetcon.net.NetTools
import com.lvbao.opennetcon.net.SecurityCheck
import com.lvbao.opennetcon.net.SecurityItem
import com.lvbao.opennetcon.net.SpeedTest
import com.lvbao.opennetcon.net.WifiTools
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ------------------------------------------------------------------ Chi tiết thiết bị

@Composable
fun DeviceScreen(vm: AppViewModel, ip: String, onBack: () -> Unit, push: (Route) -> Unit) {
    val devices by vm.devices.collectAsState()
    val d = devices.firstOrNull { it.ip == ip } ?: LanDevice(ip = ip)
    ToolScaffold(title = d.hostname.ifEmpty { d.ip }, onBack = onBack) {
        AppCard {
            InfoRow("Loại", d.kind.label)
            InfoRow("Địa chỉ IP", d.ip)
            InfoRow("Địa chỉ MAC", d.mac.ifEmpty { "Không khả dụng (Android giới hạn)" })
            InfoRow("Tên máy", d.hostname)
            InfoRow("UPnP", d.upnp)
            InfoRow("Độ trễ", if (d.pingMs >= 0) "${d.pingMs} ms" else "")
        }
        AppCard {
            SectionTitle("Cổng đang mở")
            Spacer(Modifier.height(4.dp))
            if (d.openPorts.isEmpty()) {
                Text("Không thấy cổng phổ biến nào đang mở.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                d.openPorts.forEach { InfoRow("$it", NetScanner.serviceName(it)) }
            }
        }
        SectionTitle("Quản lý thiết bị này")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton(Icons.Filled.Timeline, "Ping", Modifier.weight(1f)) { push(Route.Ping(d.ip)) }
            ActionButton(Icons.Filled.Place, "Truy vết", Modifier.weight(1f)) { push(Route.Trace(d.ip)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton(Icons.Filled.SettingsEthernet, "Cổng mở", Modifier.weight(1f)) { push(Route.Ports(d.ip)) }
            ActionButton(Icons.Filled.PowerSettingsNew, "Wake-on-LAN", Modifier.weight(1f)) { push(Route.Wol(d.mac)) }
        }
    }
}

// ------------------------------------------------------------------ Ping

@Composable
fun PingScreen(vm: AppViewModel, initialHost: String, onBack: () -> Unit) {
    val wifi by vm.wifi.collectAsState()
    var host by remember { mutableStateOf(initialHost.ifEmpty { wifi?.gateway.orEmpty() }.ifEmpty { "1.1.1.1" }) }
    val lines = remember { mutableStateListOf<String>() }
    var running by remember { mutableStateOf(false) }
    var sent by remember { mutableIntStateOf(0) }
    var recv by remember { mutableIntStateOf(0) }
    var sum by remember { mutableDoubleStateOf(0.0) }
    var minMs by remember { mutableDoubleStateOf(0.0) }
    var maxMs by remember { mutableDoubleStateOf(0.0) }
    var job by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    ToolScaffold("Ping", onBack) {
        HostField(value = host, onChange = { host = it })
        Button(
            enabled = host.isNotBlank(),
            onClick = {
                if (running) {
                    job?.cancel()
                } else {
                    lines.clear(); sent = 0; recv = 0; sum = 0.0; minMs = 0.0; maxMs = 0.0
                    running = true
                    val target = host.trim()
                    job = scope.launch {
                        try {
                            var seq = 0
                            while (isActive) {
                                seq++
                                val r = withContext(Dispatchers.IO) { NetScanner.pingOnce(target, 0, 2) }
                                sent++
                                if (r.ok) {
                                    recv++
                                    sum += r.ms
                                    if (recv == 1 || r.ms < minMs) minMs = r.ms
                                    if (r.ms > maxMs) maxMs = r.ms
                                    lines.add("#$seq  ${r.from}  ${"%.1f".format(r.ms)} ms")
                                } else {
                                    lines.add("#$seq  hết thời gian chờ")
                                }
                                if (lines.size > 200) lines.removeAt(0)
                                delay(1000)
                            }
                        } finally {
                            running = false
                        }
                    }
                }
            }
        ) { Text(if (running) "Dừng" else "Bắt đầu ping") }

        val loss = if (sent == 0) 0 else 100 * (sent - recv) / sent
        Text(
            "Gửi $sent • Nhận $recv • Mất $loss%" +
                if (recv > 0) " • min/avg/max ${"%.1f".format(minMs)}/${"%.1f".format(sum / recv)}/${"%.1f".format(maxMs)} ms" else "",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutputBox(lines.joinToString("\n"))
    }
}

// ------------------------------------------------------------------ Traceroute

@Composable
fun TraceScreen(vm: AppViewModel, initialHost: String, onBack: () -> Unit) {
    var host by remember { mutableStateOf(initialHost.ifEmpty { "1.1.1.1" }) }
    val lines = remember { mutableStateListOf<String>() }
    var running by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    ToolScaffold("Trình truy vết", onBack) {
        Text(
            "Hiển thị từng chặng mà gói tin đi qua để tới đích. RTT của mỗi chặng được đo bằng ping riêng tới chặng đó.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        HostField(value = host, onChange = { host = it })
        Button(
            enabled = host.isNotBlank(),
            onClick = {
                if (running) {
                    job?.cancel()
                } else {
                    lines.clear()
                    running = true
                    val target = host.trim()
                    job = scope.launch {
                        try {
                            NetScanner.traceroute(target) { h ->
                                val rtt = if (h.ms >= 0) "${"%.1f".format(h.ms)} ms" else "–"
                                lines.add(String.format("%2d  %-16s %s%s", h.ttl, h.ip, rtt, if (h.reached) "  (đích)" else ""))
                            }
                            lines.add("Hoàn tất.")
                        } finally {
                            running = false
                        }
                    }
                }
            }
        ) { Text(if (running) "Dừng" else "Bắt đầu truy vết") }
        if (running) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        OutputBox(lines.joinToString("\n"))
    }
}

// ------------------------------------------------------------------ Quét cổng

@Composable
fun PortsScreen(vm: AppViewModel, initialHost: String, onBack: () -> Unit) {
    val wifi by vm.wifi.collectAsState()
    var host by remember { mutableStateOf(initialHost.ifEmpty { wifi?.gateway.orEmpty() }) }
    var from by remember { mutableStateOf("1") }
    var to by remember { mutableStateOf("1024") }
    val open = remember { mutableStateListOf<Int>() }
    var progress by remember { mutableFloatStateOf(0f) }
    var running by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    fun start(ports: List<Int>) {
        if (host.isBlank() || ports.isEmpty()) return
        open.clear()
        progress = 0f
        running = true
        val target = host.trim()
        job = scope.launch {
            try {
                NetScanner.scanPorts(target, ports, 800, onOpen = { open.add(it) }, onProgress = { progress = it })
            } finally {
                running = false
            }
        }
    }

    ToolScaffold("Tìm cổng mở", onBack) {
        Text(
            "Chỉ quét thiết bị trong mạng của bạn hoặc thiết bị bạn được phép kiểm tra.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        HostField(value = host, onChange = { host = it })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = from, onValueChange = { from = it.filter(Char::isDigit).take(5) },
                label = { Text("Từ cổng") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = to, onValueChange = { to = it.filter(Char::isDigit).take(5) },
                label = { Text("Đến cổng") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }
        if (running) {
            Button(onClick = { job?.cancel() }) { Text("Dừng") }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val a = (from.toIntOrNull() ?: 1).coerceIn(1, 65535)
                    val b = (to.toIntOrNull() ?: a).coerceIn(a, 65535)
                    start((a..b).toList())
                }) { Text("Quét phạm vi") }
                OutlinedButton(onClick = { start(NetScanner.COMMON_PORTS.toList()) }) { Text("Cổng phổ biến") }
            }
        }
        if (running || progress > 0f) {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        }
        AppCard {
            SectionTitle("Cổng mở: ${open.size}")
            Spacer(Modifier.height(4.dp))
            open.sorted().forEach { InfoRow("$it", NetScanner.serviceName(it)) }
            if (open.isEmpty() && !running && progress >= 1f) {
                Text("Không tìm thấy cổng nào mở.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ------------------------------------------------------------------ Wake-on-LAN

@Composable
fun WolScreen(vm: AppViewModel, initialMac: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val wifi by vm.wifi.collectAsState()
    val prefs = remember { ctx.getSharedPreferences("opennetcon", Context.MODE_PRIVATE) }
    var mac by remember { mutableStateOf(initialMac.ifEmpty { prefs.getString("wol_mac", "") ?: "" }) }
    var status by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    ToolScaffold("Khởi động máy tính từ xa", onBack) {
        Text(
            "Gửi gói Magic Packet (Wake-on-LAN) để đánh thức máy tính trong mạng. " +
                "Máy đích phải bật Wake-on-LAN trong BIOS/hệ điều hành.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = mac, onValueChange = { mac = it },
            label = { Text("Địa chỉ MAC (AA:BB:CC:DD:EE:FF)") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = {
            val bytes = NetTools.parseMac(mac)
            if (bytes == null) {
                status = "Địa chỉ MAC không hợp lệ."
            } else {
                prefs.edit().putString("wol_mac", mac.trim()).apply()
                val w = wifi
                val bcast = if (w != null && Net.isIpv4(w.ip)) Net.broadcast(w.ip, w.prefix) else "255.255.255.255"
                scope.launch {
                    status = try {
                        withContext(Dispatchers.IO) { NetTools.sendWol(bytes, bcast) }
                        "Đã gửi Magic Packet tới ${mac.trim()}."
                    } catch (e: Exception) {
                        "Lỗi: ${e.message}"
                    }
                }
            }
        }) { Text("Gửi gói đánh thức") }
        if (status.isNotEmpty()) Text(status)
    }
}

// ------------------------------------------------------------------ Trình quét Wi-Fi

@Composable
fun WifiScreen(vm: AppViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val wifi by vm.wifi.collectAsState()
    var hasLoc by remember { mutableStateOf(WifiTools.hasLocation(ctx)) }
    var aps by remember { mutableStateOf<List<AccessPoint>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasLoc = it }

    fun refresh() {
        scope.launch {
            busy = true
            WifiTools.requestScan(ctx)
            aps = WifiTools.results(ctx)
            delay(3000)
            aps = WifiTools.results(ctx)
            busy = false
        }
    }
    LaunchedEffect(hasLoc) { if (hasLoc) refresh() }

    ToolScaffold("Trình quét Wi-Fi", onBack) {
        Text(
            "Quét các điểm truy cập ở lân cận để xem cường độ tín hiệu, kênh và chuẩn bảo mật.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!hasLoc) {
            Button(onClick = { launcher.launch(Manifest.permission.ACCESS_FINE_LOCATION) }) { Text("Cấp quyền vị trí") }
        } else {
            Button(onClick = { refresh() }, enabled = !busy) { Text(if (busy) "Đang quét…" else "Quét lại") }
            if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            if (aps.isEmpty() && !busy) {
                Text(
                    "Chưa có kết quả. Hãy bật Vị trí (Location) của máy và Wi-Fi. Android giới hạn số lần quét mỗi phút.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val current = wifi?.bssid.orEmpty()
            aps.forEach { ap ->
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(ap.ssid, fontWeight = FontWeight.SemiBold)
                            Text(
                                ap.bssid, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text("${ap.rssi} dBm", fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(4.dp))
                    val connected = if (current.isNotEmpty() && ap.bssid.equals(current, true)) " • đang kết nối" else ""
                    Text(
                        "Kênh ${ap.channel} • ${ap.band} • ${ap.security}$connected",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Kiểm tra tốc độ

@Composable
fun SpeedScreen(onBack: () -> Unit) {
    var status by remember { mutableStateOf("Sẵn sàng") }
    var running by remember { mutableStateOf(false) }
    var ping by remember { mutableDoubleStateOf(-1.0) }
    var jitter by remember { mutableDoubleStateOf(-1.0) }
    var down by remember { mutableDoubleStateOf(-1.0) }
    var up by remember { mutableDoubleStateOf(-1.0) }
    var live by remember { mutableDoubleStateOf(0.0) }
    var job by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    ToolScaffold("Kiểm tra tốc độ", onBack) {
        AppCard {
            Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                if (running) "${"%.1f".format(live)} Mbps" else "—",
                style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold
            )
            if (running) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Metric("Tải xuống", down, "Mbps", Modifier.weight(1f))
            Metric("Tải lên", up, "Mbps", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Metric("Độ trễ", ping, "ms", Modifier.weight(1f))
            Metric("Jitter", jitter, "ms", Modifier.weight(1f))
        }
        Button(onClick = {
            if (running) {
                job?.cancel()
            } else {
                job = scope.launch {
                    running = true
                    ping = -1.0; jitter = -1.0; down = -1.0; up = -1.0; live = 0.0
                    try {
                        status = "Đang đo độ trễ…"
                        val (p, j) = SpeedTest.latency()
                        ping = p; jitter = j
                        status = "Đang đo tải xuống…"
                        down = SpeedTest.download(8000) { live = it }
                        status = "Đang đo tải lên…"
                        up = SpeedTest.upload(8000) { live = it }
                        status = "Hoàn tất"
                    } catch (e: CancellationException) {
                        status = "Đã dừng"
                        throw e
                    } catch (e: Exception) {
                        status = "Lỗi: ${e.message}"
                    } finally {
                        running = false
                    }
                }
            }
        }) { Text(if (running) "Dừng" else "Bắt đầu đo") }
        Text(
            "Dùng máy chủ công khai của Cloudflare. Kết quả phụ thuộc vào cả đường truyền tới máy chủ, không chỉ Wi-Fi của bạn.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun Metric(label: String, value: Double, unit: String, modifier: Modifier) {
    AppCard(modifier = modifier) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Text(
            if (value < 0) "—" else "%.1f".format(value),
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold
        )
        Text(unit, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ------------------------------------------------------------------ Kiểm tra bảo mật

private fun levelColor(l: Level): Color = when (l) {
    Level.OK -> Color(0xFF34D399)
    Level.INFO -> Color(0xFF60A5FA)
    Level.WARN -> Color(0xFFFBBF24)
    Level.BAD -> Color(0xFFF87171)
}

@Composable
fun SecurityScreen(vm: AppViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val wifi by vm.wifi.collectAsState()
    val devices by vm.devices.collectAsState()
    var items by remember { mutableStateOf<List<SecurityItem>>(emptyList()) }
    var running by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    ToolScaffold("Kiểm tra bảo mật mạng", onBack) {
        Text(
            "Kiểm tra chuẩn mã hoá Wi-Fi, UPnP, NAT-PMP và các cổng quản trị của router. " +
                "Công cụ chỉ dò thông tin cơ bản, không thử mật khẩu hay tấn công.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(
            enabled = !running && wifi?.isWifi == true,
            onClick = {
                val w = wifi
                if (w != null) {
                    scope.launch {
                        running = true
                        items = try {
                            SecurityCheck.run(ctx, w, devices.size)
                        } finally {
                            running = false
                        }
                    }
                }
            }
        ) { Text(if (running) "Đang kiểm tra…" else "Chạy kiểm tra") }
        if (running) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        if (wifi?.isWifi != true) {
            Text("Hãy kết nối Wi-Fi trước.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items.forEach { item ->
            AppCard {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        when (item.level) {
                            Level.OK -> Icons.Filled.CheckCircle
                            Level.INFO -> Icons.Filled.Info
                            Level.WARN -> Icons.Filled.Warning
                            Level.BAD -> Icons.Filled.Error
                        },
                        contentDescription = null, tint = levelColor(item.level), modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.title, fontWeight = FontWeight.SemiBold)
                        Text(
                            item.detail, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Tìm camera ẩn

@Composable
fun CameraScreen(vm: AppViewModel, onBack: () -> Unit) {
    val devices by vm.devices.collectAsState()
    val scanning by vm.scanning.collectAsState()
    val progress by vm.progress.collectAsState()
    val wifi by vm.wifi.collectAsState()

    ToolScaffold("Tìm camera ẩn", onBack) {
        Text(
            "Quét mạng Wi-Fi hiện tại để tìm thiết bị có dấu hiệu là camera hoặc đầu ghi: cổng RTSP, " +
                "cổng DVR/NVR, hoặc tên máy gợi ý camera.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(
            onClick = { vm.startScan() },
            enabled = !scanning && wifi?.isWifi == true
        ) { Text(if (scanning) "Đang quét…" else "Quét camera trong mạng") }
        if (scanning) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())

        val suspects = devices.filter { it.cameraReasons.isNotEmpty() }
        if (!scanning && devices.isNotEmpty()) {
            if (suspects.isEmpty()) {
                AppCard {
                    Text("Không thấy thiết bị nào có dấu hiệu là camera trong ${devices.size} thiết bị.")
                }
            } else {
                SectionTitle("Thiết bị nghi là camera: ${suspects.size}")
                suspects.forEach { d ->
                    AppCard {
                        Text(d.hostname.ifEmpty { d.ip }, fontWeight = FontWeight.SemiBold)
                        Text(d.ip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        d.cameraReasons.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }
        AppCard {
            SectionTitle("Lưu ý")
            Spacer(Modifier.height(4.dp))
            Text(
                "Đây chỉ là phát hiện theo dấu hiệu, có thể sót hoặc nhầm. Camera không nối vào Wi-Fi " +
                    "(chỉ ghi vào thẻ nhớ) sẽ không xuất hiện ở đây. Hãy kiểm tra thêm bằng mắt: ống kính nhỏ, " +
                    "đèn hồng ngoại, vật lạ cắm điện ở góc phòng.",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
