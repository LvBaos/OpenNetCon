package com.lvbao.opennetcon.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class Tool(
    val icon: ImageVector,
    val title: String,
    val desc: String,
    val onClick: () -> Unit
)

@Composable
fun ToolsScreen(pad: PaddingValues, onScan: () -> Unit, push: (Route) -> Unit) {
    val tools = listOf(
        Tool(Icons.Filled.Search, "Quét thiết bị mạng", "Tìm mọi thiết bị đang kết nối cùng Wi-Fi.") { onScan() },
        Tool(Icons.Filled.Lock, "Kiểm tra bảo mật mạng", "Kiểm tra mã hoá Wi-Fi, UPnP, NAT-PMP và cổng quản trị của router.") { push(Route.Security) },
        Tool(Icons.Filled.Videocam, "Tìm camera ẩn", "Phát hiện thiết bị có dấu hiệu là camera trong mạng hiện hành.") { push(Route.Camera) },
        Tool(Icons.Filled.Speed, "Kiểm tra tốc độ", "Đo tốc độ tải xuống, tải lên, độ trễ và jitter.") { push(Route.Speed) },
        Tool(Icons.Filled.Timeline, "Ping", "Đo thời gian hai chiều tới thiết bị, máy chủ hoặc tên miền.") { push(Route.Ping()) },
        Tool(Icons.Filled.Place, "Công cụ truy vết", "Hiển thị đường đi và độ trễ từng chặng của gói tin.") { push(Route.Trace()) },
        Tool(Icons.Filled.Wifi, "Trình quét Wi-Fi", "Quét điểm truy cập lân cận: cường độ tín hiệu, kênh, chuẩn bảo mật.") { push(Route.Wifi) },
        Tool(Icons.Filled.SettingsEthernet, "Tìm cổng mở", "Quét cổng TCP đang mở của một thiết bị.") { push(Route.Ports()) },
        Tool(Icons.Filled.PowerSettingsNew, "Khởi động máy tính từ xa", "Đánh thức thiết bị đã bật Wake-on-LAN.") { push(Route.Wol()) }
    )
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(pad),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Công cụ", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        items(tools) { t ->
            AppCard(onClick = t.onClick) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(t.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.title, fontWeight = FontWeight.SemiBold)
                        Text(
                            t.desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
