package com.lvbao.opennetcon.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.net.ConnectException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.Collections
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

object NetScanner {

    /** Cổng dò cho từng thiết bị khi quét mạng (phục vụ nhận diện loại thiết bị, camera...). */
    val SCAN_PORTS = intArrayOf(
        21, 22, 23, 53, 80, 139, 443, 445, 554, 631, 3389, 5555, 7547,
        8000, 8080, 8443, 8554, 9100, 34567, 37777, 62078
    )
    private val LIVE_PORTS = intArrayOf(80, 443, 445, 22, 62078, 8080)

    val COMMON_PORTS = intArrayOf(
        20, 21, 22, 23, 25, 53, 67, 80, 110, 111, 123, 135, 139, 143, 161, 389, 443, 445, 465,
        514, 515, 548, 554, 587, 631, 993, 995, 1080, 1433, 1723, 1883, 1900, 2049, 3000, 3306,
        3389, 5000, 5001, 5353, 5432, 5555, 5900, 6379, 7547, 8000, 8008, 8009, 8080, 8081, 8443,
        8554, 8888, 9000, 9100, 9200, 27017, 34567, 37777, 49152, 62078
    )

    private val SERVICES = mapOf(
        20 to "FTP data", 21 to "FTP", 22 to "SSH", 23 to "Telnet", 25 to "SMTP", 53 to "DNS",
        67 to "DHCP", 80 to "HTTP", 110 to "POP3", 111 to "RPC", 123 to "NTP", 135 to "MS RPC",
        139 to "NetBIOS", 143 to "IMAP", 161 to "SNMP", 389 to "LDAP", 443 to "HTTPS", 445 to "SMB",
        465 to "SMTPS", 514 to "Syslog", 515 to "LPD", 548 to "AFP", 554 to "RTSP", 587 to "SMTP",
        631 to "IPP", 993 to "IMAPS", 995 to "POP3S", 1080 to "SOCKS", 1433 to "SQL Server",
        1723 to "PPTP", 1883 to "MQTT", 1900 to "UPnP", 2049 to "NFS", 3000 to "Dev server",
        3306 to "MySQL", 3389 to "RDP", 5000 to "UPnP / Synology", 5001 to "Synology HTTPS",
        5353 to "mDNS", 5432 to "PostgreSQL", 5555 to "ADB", 5900 to "VNC", 6379 to "Redis",
        7547 to "TR-069", 8000 to "HTTP (alt)", 8008 to "Chromecast", 8009 to "Chromecast",
        8080 to "HTTP proxy/alt", 8081 to "HTTP (alt)", 8443 to "HTTPS (alt)", 8554 to "RTSP (alt)",
        8888 to "HTTP (alt)", 9000 to "HTTP (alt)", 9100 to "Máy in (JetDirect)", 9200 to "Elasticsearch",
        27017 to "MongoDB", 34567 to "DVR/NVR", 37777 to "Dahua DVR", 49152 to "UPnP",
        62078 to "iOS lockdown"
    )

    fun serviceName(port: Int): String = SERVICES[port] ?: "Không rõ"

    private val netSem = Semaphore(150)

    // ---------------------------------------------------------------- TCP

    /** 1 = cổng mở, 0 = host phản hồi nhưng cổng đóng (refused), -1 = không phản hồi. */
    suspend fun tcpState(host: String, port: Int, timeoutMs: Int): Int =
        netSem.withPermit { withContext(Dispatchers.IO) { tcpBlocking(host, port, timeoutMs) } }

    private fun tcpBlocking(host: String, port: Int, timeoutMs: Int): Int {
        return try {
            Socket().use { it.connect(InetSocketAddress(host, port), timeoutMs) }
            1
        } catch (e: SocketTimeoutException) {
            -1
        } catch (e: ConnectException) {
            if ((e.message ?: "").contains("refused", ignoreCase = true)) 0 else -1
        } catch (e: Exception) {
            -1
        }
    }

    // ---------------------------------------------------------------- Quét thiết bị

