package com.tiboard.quest3replika

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.tiboard.quest3replika.common.Prefs
import com.tiboard.quest3replika.discovery.BeaconListener
import com.tiboard.quest3replika.discovery.NsdScanner
import com.tiboard.quest3replika.discovery.WifiDirect
import com.tiboard.quest3replika.receiver.ReceiverActivity
import com.tiboard.quest3replika.sender.CaptureService

/**
 * Écran d'accueil simplifié, Wi-Fi Direct uniquement. Le mode est détecté tout seul :
 *  - Tablette (récepteur) : crée son lien Wi-Fi Direct, affiche son nom, puis ouvre l'image de son casque
 *    dès qu'il diffuse (le premier casque qui la rejoint lui est associé).
 *  - Casque (émetteur) : la première fois, choix de la tablette ; ensuite reconnexion automatique et
 *    un seul bouton « Démarrer la diffusion ».
 * Appui long sur le logo QR : basculer de mode (au cas où la détection se tromperait).
 */
class MainActivity : Activity() {

    private lateinit var prefs: Prefs
    private val ui = Handler(Looper.getMainLooper())

    // Tablette
    private var beaconListener: BeaconListener? = null
    private var autoLaunched = false
    private var resumedAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = Prefs(this)

        findViewById<View>(R.id.headerLogo).setOnLongClickListener {
            prefs.mode = if (isSender()) Prefs.MODE_RECEIVER else Prefs.MODE_SENDER
            val label = getString(if (isSender()) R.string.mode_sender else R.string.mode_receiver)
            Toast.makeText(this, getString(R.string.mode_switched, label), Toast.LENGTH_SHORT).show()
            recreate()
            true
        }
        findViewById<Button>(R.id.senderButton).setOnClickListener {
            if (CaptureService.isRunning) CaptureService.stop(this) else requestProjection()
        }
        findViewById<Button>(R.id.changeButton).setOnClickListener {
            if (isSender()) {
                prefs.pairedTabletCode = null
                withDirectPermission { WifiDirect.startClient(this, null) }
            } else {
                prefs.pairedSenderId = null
                prefs.pairedSenderName = null
                autoLaunched = false
            }
            render()
        }
        handleLaunchIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    /**
     * `adb shell am start -n com.tiboard.quest3replika/.MainActivity --ez autostart true`
     * lance la diffusion immédiatement, sans toucher à l'interface du casque.
     */
    private fun handleLaunchIntent(i: Intent?) {
        if (i?.getBooleanExtra(EXTRA_AUTOSTART, false) == true && !CaptureService.isRunning) {
            prefs.mode = Prefs.MODE_SENDER
            requestProjection()
        }
    }

    private fun isSender() = prefs.mode == Prefs.MODE_SENDER

    override fun onResume() {
        super.onResume()
        resumedAt = System.currentTimeMillis()
        autoLaunched = false
        WifiDirect.listener = { text -> renderDirect(text) }
        renderDirect(WifiDirect.status)
        if (isSender()) {
            CaptureService.statusListener = { render() }
            WifiDirect.onTablets = { list -> renderTablets(list) }
            WifiDirect.onJoined = { code ->
                if (prefs.pairedTabletCode != code) prefs.pairedTabletCode = code
                render()
            }
            withDirectPermission { WifiDirect.startClient(this, prefs.pairedTabletCode) }
        } else {
            withDirectPermission { WifiDirect.startHost(this, prefs.deviceId, prefs.directChannel) }
            startListening()
        }
        render()
    }

    override fun onPause() {
        CaptureService.statusListener = null
        WifiDirect.listener = null
        WifiDirect.onTablets = null
        WifiDirect.onJoined = null
        // Casque associé : on garde la surveillance du lien (reconnexion auto). Sinon, on arrête la recherche.
        if (isSender() && prefs.pairedTabletCode == null) WifiDirect.stopClient()
        stopListening()
        super.onPause()
    }

    private fun render() {
        val sender = isSender()
        findViewById<View>(R.id.senderPanel).visibility = if (sender) View.VISIBLE else View.GONE
        findViewById<View>(R.id.receiverPanel).visibility = if (sender) View.GONE else View.VISIBLE
        val change = findViewById<Button>(R.id.changeButton)
        if (sender) {
            findViewById<TextView>(R.id.subtitle).text = getString(R.string.subtitle_sender, prefs.headsetName)
            val code = prefs.pairedTabletCode
            findViewById<View>(R.id.headsetUnpaired).visibility = if (code == null) View.VISIBLE else View.GONE
            findViewById<View>(R.id.headsetPaired).visibility = if (code == null) View.GONE else View.VISIBLE
            change.visibility = if (code == null) View.GONE else View.VISIBLE
            change.setText(R.string.change_tablet)
            findViewById<TextView>(R.id.linkStatus).text =
                if (WifiDirect.connected) "✓  " + (WifiDirect.status ?: "") else (WifiDirect.status ?: "")
            findViewById<Button>(R.id.senderButton)
                .setText(if (CaptureService.isRunning) R.string.sender_stop else R.string.sender_start)
        } else {
            findViewById<TextView>(R.id.subtitle).text = getString(R.string.subtitle_receiver, prefs.tabletName)
            val paired = prefs.pairedSenderId
            findViewById<View>(R.id.tabletUnpaired).visibility = if (paired == null) View.VISIBLE else View.GONE
            findViewById<View>(R.id.tabletPaired).visibility = if (paired == null) View.GONE else View.VISIBLE
            findViewById<TextView>(R.id.tabletName).text = prefs.tabletName
            findViewById<TextView>(R.id.tabletHint).text = getString(R.string.tablet_hint, prefs.tabletName)
            findViewById<TextView>(R.id.pairedTitle).text =
                getString(R.string.paired_title, prefs.pairedSenderName ?: "Casque")
            change.visibility = if (paired == null) View.GONE else View.VISIBLE
            change.setText(R.string.change_headset)
        }
    }

