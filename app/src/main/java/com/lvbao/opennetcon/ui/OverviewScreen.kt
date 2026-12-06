package com.lvbao.opennetcon.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DeviceUnknown
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lvbao.opennetcon.AppViewModel
import com.lvbao.opennetcon.net.Kind
import com.lvbao.opennetcon.net.LanDevice
import com.lvbao.opennetcon.net.Net
import com.lvbao.opennetcon.net.PublicInfo
import com.lvbao.opennetcon.net.WifiDetails
import com.lvbao.opennetcon.net.WifiTools

fun kindIcon(k: Kind): ImageVector = when (k) {
    Kind.ROUTER -> Icons.Filled.Router
    Kind.SELF -> Icons.Filled.PhoneAndroid
    Kind.IOS -> Icons.Filled.PhoneAndroid
    Kind.CAMERA -> Icons.Filled.Videocam
    Kind.PRINTER -> Icons.Filled.Print
    Kind.PC -> Icons.Filled.Computer
    Kind.IOT -> Icons.Filled.Router
    Kind.UNKNOWN -> Icons.Filled.DeviceUnknown
}

@Composable
fun OverviewScreen(vm: AppViewModel, pad: PaddingValues, onDevice: (String) -> Unit) {
    val ctx = LocalContext.current
    val wifi by vm.wifi.collectAsState()
    val pub by vm.publicInfo.collectAsState()
    val devices by vm.devices.collectAsState()
    val scanning by vm.scanning.collectAsState()
    val progress by vm.progress.collectAsState()

    var hasLoc by remember { mutableStateOf(WifiTools.hasLocation(ctx)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasLoc = granted
        vm.refreshNetwork()
    }
    LaunchedEffect(Unit) { vm.refreshNetwork() }

    val w = wifi
    val canScan = w != null && w.isWifi && Net.isIpv4(w.ip)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(pad),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("OpenNetCon", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        if (!hasLoc) {
            item {
                AppCard {
                    SectionTitle("Cần quyền vị trí")
                    Text(
                        "Android yêu cầu quyền vị trí để đọc tên Wi-Fi (SSID) và quét Wi-Fi xung quanh. " +
                            "OpenNetCon không thu thập hay gửi vị trí của bạn đi đâu cả.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { launcher.launch(Manifest.permission.ACCESS_FINE_LOCATION) }) {
                        Text("Cấp quyền")
                    }
                }
            }
        }
        item { NetworkCard(w) }
        item { InternetCard(pub) { vm.refreshNetwork() } }
        item {
            AppCard {
                SectionTitle("Thiết bị trong mạng")
                Text(
                    when {
                        scanning -> "Đang quét… ${devices.size} thiết bị"
                        devices.isEmpty() -> if (canScan) "Chưa quét. Nhấn để tìm mọi thiết bị trong mạng." else "Hãy kết nối Wi-Fi để quét."
                        else -> "${devices.size} thiết bị"
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (scanning) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { if (scanning) vm.stopScan() else vm.startScan() },
                    enabled = canScan || scanning
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (scanning) "Dừng quét" else if (devices.isEmpty()) "Quét thiết bị" else "Quét lại")
                }
            }
        }
        items(devices, key = { it.ip }) { d -> DeviceRow(d) { onDevice(d.ip) } }
    }
}

@Composable
private fun NetworkCard(w: WifiDetails?) {
    AppCard {
        SectionTitle("Mạng Wi-Fi")
        if (w == null) {
            Text("Đang đọc thông tin mạng…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (!w.isWifi) {
            Text(
                "Chưa kết nối Wi-Fi. Hãy kết nối vào mạng bạn muốn quản lý.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            InfoRow("SSID", w.ssid.ifEmpty { "(cần quyền vị trí)" })
            InfoRow("BSSID", w.bssid)
            InfoRow("Địa chỉ IP", w.ip)
            InfoRow("Cổng (gateway)", w.gateway)
            InfoRow("DNS", w.dns)
            InfoRow("Subnet", w.cidr)
            InfoRow("Netmask", w.netmask)
            InfoRow("Tốc độ liên kết", if (w.linkSpeedMbps > 0) "${w.linkSpeedMbps} Mbps" else "")
            InfoRow("Tín hiệu", if (w.rssi != 0) "${w.rssi} dBm" else "")
            InfoRow("Tần số", if (w.frequencyMhz > 0) "${w.frequencyMhz} MHz" else "")
        }
    }
}

@Composable
private fun InternetCard(p: PublicInfo?, onRefresh: () -> Unit) {
    AppCard {
        SectionTitle("Internet")
        if (p == null) {
            Text("Chưa lấy được thông tin Internet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            InfoRow("Nhà mạng (ISP)", p.isp)
            InfoRow("Địa chỉ công cộng", p.ip)
            InfoRow("Vị trí", listOf(p.city, p.country).filter { it.isNotBlank() }.joinToString(", "))
            InfoRow("Múi giờ", p.timezone)
        }
        Spacer(Modifier.height(4.dp))
        OutlinedButton(onClick = onRefresh) {
            Icon(Icons.Filled.Refresh, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Làm mới")
        }
    }
}

@Composable
private fun DeviceRow(d: LanDevice, onClick: () -> Unit) {
    AppCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(kindIcon(d.kind), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                Text(
                    d.hostname.ifEmpty { d.ip },
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${d.ip} • ${d.kind.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (d.pingMs >= 0) {
                Text("${d.pingMs} ms", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
