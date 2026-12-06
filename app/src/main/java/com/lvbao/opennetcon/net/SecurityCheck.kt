package com.lvbao.opennetcon.net

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** Kiểm tra bảo mật cơ bản cho mạng đang kết nối. Chỉ đọc/dò, không tấn công hay thử mật khẩu. */
object SecurityCheck {

    suspend fun run(ctx: Context, w: WifiDetails, deviceCount: Int): List<SecurityItem> = coroutineScope {
        val gw = w.gateway
        val hasGw = Net.isIpv4(gw)

        val ssdpD = async(Dispatchers.IO) { runCatching { Ssdp.discover(2500) }.getOrDefault(emptyList()) }
        val natD = async(Dispatchers.IO) { if (hasGw) NetScanner.natPmp(gw) else false }
        val portsD = async(Dispatchers.IO) {
            if (!hasGw) {
                emptyList<Int>()
            } else {
                listOf(21, 22, 23, 80, 443, 7547, 8080, 8443)
                    .map { p -> async { if (NetScanner.tcpState(gw, p, 800) == 1) p else -1 } }
                    .awaitAll()
                    .filter { it > 0 }
            }
        }

        val items = mutableListOf<SecurityItem>()

        // 1. Chuẩn bảo mật Wi-Fi
        val sec = WifiTools.currentSecurity(ctx, w.bssid)
        items += when {
            sec == null -> SecurityItem(
                Level.INFO, "Chuẩn bảo mật Wi-Fi",
                "Chưa xác định được. Hãy cấp quyền vị trí và bật Vị trí của máy để đọc thông tin này."
            )
            sec == WifiTools.OPEN -> SecurityItem(
                Level.BAD, "Mạng Wi-Fi không có mật khẩu",
                "Dữ liệu gửi không dây có thể bị người khác nhìn thấy. Hãy đặt WPA2/WPA3 trong router."
            )
            sec == "WEP" || sec == "WPA" -> SecurityItem(
                Level.WARN, "Chuẩn mã hoá cũ: $sec",
                "Chuẩn này dễ bị bẻ khoá. Nên đổi sang WPA2 hoặc WPA3."
            )
            else -> SecurityItem(Level.OK, "Wi-Fi dùng $sec", "Chuẩn mã hoá phù hợp cho mạng gia đình.")
        }

        // 2. UPnP
        val ssdp = ssdpD.await()
        val routerUpnp = ssdp.any { it.ip == gw }
        items += if (routerUpnp) {
            SecurityItem(
                Level.WARN, "UPnP đang bật trên router",
                "Ứng dụng trong mạng có thể tự mở cổng ra Internet. Nếu không cần thiết, hãy tắt UPnP trong router."
            )
        } else {
            SecurityItem(Level.OK, "Router không phản hồi UPnP", "Không thấy dấu hiệu UPnP/SSDP từ router.")
        }

        // 3. NAT-PMP
        items += if (natD.await()) {
            SecurityItem(
                Level.WARN, "NAT-PMP đang bật",
                "Router cho phép thiết bị trong mạng tự yêu cầu mở cổng. Hãy tắt nếu không dùng."
            )
        } else {
            SecurityItem(Level.OK, "NAT-PMP không phản hồi", "Router không trả lời giao thức NAT-PMP.")
        }

        // 4. Cổng dịch vụ của router
        val open = portsD.await()
        if (open.isEmpty()) {
            items += SecurityItem(Level.INFO, "Không đọc được cổng của router", "Router không mở cổng nào trong danh sách dò.")
        } else {
            if (23 in open) items += SecurityItem(Level.BAD, "Router mở Telnet (23)", "Telnet không mã hoá và hay bị lợi dụng. Hãy tắt Telnet.")
            if (21 in open) items += SecurityItem(Level.WARN, "Router mở FTP (21)", "FTP gửi mật khẩu dạng chữ thường. Hãy tắt nếu không dùng.")
            if (7547 in open) items += SecurityItem(Level.WARN, "Router mở cổng TR-069 (7547)", "Đây là cổng quản trị từ xa của nhà mạng. Đảm bảo nó không mở ra Internet.")
            if (80 in open && 443 !in open) items += SecurityItem(Level.INFO, "Trang quản trị router chỉ có HTTP", "Mật khẩu quản trị đi qua mạng không mã hoá. Hãy dùng HTTPS nếu router hỗ trợ.")
            val ports = open.joinToString(", ") { "$it (${NetScanner.serviceName(it)})" }
            items += SecurityItem(Level.INFO, "Cổng router đang mở", ports)
        }

        // 5. Thiết bị trong mạng
        if (deviceCount > 0) {
            items += SecurityItem(
                Level.INFO, "$deviceCount thiết bị trong mạng",
                "Hãy xem lại danh sách và kiểm tra các thiết bị bạn không nhận ra."
            )
        }
        items
    }
}
