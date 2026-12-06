package com.lvbao.opennetcon.net

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

object NetTools {

    fun parseMac(s: String): ByteArray? {
        val parts = s.trim().split(':', '-')
        if (parts.size != 6) return null
        val ok = parts.all { p -> p.length in 1..2 && p.all { c -> c.isDigit() || c.lowercaseChar() in 'a'..'f' } }
        if (!ok) return null
        return ByteArray(6) { parts[it].toInt(16).toByte() }
    }

    /** Gửi Magic Packet (Wake-on-LAN). Phải gọi trên luồng nền. */
    fun sendWol(mac: ByteArray, broadcast: String) {
        val data = ByteArray(6 + 16 * 6)
        for (i in 0 until 6) data[i] = 0xFF.toByte()
        for (i in 0 until 16) System.arraycopy(mac, 0, data, 6 + i * 6, 6)
        DatagramSocket().use { s ->
            s.broadcast = true
            for (addr in listOf(broadcast, "255.255.255.255")) {
                for (port in intArrayOf(9, 7)) {
                    s.send(DatagramPacket(data, data.size, InetAddress.getByName(addr), port))
                }
            }
        }
    }
}
