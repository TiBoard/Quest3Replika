package com.tiboard.quest3replika.sender

import android.util.Log
import com.tiboard.quest3replika.common.Protocol
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.LinkedBlockingDeque
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Serveur TCP de l'émetteur. Un seul récepteur à la fois, identifié par le code de la tablette :
 *  - la même tablette qui se reconnecte remplace son ancienne connexion ;
 *  - une autre tablette est refusée (TYPE_BUSY) tant que la première est connectée, et pendant
 *    [GRACE_MS] après une coupure, pour lui laisser le temps de se reconnecter.
 * Avant, toute nouvelle connexion remplaçait l'ancienne : deux tablettes se « volaient » le casque à tour de rôle.
 *
 * Contrôle de la latence : si la file d'envoi dépasse quelques images (Wi-Fi saturé), on vide la file
 * et on attend la prochaine image clé, plutôt que d'accumuler du retard.
 */
class StreamSender(private val me: Protocol.Peer, private val listener: Listener) {

    interface Listener {
        fun onClientConnected(address: String)
        fun onClientDisconnected(address: String)
        fun onKeyframeRequested()
        fun onStopRequested()
        fun onFillRequested(fill: Boolean)
    }

    @Volatile private var running = false
    private var server: ServerSocket? = null
    @Volatile private var client: Client? = null
    @Volatile private var configPacket: Protocol.Packet? = null
    private val lock = Any()
    @Volatile private var lastTablet: Protocol.Peer? = null
    @Volatile private var lastDisconnectAt = 0L

    /** Démarre l'écoute. Renvoie le port réellement utilisé. */
    fun start(preferredPort: Int): Int {
        val ss = ServerSocket()
        ss.reuseAddress = true
        try {
            ss.bind(InetSocketAddress(preferredPort))
        } catch (e: IOException) {
            Log.w(TAG, "Port $preferredPort occupé, port aléatoire utilisé")
            ss.bind(InetSocketAddress(0))
        }
        server = ss
        running = true
        thread(name = "QM-accept", isDaemon = true) { acceptLoop(ss) }
        return ss.localPort
    }

    private fun acceptLoop(ss: ServerSocket) {
        while (running) {
            val s = try {
                ss.accept()
            } catch (e: IOException) {
                if (running) Log.w(TAG, "accept", e)
                break
            }
            try {
                s.tcpNoDelay = true
                s.sendBufferSize = 256 * 1024
                s.trafficClass = 0x10 // IPTOS_LOWDELAY
                s.keepAlive = true
            } catch (e: Exception) {
                Log.w(TAG, "Options socket", e)
            }
            thread(name = "QM-hello", isDaemon = true) { handshake(s) }
        }
    }

    /** Échange les identités puis accepte ou refuse la tablette. */
    private fun handshake(s: Socket) {
        try {
            s.soTimeout = 3000
            val out = BufferedOutputStream(s.getOutputStream(), 64 * 1024)
            val input = DataInputStream(s.getInputStream())
            Protocol.writeHandshake(out, me)
            val tablet = Protocol.readHello(input)
            s.soTimeout = 0
            synchronized(lock) {
                var cur = client
                if (cur != null && cur.isStale) {
                    // Connexion fantôme (Wi-Fi coupé sans fermeture propre) : on la libère.
                    cur.close()
                    cur = null
                }
                val owner = cur?.tablet ?: lastTablet.takeIf { System.currentTimeMillis() - lastDisconnectAt < GRACE_MS }
                if (owner != null && owner.id != tablet.id) {
                    Log.i(TAG, "Refus de ${tablet.name} : casque utilisé par ${owner.name}")
                    Protocol.writePacket(
                        out, Protocol.newHeaderBuffer(),
                        Protocol.Packet(Protocol.TYPE_BUSY, 0, 0, owner.name.toByteArray(Charsets.UTF_8)),
                    )
                    out.flush()
                    s.close()
                    return
                }
                cur?.close()
                val c = Client(s, out, input, tablet)
                client = c
                lastTablet = tablet
                c.start()
            }
        } catch (e: Exception) {
            Log.i(TAG, "Poignée de main échouée : ${e.message}")
            try {
                s.close()
            } catch (_: IOException) {
            }
        }
    }

    fun setConfig(payload: ByteArray) {
        val p = Protocol.Packet(Protocol.TYPE_CONFIG, 0, 0, payload)
        configPacket = p
        client?.sendConfig(p)
    }

