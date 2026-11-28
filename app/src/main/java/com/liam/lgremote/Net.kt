package com.liam.lgremote

import android.content.Context
import android.net.wifi.WifiManager
import android.os.SystemClock
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

/** Finding the TV on the network, and Wake-on-LAN. */
object Net {

    /** Asks the network for LG TVs. [onFound] gets each IP address; both callbacks run on a background thread. */
    fun scan(ctx: Context, onFound: (String) -> Unit, onDone: () -> Unit) {
        Thread {
            val wm = ctx.applicationContext.getSystemService(WifiManager::class.java)
            val lock = wm?.createMulticastLock("lgremote")
            try {
                lock?.setReferenceCounted(false)
                lock?.acquire()
                val found = HashSet<String>()
                DatagramSocket().use { s ->
                    s.soTimeout = 800
                    val msg = ("M-SEARCH * HTTP/1.1\r\n" +
                        "HOST: 239.255.255.250:1900\r\n" +
                        "MAN: \"ssdp:discover\"\r\n" +
                        "MX: 2\r\n" +
                        "ST: urn:lge-com:service:webos-second-screen:1\r\n\r\n").toByteArray()
                    val group = InetAddress.getByName("239.255.255.250")
                    repeat(2) { s.send(DatagramPacket(msg, msg.size, group, 1900)) }
                    val end = SystemClock.elapsedRealtime() + 4000
                    val buf = ByteArray(2048)
                    while (SystemClock.elapsedRealtime() < end) {
                        try {
                            val p = DatagramPacket(buf, buf.size)
                            s.receive(p)
                            val ip = p.address.hostAddress
                            if (ip != null && found.add(ip)) onFound(ip)
                        } catch (_: SocketTimeoutException) {
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                try {
                    if (lock != null && lock.isHeld) lock.release()
                } catch (_: Exception) {
                }
                onDone()
            }
        }.start()
    }

    /** Sends a Wake-on-LAN magic packet. Only works if the TV still has power and its network wake setting is on. */
    fun wake(mac: String, tvIp: String) {
        Thread {
            try {
                val parts = mac.split(":", "-").filter { it.isNotEmpty() }
                if (parts.size == 6) {
                    val m = ByteArray(6) { parts[it].toInt(16).toByte() }
                    val pkt = ByteArray(6 + 16 * 6)
                    for (i in 0 until 6) pkt[i] = 0xFF.toByte()
                    for (r in 0 until 16) for (i in 0 until 6) pkt[6 + r * 6 + i] = m[i]
                    val targets = mutableListOf("255.255.255.255")
                    val oct = tvIp.split(".")
                    if (oct.size == 4) targets.add(oct[0] + "." + oct[1] + "." + oct[2] + ".255")
                    DatagramSocket().use { s ->
                        s.broadcast = true
                        for (t in targets) {
                            for (port in intArrayOf(9, 7)) {
                                s.send(DatagramPacket(pkt, pkt.size, InetAddress.getByName(t), port))
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }.start()
    }
}
