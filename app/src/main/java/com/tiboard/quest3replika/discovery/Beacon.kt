package com.tiboard.quest3replika.discovery

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Log
import com.tiboard.quest3replika.common.Protocol
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import kotlin.concurrent.thread

/**
 * Découverte sur le lien Wi-Fi Direct : le casque envoie une petite balise UDP (« QM2|port|code|nom »)
 * toutes les 2 secondes à la tablette (192.168.49.1) et en diffusion sur l'interface p2p.
 * Cela ne dépend pas du mDNS.
 */
object Beacon {
    private const val PREFIX = "QM2"

    fun encode(port: Int, me: Protocol.Peer): ByteArray = "$PREFIX|$port|${me.id}|${me.name}".toByteArray(Charsets.UTF_8)

    /** Renvoie (port, identité du casque) ou null si ce n'est pas une balise Quest3Replika v2. */
    fun parse(data: ByteArray, len: Int): Pair<Int, Protocol.Peer>? {
        val parts = String(data, 0, len, Charsets.UTF_8).split('|', limit = 4)
        if (parts.size < 4 || parts[0] != PREFIX) return null
        val port = parts[1].toIntOrNull() ?: return null
        return port to Protocol.Peer(parts[2], parts[3])
    }

    /** Adresses où envoyer la balise : uniquement le lien Wi-Fi Direct (tablette 192.168.49.1 + diffusion p2p). */
    @Suppress("UNUSED_PARAMETER")
    fun targets(context: Context): List<InetAddress> = WifiDirect.broadcastTargets().distinct()
}

/** Émet la balise en continu, tant que le service de diffusion tourne. */
class BeaconSender(private val context: Context, private val port: Int, private val me: Protocol.Peer) {
    @Volatile private var running = false
    private var worker: Thread? = null

    fun start() {
        if (running) return
        running = true
        worker = thread(name = "QM-beacon", isDaemon = true) {
            try {
                DatagramSocket().use { socket ->
                    socket.broadcast = true
                    val payload = Beacon.encode(port, me)
                    while (running) {
                        for (target in Beacon.targets(context)) {
                            try {
                                socket.send(DatagramPacket(payload, payload.size, target, Protocol.BEACON_PORT))
                            } catch (e: Exception) {
                                // Réseau pas encore prêt ou adresse injoignable : on réessaie au prochain tour.
                            }
                        }
                        Thread.sleep(2000)
                    }
                }
            } catch (_: InterruptedException) {
            } catch (e: Exception) {
                Log.w("BeaconSender", "arrêt", e)
            }
        }
    }

    fun stop() {
        running = false
        worker?.interrupt()
        worker = null
    }
}

/** Écoute les balises des casques (côté tablette). Le callback est appelé sur un thread secondaire. */
class BeaconListener(context: Context, private val onSender: (NsdScanner.Sender) -> Unit) {
    private val appContext = context.applicationContext
    @Volatile private var running = false
    private var socket: DatagramSocket? = null
    private var worker: Thread? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    fun start() {
        if (running) return
        running = true
        val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        multicastLock = wifi?.createMulticastLock("Quest3Replika-beacon")?.apply {
            setReferenceCounted(false); acquire()
        }
        worker = thread(name = "QM-beacon-rx", isDaemon = true) {
            try {
                val s = DatagramSocket(null)
                s.reuseAddress = true
                s.bind(java.net.InetSocketAddress(Protocol.BEACON_PORT))
                s.soTimeout = 1000
                socket = s
                val buf = ByteArray(256)
                val packet = DatagramPacket(buf, buf.size)
                while (running) {
                    try {
                        s.receive(packet)
                        val parsed = Beacon.parse(packet.data, packet.length) ?: continue
                        val host = packet.address.hostAddress ?: continue
                        onSender(NsdScanner.Sender(parsed.second.name, host, parsed.first, parsed.second.id))
                    } catch (_: SocketTimeoutException) {
                    }
                }
            } catch (e: Exception) {
                if (running) Log.w("BeaconListener", "arrêt", e)
            }
        }
    }

    fun stop() {
        running = false
        try {
            socket?.close()
        } catch (_: Exception) {
        }
        socket = null
        worker = null
        multicastLock?.let { if (it.isHeld) it.release() }
        multicastLock = null
    }
}
