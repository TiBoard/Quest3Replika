package com.tiboard.quest3replika.receiver

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import com.tiboard.quest3replika.R
import com.tiboard.quest3replika.common.Prefs
import com.tiboard.quest3replika.common.Protocol
import com.tiboard.quest3replika.discovery.BeaconListener
import com.tiboard.quest3replika.discovery.NsdScanner
import java.net.InetSocketAddress

/**
 * Affichage plein écran du flux. Le casque est suivi par son code unique (même si son adresse change,
 * via mDNS ou balise UDP sur le lien Wi-Fi Direct). Seul le casque associé est accepté.
 * Touchez l'écran pour afficher/masquer « Remplir l'écran », « Arrêter » et les statistiques.
 */
class ReceiverActivity : Activity(), SurfaceHolder.Callback, StreamReceiver.Listener {

    private lateinit var surfaceView: SurfaceView
    private lateinit var overlay: TextView
    private lateinit var prefs: Prefs
    private var scanner: NsdScanner? = null
    private var beacons: BeaconListener? = null
    private lateinit var stopButton: View
    private lateinit var fillButton: android.widget.Button
    private var receiver: StreamReceiver? = null

    @Volatile private var target: InetSocketAddress? = null
    private var wantedName: String? = null
    private var wantedId: String? = null
    private var videoW = 0
    private var videoH = 0
    private var statusText = ""
    private var statsText = ""
    private var showOverlay = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_receiver)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        prefs = Prefs(this)
        surfaceView = findViewById(R.id.videoSurface)
        overlay = findViewById(R.id.overlay)
        stopButton = findViewById(R.id.controls)
        findViewById<View>(R.id.stopButton).setOnClickListener {
            receiver?.sendStop()
            statusText = getString(R.string.receiver_stop_sent)
            refreshOverlay()
            // Retour à l'accueil : la tablette y attend la prochaine diffusion de son casque.
            surfaceView.postDelayed({ finish() }, 800)
        }
        fillButton = findViewById(R.id.fillButton)
        updateFillButton()
        fillButton.setOnClickListener {
            prefs.fillMode = !prefs.fillMode
            receiver?.sendFill(prefs.fillMode)
            updateFillButton()
        }
        surfaceView.holder.addCallback(this)
        findViewById<View>(R.id.root).setOnClickListener {
            showOverlay = !showOverlay
            refreshOverlay()
        }
        findViewById<View>(R.id.root).addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> applyAspect() }

        wantedName = intent.getStringExtra(EXTRA_NAME)
        wantedId = intent.getStringExtra(EXTRA_ID)
        val host = intent.getStringExtra(EXTRA_HOST)
        val port = intent.getIntExtra(EXTRA_PORT, Protocol.DEFAULT_PORT)
        if (host != null) target = InetSocketAddress(host, port)

        val id = wantedId
        if (id != null) {
            // Suit le casque par son code unique, jamais par « le premier trouvé » :
            // reconnexion transparente si son adresse change, sans jamais basculer sur l'autre casque.
            val follow = { s: NsdScanner.Sender ->
                if (s.id == id) {
                    val t = target
                    if (t == null || t.hostString != s.host || t.port != s.port) target = InetSocketAddress(s.host, s.port)
                }
            }
            scanner = NsdScanner(this) { list -> list.forEach(follow) }
            beacons = BeaconListener(this) { s -> follow(s) }
        }
        hideSystemBars()
    }

    override fun onResume() {
        super.onResume()
        scanner?.start()
        beacons?.start()
        hideSystemBars()
    }

    override fun onPause() {
        scanner?.stop()
        beacons?.stop()
        super.onPause()
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        val me = Protocol.Peer(prefs.deviceId, prefs.tabletName)
        receiver = StreamReceiver(holder.surface, { target }, me, wantedId, this).also {
            it.sendFill(prefs.fillMode) // envoyé au casque dès la connexion
            it.start()
        }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        receiver?.stop()
        receiver = null
    }

    // --- StreamReceiver.Listener (threads réseau -> UI) ---

    override fun onStatus(text: String) = runOnUiThread {
        statusText = text
        refreshOverlay()
    }

    override fun onWrongSender() {
        // L'adresse est occupée par un autre casque (adresses réattribuées) : on attend la découverte.
        if (wantedId != null) target = null
    }

    override fun onVideoSize(width: Int, height: Int) = runOnUiThread {
        if (width > 0 && height > 0 && (width != videoW || height != videoH)) {
            videoW = width
            videoH = height
            applyAspect()
        }
    }

    override fun onStats(fps: Int, kbps: Int, resolution: String) = runOnUiThread {
        statsText = "$resolution · $fps i/s · ${"%.1f".format(kbps / 1000f)} Mbit/s"
        refreshOverlay()
    }

    private fun refreshOverlay() {
        overlay.visibility = if (showOverlay) View.VISIBLE else View.GONE
        stopButton.visibility = if (showOverlay) View.VISIBLE else View.GONE
        val name = wantedName ?: ""
        overlay.text = listOf(name, statusText, statsText).filter { it.isNotBlank() }.joinToString("\n")
    }

    private fun updateFillButton() {
        fillButton.setText(if (prefs.fillMode) R.string.receiver_show_all else R.string.receiver_fill)
    }

    /** Ajuste la SurfaceView au ratio de la vidéo (bandes noires si nécessaire). */
    private fun applyAspect() {
        val root = findViewById<View>(R.id.root)
        val rw = root.width
        val rh = root.height
        if (videoW == 0 || videoH == 0 || rw == 0 || rh == 0) return
        val va = videoW.toFloat() / videoH
        val (w, h) = if (rw.toFloat() / rh > va) (rh * va).toInt() to rh else rw to (rw / va).toInt()
        val lp = surfaceView.layoutParams as FrameLayout.LayoutParams
        if (lp.width != w || lp.height != h) {
            lp.width = w
            lp.height = h
            surfaceView.layoutParams = lp
        }
    }

    @Suppress("DEPRECATION")
    private fun hideSystemBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.let {
                it.hide(WindowInsets.Type.systemBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
        }
    }

    companion object {
        const val EXTRA_NAME = "name"
        const val EXTRA_ID = "sender_id"
        const val EXTRA_HOST = "host"
        const val EXTRA_PORT = "port"
    }
}