    private fun renderDirect(text: String?) {
        findViewById<TextView>(R.id.directStatus).text = text ?: ""
        if (isSender()) render()
    }

    // ---------------- Casque : choix de la tablette ----------------

    private fun renderTablets(list: List<WifiDirect.Tablet>) {
        val box = findViewById<LinearLayout>(R.id.tabletList)
        box.removeAllViews()
        // Les tablettes reconnues par leur code d'abord.
        for (t in list.sortedBy { if (it.code != null) 0 else 1 }) {
            val b = Button(ContextThemeWrapper(this, R.style.GhostButton), null, 0)
            b.setBackgroundResource(R.drawable.btn_ghost)
            b.setTextColor(getColor(R.color.text_primary))
            b.isAllCaps = false
            b.textSize = if (t.code != null) 24f else 16f
            b.minHeight = (72 * resources.displayMetrics.density).toInt()
            b.text = t.label
            b.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (12 * resources.displayMetrics.density).toInt() }
            b.setOnClickListener {
                box.removeAllViews()
                t.code?.let { prefs.pairedTabletCode = it }
                WifiDirect.choose(t)
                render()
            }
            box.addView(b)
        }
    }

    private fun requestProjection() {
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        @Suppress("DEPRECATION")
        startActivityForResult(mpm.createScreenCaptureIntent(), REQ_PROJECTION)
    }

    @Deprecated("API Activity historique, suffisante ici (aucune dépendance AndroidX)")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_PROJECTION) return
        if (resultCode == RESULT_OK && data != null) {
            CaptureService.start(this, resultCode, data)
            // Mode discret : l'application disparaît du casque, le joueur ne voit que son jeu ou sa vidéo.
            finishAndRemoveTask()
        } else {
            Toast.makeText(this, R.string.projection_denied, Toast.LENGTH_LONG).show()
        }
    }

    // ---------------- Tablette : attente du casque ----------------

    /** Écoute les balises des casques reliés à CETTE tablette en Wi-Fi Direct (sous-réseau 192.168.49.x). */
    private fun startListening() {
        if (beaconListener != null) return
        beaconListener = BeaconListener(this) { s -> runOnUiThread { onHeadsetSeen(s) } }.also { it.start() }
    }

    private fun stopListening() {
        beaconListener?.stop()
        beaconListener = null
    }

    private fun onHeadsetSeen(s: NsdScanner.Sender) {
        if (isSender() || autoLaunched || s.id == null) return
        if (!s.host.startsWith(WifiDirect.P2P_SUBNET)) return
        // Juste après un retour à l'accueil, on ignore les balises encore en vol (diffusion qui s'arrête).
        if (System.currentTimeMillis() - resumedAt < 2500) return
        val paired = prefs.pairedSenderId
        if (paired != null && paired != s.id) return
        if (paired == null) {
            // Seuls les casques reliés au lien Wi-Fi Direct de cette tablette arrivent ici : le premier est le sien.
            prefs.pairedSenderId = s.id
            prefs.pairedSenderName = s.name
            render()
        }
        autoLaunched = true
        startActivity(
            Intent(this, ReceiverActivity::class.java)
                .putExtra(ReceiverActivity.EXTRA_NAME, s.name)
                .putExtra(ReceiverActivity.EXTRA_ID, s.id)
                .putExtra(ReceiverActivity.EXTRA_HOST, s.host)
                .putExtra(ReceiverActivity.EXTRA_PORT, s.port)
        )
    }

    // ---------------- Autorisation Wi-Fi à proximité ----------------

    private var pendingDirect: Runnable? = null
    private var askedPermission = false

    private fun withDirectPermission(action: Runnable) {
        if (WifiDirect.hasPermission(this)) {
            action.run()
        } else if (!askedPermission) {
            // Une seule demande par ouverture (sinon la fenêtre reviendrait à chaque retour sur l'écran).
            askedPermission = true
            pendingDirect = action
            WifiDirect.requestPermission(this, REQ_DIRECT)
        }
    }

    @Deprecated("API Activity historique, suffisante ici (aucune dépendance AndroidX)")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        @Suppress("DEPRECATION")
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_DIRECT) return
        val action = pendingDirect
        pendingDirect = null
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) action?.run()
        else Toast.makeText(this, R.string.direct_permission_denied, Toast.LENGTH_LONG).show()
    }

    companion object {
        private const val REQ_PROJECTION = 2001
        private const val REQ_DIRECT = 2002
        const val EXTRA_AUTOSTART = "autostart"
    }
}
