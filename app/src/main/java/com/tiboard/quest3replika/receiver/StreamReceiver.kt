package com.tiboard.quest3replika.receiver

import android.util.Log
import android.view.Surface
import com.tiboard.quest3replika.common.Protocol
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.concurrent.thread

/**
 * Client TCP du récepteur : se connecte à l'émetteur, lit les paquets et alimente le décodeur.
 * Reconnexion automatique : en cas de coupure, nouvel essai chaque seconde vers l'adresse
 * fournie par [targetProvider] (mise à jour en continu par la découverte NSD).
 * Si [expectedId] est donné, on vérifie que le casque au bout de l'adresse est bien celui associé
 * à cette tablette : sinon on raccroche au lieu d'afficher l'image d'un autre casque.
 */
class StreamReceiver(
    private val surface: Surface,
    private val targetProvider: () -> InetSocketAddress?,
    private val me: Protocol.Peer,
    private val expectedId: String?,
    private val listener: Listener,
) {
    interface Listener {
        fun onStatus(text: String)
        /** L'adresse visée appartient à un autre casque : il faut en rechercher une nouvelle. */
        fun onWrongSender() {}
        fun onVideoSize(width: Int, height: Int)
        fun onStats(fps: Int, kbps: Int, resolution: String)
    }

    @Volatile private var running = false
    @Volatile private var socket: Socket? = null
    private var worker: Thread? = null
    @Volatile private var out: OutputStream? = null

    fun start() {
        if (running) return
        running = true
        worker = thread(name = "QM-receiver", isDaemon = true) { loop() }
    }

    private fun loop() {
        val decoder = VideoDecoder(surface) { w, h -> listener.onVideoSize(w, h) }
        while (running) {
            val target = targetProvider()
            if (target == null) {
                listener.onStatus("Recherche de l'émetteur…")
                sleep(500)
                continue
            }
            try {
                listener.onStatus("Connexion à ${target.hostString}:${target.port}…")
                val s = Socket()
                s.tcpNoDelay = true
                s.receiveBufferSize = 512 * 1024
                s.trafficClass = 0x10
                s.connect(target, 3000)
                s.soTimeout = 5000 // l'émetteur répète l'image au moins toutes les 100 ms
                socket = s
                session(s, decoder)
            } catch (e: WrongSenderException) {
                Log.i(TAG, "Mauvais casque : ${e.message}")
                listener.onStatus("« ${e.message} » trouvé à cette adresse, ce n'est pas le casque associé. Recherche…")
                listener.onWrongSender()
            } catch (e: BusyException) {
                listener.onStatus("Ce casque est déjà utilisé par « ${e.message} ». Nouvel essai…")
                sleep(2000)
            } catch (e: Exception) {
                if (running) {
                    Log.i(TAG, "Connexion perdue : ${e.message}")
                    listener.onStatus("Déconnecté (${e.message}). Nouvel essai…")
                }
            } finally {
                try {
                    socket?.close()
                } catch (_: Exception) {
                }
                socket = null
                decoder.release()
            }
            if (running) sleep(1000)
        }
        decoder.release()
    }

    private fun session(s: Socket, decoder: VideoDecoder) {
        val input = DataInputStream(BufferedInputStream(s.getInputStream(), 256 * 1024))
        val out = s.getOutputStream()
        this.out = out
        val sender = Protocol.readHandshake(input)
        if (expectedId != null && sender.id != expectedId) throw WrongSenderException(sender.name)
        Protocol.writeHello(out, me)
        listener.onStatus("Connecté à ${sender.name}")
        fill?.let { sendFill(it) }
        requestKeyframe(out)

        val header = ByteArray(Protocol.HEADER_SIZE)
        var waitKey = true
        var frames = 0
        var bytes = 0L
        var lastStats = System.currentTimeMillis()

        while (running) {
            val p = Protocol.readPacket(input, header)
            when (p.type) {
                Protocol.TYPE_CONFIG -> {
                    val cfg = Protocol.parseConfig(p.payload)
                    val cur = decoder.config
                    if (cur == null || cur.width != cfg.width || cur.height != cfg.height || !cur.raw.contentEquals(cfg.raw)) {
                        decoder.configure(cfg)
                    }
                    waitKey = true
                }

                Protocol.TYPE_BUSY -> throw BusyException(String(p.payload, Charsets.UTF_8))

                Protocol.TYPE_FRAME -> {
                    bytes += p.payload.size
                    if (decoder.config == null) continue
                    if (waitKey && !p.isKeyframe) continue
                    waitKey = false
                    if (decoder.queue(p.payload, p.ptsUs, p.isKeyframe)) {
                        frames++
                    } else {
                        // Image perdue : les suivantes en dépendent, on redemande une image clé.
                        waitKey = true
                        requestKeyframe(out)
                    }
                }
            }
            val now = System.currentTimeMillis()
            if (now - lastStats >= 1000) {
                val dt = (now - lastStats) / 1000f
                val cfg = decoder.config
                listener.onStats(
                    (frames / dt).toInt(),
                    (bytes * 8 / 1000 / dt).toInt(),
                    if (cfg != null) "${cfg.width}x${cfg.height}" else "-",
                )
                frames = 0; bytes = 0; lastStats = now
            }
        }
    }

    /** Demande à l'émetteur d'arrêter la diffusion (le casque n'a aucune interface visible pour le faire). */
    fun sendStop() = sendControl(Protocol.TYPE_STOP, ByteArray(0))

    /** « Remplir l'écran » (true) ou image entière (false) : appliqué par le casque, en direct. */
    @Volatile var fill: Boolean? = null
        private set

    fun sendFill(fill: Boolean) {
        this.fill = fill
        sendControl(Protocol.TYPE_FILL, byteArrayOf(if (fill) 1 else 0))
    }

    private fun sendControl(type: Byte, payload: ByteArray) {
        val o = out ?: return
        thread(name = "QM-control", isDaemon = true) {
            try {
                synchronized(o) {
                    Protocol.writePacket(o, Protocol.newHeaderBuffer(), Protocol.Packet(type, 0, 0, payload))
                    o.flush()
                }
            } catch (e: Exception) {
                Log.w(TAG, "sendControl $type", e)
            }
        }
    }

    private fun requestKeyframe(out: OutputStream) {
        try {
            synchronized(out) {
                Protocol.writePacket(
                    out, Protocol.newHeaderBuffer(),
                    Protocol.Packet(Protocol.TYPE_REQUEST_KEYFRAME, 0, 0, ByteArray(0)),
                )
                out.flush()
            }
        } catch (e: Exception) {
            Log.w(TAG, "requestKeyframe", e)
        }
    }

    private fun sleep(ms: Long) {
        try {
            Thread.sleep(ms)
        } catch (_: InterruptedException) {
        }
    }

    fun stop() {
        running = false
        try {
            socket?.close()
        } catch (_: Exception) {
        }
        worker?.interrupt()
        worker?.join(1500)
        worker = null
    }

    private class WrongSenderException(name: String) : Exception(name)
    private class BusyException(owner: String) : Exception(owner)

    companion object {
        private const val TAG = "StreamReceiver"
    }
}