    fun sendFrame(data: ByteArray, ptsUs: Long, keyframe: Boolean) {
        client?.offerFrame(
            Protocol.Packet(Protocol.TYPE_FRAME, if (keyframe) Protocol.FLAG_KEYFRAME else 0, ptsUs, data)
        )
    }

    val hasClient: Boolean get() = client != null

    fun stop() {
        running = false
        try {
            server?.close()
        } catch (_: IOException) {
        }
        server = null
        client?.close()
        client = null
    }

    private inner class Client(
        private val socket: Socket,
        private val out: BufferedOutputStream,
        private val input: DataInputStream,
        val tablet: Protocol.Peer,
    ) {
        private val address = "${tablet.name} (${socket.inetAddress?.hostAddress ?: "?"})"
        private val queue = LinkedBlockingDeque<Protocol.Packet>()
        @Volatile private var open = true
        // On commence toujours par une image clé (IDR à la connexion).
        @Volatile private var waitKeyframe = true
        @Volatile private var lastWriteAt = System.currentTimeMillis()
        @Volatile private var lastOfferAt = 0L

        /** Des images arrivent mais plus rien n'a pu être envoyé depuis [STALE_MS] : la tablette est partie. */
        val isStale: Boolean
            get() {
                val now = System.currentTimeMillis()
                return now - lastWriteAt > STALE_MS && now - lastOfferAt < STALE_MS
            }

        fun start() {
            thread(name = "QM-writer", isDaemon = true) { writeLoop() }
            thread(name = "QM-reader", isDaemon = true) { readLoop() }
            listener.onClientConnected(address)
            listener.onKeyframeRequested()
        }

        fun sendConfig(p: Protocol.Packet) {
            if (!open) return
            queue.clear()
            queue.offer(p)
            waitKeyframe = true
            listener.onKeyframeRequested()
        }

        fun offerFrame(p: Protocol.Packet) {
            if (!open) return
            lastOfferAt = System.currentTimeMillis()
            if (isStale) {
                Log.w(TAG, "Plus aucun envoi possible vers $address : connexion fermée")
                close()
                return
            }
            if (waitKeyframe) {
                if (!p.isKeyframe) return
                waitKeyframe = false
            } else if (queue.size >= MAX_QUEUED_FRAMES) {
                // Réseau trop lent : on jette le retard accumulé et on repart sur une image clé.
                Log.w(TAG, "File saturée (${queue.size}), vidage et demande d'image clé")
                queue.removeIf { it.type == Protocol.TYPE_FRAME }
                if (!p.isKeyframe) {
                    waitKeyframe = true
                    listener.onKeyframeRequested()
                    return
                }
            }
            queue.offer(p)
        }

        private fun writeLoop() {
            val header = Protocol.newHeaderBuffer()
            try {
                configPacket?.let { queue.offerFirst(it) }
                while (open) {
                    val p = queue.poll(500, TimeUnit.MILLISECONDS) ?: continue
                    Protocol.writePacket(out, header, p)
                    if (queue.isEmpty()) out.flush()
                    lastWriteAt = System.currentTimeMillis()
                }
            } catch (e: Exception) {
                if (open) Log.i(TAG, "Fin d'écriture : ${e.message}")
            } finally {
                close()
            }
        }

        private fun readLoop() {
            val header = ByteArray(Protocol.HEADER_SIZE)
            try {
                while (open) {
                    val p = Protocol.readPacket(input, header)
                    when (p.type) {
                        Protocol.TYPE_REQUEST_KEYFRAME -> {
                            waitKeyframe = true
                            listener.onKeyframeRequested()
                        }

                        Protocol.TYPE_STOP -> listener.onStopRequested()
                        Protocol.TYPE_FILL -> listener.onFillRequested(p.payload.firstOrNull() == 1.toByte())
                    }
                }
            } catch (e: Exception) {
                if (open) Log.i(TAG, "Fin de lecture : ${e.message}")
            } finally {
                close()
            }
        }

        fun close() {
            synchronized(this) {
                if (!open) return
                open = false
            }
            queue.clear()
            try {
                socket.close()
            } catch (_: IOException) {
            }
            if (client === this) {
                client = null
                lastDisconnectAt = System.currentTimeMillis()
            }
            listener.onClientDisconnected(address)
        }
    }

    companion object {
        private const val TAG = "StreamSender"
        private const val MAX_QUEUED_FRAMES = 6 // ~200 ms à 30 i/s
        /** Délai pendant lequel le casque reste réservé à sa tablette après une coupure. */
        private const val GRACE_MS = 15_000L
        private const val STALE_MS = 6_000L
    }
}
