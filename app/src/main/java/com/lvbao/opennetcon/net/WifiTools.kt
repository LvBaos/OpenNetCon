package com.lvbao.opennetcon.net

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import androidx.core.content.ContextCompat

object WifiTools {
    const val OPEN = "Mở"

    fun hasLocation(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    @Suppress("DEPRECATION")
    fun requestScan(ctx: Context) {
        try {
            val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            wm.startScan()
        } catch (e: Exception) {
            // Android giới hạn tần suất quét; dùng kết quả gần nhất.
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    fun results(ctx: Context): List<AccessPoint> {
        if (!hasLocation(ctx)) return emptyList()
        return try {
            val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            wm.scanResults.map { r ->
                AccessPoint(
                    ssid = (r.SSID ?: "").ifEmpty { "(mạng ẩn)" },
                    bssid = (r.BSSID ?: "").uppercase(),
                    rssi = r.level,
                    frequency = r.frequency,
                    channel = channel(r.frequency),
                    security = security(r.capabilities ?: "")
                )
            }.sortedByDescending { it.rssi }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun currentSecurity(ctx: Context, bssid: String): String? {
        if (bssid.isEmpty()) return null
        return results(ctx).firstOrNull { it.bssid.equals(bssid, ignoreCase = true) }?.security
    }

    fun channel(f: Int): Int = when {
        f == 2484 -> 14
        f in 2412..2472 -> (f - 2407) / 5
        f in 5160..5885 -> (f - 5000) / 5
        f in 5955..7115 -> (f - 5950) / 5
        else -> 0
    }

    fun security(cap: String): String = when {
        cap.contains("SAE") || cap.contains("WPA3") -> if (cap.contains("PSK")) "WPA2/WPA3" else "WPA3"
        cap.contains("EAP") -> "Enterprise"
        cap.contains("OWE") -> "OWE (mã hoá, không mật khẩu)"
        cap.contains("WPA2") || cap.contains("RSN") -> "WPA2"
        cap.contains("WPA") -> "WPA"
        cap.contains("WEP") -> "WEP"
        else -> OPEN
    }
}
