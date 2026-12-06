package com.lvbao.opennetcon.net

object Net {
    private val ipv4 = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")

    fun isIpv4(s: String): Boolean = ipv4.matches(s) && s.split(".").all { it.toInt() in 0..255 }

    fun ipToInt(ip: String): Int {
        val p = ip.split(".").map { it.toInt() }
        return (p[0] shl 24) or (p[1] shl 16) or (p[2] shl 8) or p[3]
    }

    fun intToIp(v: Int): String =
        "${(v ushr 24) and 255}.${(v ushr 16) and 255}.${(v ushr 8) and 255}.${v and 255}"

    fun maskInt(prefix: Int): Int = if (prefix <= 0) 0 else -1 shl (32 - prefix.coerceAtMost(32))

    fun prefixToMask(prefix: Int): String = intToIp(maskInt(prefix))

    fun networkAddress(ip: String, prefix: Int): String = intToIp(ipToInt(ip) and maskInt(prefix))

    fun broadcast(ip: String, prefix: Int): String = intToIp(ipToInt(ip) or maskInt(prefix).inv())

    /** Danh sách host trong subnet. Subnet lớn hơn /22 sẽ được thu về /24 quanh IP của máy. */
    fun hosts(ip: String, prefix: Int): List<String> {
        val p = if (prefix in 22..30) prefix else 24
        val network = ipToInt(ip) and maskInt(p)
        val count = (1 shl (32 - p)) - 2
        return (1..count).map { intToIp(network + it) }
    }

    fun sortKey(ip: String): Long =
        if (isIpv4(ip)) ipToInt(ip).toLong() and 0xFFFFFFFFL else Long.MAX_VALUE
}