    suspend fun scanNetwork(
        hosts: List<String>,
        selfIp: String,
        gateway: String,
        onProgress: (Float) -> Unit,
        onDevice: (LanDevice) -> Unit
    ): List<LanDevice> = coroutineScope {
        val total = hosts.size.coerceAtLeast(1)
        val done = AtomicInteger(0)
        val hostSem = Semaphore(64)
        val found = Collections.synchronizedList(mutableListOf<LanDevice>())
        val ssdpJob = async(Dispatchers.IO) {
            runCatching { Ssdp.discover(2500) }.getOrDefault(emptyList())
        }

        hosts.map { ip ->
            launch(Dispatchers.IO) {
                try {
                    hostSem.withPermit {
                        val d = probeHost(ip, selfIp, gateway)
                        if (d != null) {
                            found.add(d)
                            onDevice(d)
                        }
                    }
                } finally {
                    onProgress(done.incrementAndGet().toFloat() / total)
                }
            }
        }.joinAll()

        val arp = readArp()
        val ssdp = ssdpJob.await()
        val upnpByIp = ssdp.filter { it.server.isNotBlank() }.associate { it.ip to it.server }
        val hostSet = hosts.toHashSet()
        val result = found.toMutableList()
        for (ip in ssdp.map { it.ip }.distinct()) {
            if (ip in hostSet && result.none { it.ip == ip }) {
                result.add(LanDevice(ip = ip, isSelf = ip == selfIp, isGateway = ip == gateway))
            }
        }
        result
            .map { it.copy(mac = arp[it.ip] ?: "", upnp = upnpByIp[it.ip] ?: "") }
            .sortedBy { Net.sortKey(it.ip) }
    }

    private suspend fun probeHost(ip: String, selfIp: String, gateway: String): LanDevice? {
        val isSelf = ip == selfIp
        var alive = isSelf
        var ms = -1

        if (!alive) {
            val t0 = System.nanoTime()
            val reach = try {
                InetAddress.getByName(ip).isReachable(500)
            } catch (e: Exception) {
                false
            }
            if (reach) {
                alive = true
                ms = ((System.nanoTime() - t0) / 1_000_000).toInt()
            }
        }
        if (!alive) {
            for (p in LIVE_PORTS) {
                val t0 = System.nanoTime()
                if (tcpState(ip, p, 300) >= 0) {
                    alive = true
                    ms = ((System.nanoTime() - t0) / 1_000_000).toInt()
                    break
                }
            }
        }
        if (!alive) return null

        val open = coroutineScope {
            SCAN_PORTS.map { p -> async(Dispatchers.IO) { if (tcpState(ip, p, 350) == 1) p else -1 } }
                .awaitAll()
                .filter { it > 0 }
        }
        val host = withContext(Dispatchers.IO) { reverseDns(ip) }
        return LanDevice(
            ip = ip,
            hostname = host,
            openPorts = open.sorted(),
            pingMs = ms,
            isSelf = isSelf,
            isGateway = ip == gateway
        )
    }

    private val dnsPool = Executors.newCachedThreadPool { r -> Thread(r).apply { isDaemon = true } }

    private fun reverseDns(ip: String): String {
        val f = dnsPool.submit(Callable { InetAddress.getByName(ip).canonicalHostName })
        return try {
            val n = f.get(1500, TimeUnit.MILLISECONDS)
            if (n == ip) "" else n
        } catch (e: Exception) {
            f.cancel(true)
            ""
        }
    }

    /** Bảng ARP. Android 10+ thường chặn đọc /proc/net/arp nên có thể trống. */
    private fun readArp(): Map<String, String> = try {
        File("/proc/net/arp").readLines().drop(1).mapNotNull { line ->
            val p = line.trim().split(Regex("\\s+"))
            if (p.size >= 4 && p[3] != "00:00:00:00:00:00" && p[3].contains(":")) p[0] to p[3].uppercase() else null
        }.toMap()
    } catch (e: Exception) {
        emptyMap()
    }

    // ---------------------------------------------------------------- Quét cổng

    suspend fun scanPorts(
        host: String,
        ports: List<Int>,
        timeoutMs: Int,
        onOpen: (Int) -> Unit,
        onProgress: (Float) -> Unit
    ) = coroutineScope {
        val done = AtomicInteger(0)
        val total = ports.size.coerceAtLeast(1)
        ports.map { p ->
            launch(Dispatchers.IO) {
                val st = tcpState(host, p, timeoutMs)
                val d = done.incrementAndGet()
                withContext(Dispatchers.Main) {
                    if (st == 1) onOpen(p)
                    onProgress(d.toFloat() / total)
                }
            }
        }.joinAll()
    }

    // ---------------------------------------------------------------- Ping / Traceroute

    private val rxReply = Regex("""bytes from ([^\s:]+).*?time[=<]\s*([0-9.]+)""")
    private val rxFrom = Regex("""[Ff]rom ([0-9.]+)""")

