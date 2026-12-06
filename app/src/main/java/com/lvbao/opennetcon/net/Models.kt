package com.lvbao.opennetcon.net

enum class Kind(val label: String) {
    ROUTER("Bộ định tuyến"),
    SELF("Thiết bị này"),
    IOS("iPhone / iPad"),
    CAMERA("Camera / đầu ghi"),
    PRINTER("Máy in"),
    PC("Máy tính / NAS"),
    IOT("Thiết bị mạng"),
    UNKNOWN("Thiết bị")
}

enum class Level { OK, INFO, WARN, BAD }

data class SecurityItem(val level: Level, val title: String, val detail: String)

data class WifiDetails(
    val isWifi: Boolean,
    val ssid: String,
    val bssid: String,
    val ip: String,
    val gateway: String,
    val dns: String,
    val prefix: Int,
    val linkSpeedMbps: Int,
    val rssi: Int,
    val frequencyMhz: Int
) {
    val netmask: String get() = if (Net.isIpv4(ip)) Net.prefixToMask(prefix) else ""
    val cidr: String get() = if (Net.isIpv4(ip)) "${Net.networkAddress(ip, prefix)}/$prefix" else ""
}

data class PublicInfo(
    val ip: String,
    val isp: String,
    val city: String,
    val country: String,
    val timezone: String
)

data class AccessPoint(
    val ssid: String,
    val bssid: String,
    val rssi: Int,
    val frequency: Int,
    val channel: Int,
    val security: String
) {
    val band: String get() = if (frequency < 3000) "2.4 GHz" else if (frequency < 5900) "5 GHz" else "6 GHz"
}

private val CAMERA_NAME = Regex(
    "cam|dvr|nvr|hikvision|dahua|reolink|tapo|ezviz|imou|wyze",
    RegexOption.IGNORE_CASE
)

data class LanDevice(
    val ip: String,
    val hostname: String = "",
    val mac: String = "",
    val openPorts: List<Int> = emptyList(),
    val pingMs: Int = -1,
    val upnp: String = "",
    val isSelf: Boolean = false,
    val isGateway: Boolean = false
) {
    private val nameHint: Boolean
        get() = CAMERA_NAME.containsMatchIn("$hostname $upnp")

    val cameraReasons: List<String>
        get() {
            val r = mutableListOf<String>()
            if (554 in openPorts || 8554 in openPorts) r += "Cổng RTSP đang mở (554/8554), thường dùng để truyền video camera."
            if (37777 in openPorts) r += "Cổng 37777 đang mở, đặc trưng của camera/đầu ghi Dahua."
            if (34567 in openPorts) r += "Cổng 34567 đang mở, thường gặp ở đầu ghi DVR/NVR."
            if (nameHint) r += "Tên máy hoặc dịch vụ UPnP có từ khoá liên quan đến camera."
            return r
        }

    val kind: Kind
        get() = when {
            isSelf -> Kind.SELF
            isGateway -> Kind.ROUTER
            62078 in openPorts -> Kind.IOS
            cameraReasons.isNotEmpty() -> Kind.CAMERA
            9100 in openPorts || 631 in openPorts -> Kind.PRINTER
            445 in openPorts || 139 in openPorts || 3389 in openPorts || 22 in openPorts -> Kind.PC
            openPorts.isNotEmpty() -> Kind.IOT
            else -> Kind.UNKNOWN
        }
}

data class PingReply(val ok: Boolean, val from: String, val ms: Double, val note: String)

data class Hop(val ttl: Int, val ip: String, val ms: Double, val reached: Boolean)

data class SsdpHit(val ip: String, val server: String, val st: String)
