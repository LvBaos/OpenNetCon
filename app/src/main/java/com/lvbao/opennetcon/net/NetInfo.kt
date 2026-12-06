package com.lvbao.opennetcon.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.URL

object NetInfo {

    @Suppress("DEPRECATION")
    fun wifi(ctx: Context): WifiDetails {
        val app = ctx.applicationContext
        val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val wm = app.getSystemService(Context.WIFI_SERVICE) as WifiManager

        // Tìm mạng Wi-Fi thật (kể cả khi đang bật VPN).
        val wifiNet = cm.allNetworks.firstOrNull { n ->
            val c = cm.getNetworkCapabilities(n)
            c != null && c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                !c.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        }
        if (wifiNet == null) {
            return WifiDetails(false, "", "", "", "", "", 24, 0, 0, 0)
        }
        val lp = cm.getLinkProperties(wifiNet)
        val v4 = lp?.linkAddresses?.firstOrNull { it.address is Inet4Address }
        val ip = v4?.address?.hostAddress ?: ""
        val prefix = v4?.prefixLength ?: 24
        val gw = lp?.routes
            ?.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
            ?.gateway?.hostAddress ?: ""
        val dns = lp?.dnsServers?.firstOrNull { it is Inet4Address }?.hostAddress ?: ""

        val info = wm.connectionInfo
        val rawSsid = info?.ssid ?: ""
        val ssid = if (rawSsid == WifiManager.UNKNOWN_SSID || rawSsid.isEmpty()) "" else rawSsid.trim('"')
        val rawBssid = info?.bssid ?: ""
        val bssid = if (rawBssid == "02:00:00:00:00:00") "" else rawBssid.uppercase()

        return WifiDetails(
            isWifi = true,
            ssid = ssid,
            bssid = bssid,
            ip = ip,
            gateway = gw,
            dns = dns,
            prefix = prefix,
            linkSpeedMbps = info?.linkSpeed ?: 0,
            rssi = info?.rssi ?: 0,
            frequencyMhz = info?.frequency ?: 0
        )
    }

    /** Tra cứu IP công cộng + nhà mạng qua ipwho.is (miễn phí, không cần khoá). */
    fun publicInfo(): PublicInfo? = try {
        val c = URL("https://ipwho.is/").openConnection() as HttpURLConnection
        c.connectTimeout = 5000
        c.readTimeout = 5000
        val txt = c.inputStream.bufferedReader().use { it.readText() }
        c.disconnect()
        val j = JSONObject(txt)
        if (!j.optBoolean("success", true)) null
        else PublicInfo(
            ip = j.optString("ip"),
            isp = j.optJSONObject("connection")?.optString("isp") ?: "",
            city = j.optString("city"),
            country = j.optString("country"),
            timezone = j.optJSONObject("timezone")?.optString("id") ?: ""
        )
    } catch (e: Exception) {
        null
    }
}