    /** Ping 1 gói bằng lệnh hệ thống. ttl > 0 dùng cho traceroute. Phải gọi trên luồng nền. */
    fun pingOnce(host: String, ttl: Int = 0, waitSec: Int = 2): PingReply {
        return try {
            val cmd = mutableListOf("/system/bin/ping", "-c", "1", "-W", waitSec.toString())
            if (ttl > 0) {
                cmd.add("-t")
                cmd.add(ttl.toString())
            }
            cmd.add(host)
            val proc = ProcessBuilder(cmd).redirectErrorStream(true).start()
            val out = proc.inputStream.bufferedReader().readText()
            proc.waitFor()
            parsePing(out)
        } catch (e: Exception) {
            fallbackPing(host)
        }
    }

    private fun parsePing(out: String): PingReply {
        val m = rxReply.find(out)
        if (m != null) return PingReply(true, m.groupValues[1], m.groupValues[2].toDouble(), "")
        val inter = out.lineSequence().firstOrNull { !it.contains("bytes from") && rxFrom.containsMatchIn(it) }
        if (inter != null) {
            val ip = rxFrom.find(inter)!!.groupValues[1]
            return PingReply(false, ip, -1.0, inter.trim())
        }
        val first = out.lineSequence().firstOrNull { it.isNotBlank() }?.trim() ?: "timeout"
        return PingReply(false, "", -1.0, first)
    }

    private fun fallbackPing(host: String): PingReply {
        return try {
            val t0 = System.nanoTime()
            val ok = InetAddress.getByName(host).isReachable(2000)
            val ms = (System.nanoTime() - t0) / 1e6
            PingReply(ok, host, if (ok) ms else -1.0, "")
        } catch (e: Exception) {
            PingReply(false, "", -1.0, e.message ?: "error")
        }
    }

    suspend fun traceroute(host: String, maxHops: Int = 30, onHop: (Hop) -> Unit) {
        var stars = 0
        for (ttl in 1..maxHops) {
            currentCoroutineContext().ensureActive()
            val r = withContext(Dispatchers.IO) { pingOnce(host, ttl, 1) }
            if (r.ok) {
                onHop(Hop(ttl, r.from, r.ms, true))
                return
            }
            if (r.from.isBlank()) {
                stars++
                onHop(Hop(ttl, "*", -1.0, false))
                if (stars >= 6) return
            } else {
                stars = 0
                // Đo RTT tới hop bằng ping thường (ICMP time-exceeded không cho RTT).
                val rtt = withContext(Dispatchers.IO) { pingOnce(r.from, 0, 1) }
                onHop(Hop(ttl, r.from, if (rtt.ok) rtt.ms else -1.0, false))
            }
        }
    }

    // ---------------------------------------------------------------- NAT-PMP

    /** Router có trả lời NAT-PMP (UDP 5351) không? */
    fun natPmp(gateway: String): Boolean {
        return try {
            DatagramSocket().use { s ->
                s.soTimeout = 1500
                val req = byteArrayOf(0, 0)
                s.send(DatagramPacket(req, req.size, InetAddress.getByName(gateway), 5351))
                val buf = ByteArray(16)
                val p = DatagramPacket(buf, buf.size)
                s.receive(p)
                p.length >= 8 && buf[1] == 128.toByte()
            }
        } catch (e: Exception) {
            false
        }
    }
}

/** Tìm thiết bị UPnP/SSDP trong mạng. */
object Ssdp {
    fun discover(timeoutMs: Int): List<SsdpHit> {
        val out = mutableListOf<SsdpHit>()
        DatagramSocket().use { s ->
            s.soTimeout = 400
            val group = InetAddress.getByName("239.255.255.250")
            for (st in listOf("ssdp:all", "urn:schemas-upnp-org:device:InternetGatewayDevice:1")) {
                val msg = ("M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\n" +
                    "MAN: \"ssdp:discover\"\r\nMX: 1\r\nST: $st\r\n\r\n").toByteArray()
                try {
                    s.send(DatagramPacket(msg, msg.size, group, 1900))
                } catch (e: Exception) {
                    // bỏ qua
                }
            }
            val end = System.currentTimeMillis() + timeoutMs
            val buf = ByteArray(4096)
            while (System.currentTimeMillis() < end) {
                try {
                    val p = DatagramPacket(buf, buf.size)
                    s.receive(p)
                    val text = String(p.data, 0, p.length)
                    val ip = p.address?.hostAddress
                    if (ip != null) out.add(SsdpHit(ip, header(text, "SERVER"), header(text, "ST")))
                } catch (e: SocketTimeoutException) {
                    // tiếp tục chờ
                }
            }
        }
        return out
    }

    private fun header(text: String, name: String): String =
        text.lineSequence()
            .firstOrNull { it.startsWith("$name:", ignoreCase = true) }
            ?.substringAfter(":")?.trim() ?: ""
}
