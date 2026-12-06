package com.lvbao.opennetcon.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private data class OssLib(val name: String, val owner: String, val license: String, val url: String)

private const val APACHE = "https://www.apache.org/licenses/LICENSE-2.0"

private val LIBS = listOf(
    OssLib("Kotlin", "JetBrains", "Apache-2.0", "https://github.com/JetBrains/kotlin"),
    OssLib("Kotlin Coroutines", "JetBrains", "Apache-2.0", "https://github.com/Kotlin/kotlinx.coroutines"),
    OssLib("Jetpack Compose (UI, Foundation, Runtime)", "Google / AndroidX", "Apache-2.0", "https://developer.android.com/jetpack/compose"),
    OssLib("Material 3 for Compose", "Google / AndroidX", "Apache-2.0", "https://developer.android.com/jetpack/androidx/releases/compose-material3"),
    OssLib("Material Icons Extended", "Google / AndroidX", "Apache-2.0", "https://github.com/google/material-design-icons"),
    OssLib("AndroidX Activity Compose", "Google / AndroidX", "Apache-2.0", "https://developer.android.com/jetpack/androidx/releases/activity"),
    OssLib("AndroidX Core KTX", "Google / AndroidX", "Apache-2.0", "https://developer.android.com/kotlin/ktx"),
    OssLib("AndroidX Lifecycle (Runtime, ViewModel)", "Google / AndroidX", "Apache-2.0", "https://developer.android.com/jetpack/androidx/releases/lifecycle")
)

@Composable
fun AboutScreen(pad: PaddingValues) {
    val ctx = LocalContext.current
    val uri = LocalUriHandler.current
    @Suppress("DEPRECATION")
    val version = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
    } catch (e: Exception) {
        ""
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(pad),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(8.dp))
                OpenNetLogo(logoSize = 112.dp)
                Spacer(Modifier.height(12.dp))
                Text("OpenNetCon", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Phiên bản $version",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "com.lvbao.opennetcon",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "Công cụ quản trị và kiểm tra mạng mã nguồn mở. Mọi tính năng đều miễn phí, " +
                        "không quảng cáo, không paywall, không theo dõi.",
                    textAlign = TextAlign.Center
                )
            }
        }
        item {
            AppCard {
                SectionTitle("Tác giả")
                Spacer(Modifier.height(4.dp))
                Text("Created & developed by @LvBaos", fontWeight = FontWeight.SemiBold)
            }
        }
        item {
            AppCard {
                SectionTitle("Thư viện mã nguồn mở")
                Spacer(Modifier.height(4.dp))
                Text(
                    "OpenNetCon được xây dựng trên các dự án mã nguồn mở sau. Cảm ơn các tác giả.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(LIBS) { lib ->
            AppCard(onClick = { uri.openUri(lib.url) }) {
                Text(lib.name, fontWeight = FontWeight.SemiBold)
                Text(
                    "${lib.owner} • ${lib.license}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            TextButton(onClick = { uri.openUri(APACHE) }) { Text("Xem giấy phép Apache License 2.0") }
        }
        item {
            AppCard {
                SectionTitle("Dịch vụ bên thứ ba")
                Spacer(Modifier.height(4.dp))
                Text(
                    "• Kiểm tra tốc độ dùng máy chủ công khai của Cloudflare (speed.cloudflare.com).\n" +
                        "• IP công cộng và nhà mạng được tra cứu qua ipwho.is.\n" +
                        "Chỉ hai dịch vụ này được gọi, và chỉ khi bạn mở màn hình hoặc nhấn nút tương ứng.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        item {
            AppCard {
                SectionTitle("Sử dụng có trách nhiệm")
                Spacer(Modifier.height(4.dp))
                Text(
                    "Chỉ quét và kiểm tra mạng của bạn hoặc mạng bạn được phép. " +
                        "Địa chỉ MAC có thể không hiển thị trên Android 10 trở lên do hệ điều hành hạn chế.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
