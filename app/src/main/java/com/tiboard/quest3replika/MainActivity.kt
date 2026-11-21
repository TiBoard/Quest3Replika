package com.tiboard.quest3replika

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.provider.Settings
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.tiboard.quest3replika.common.Permissions
import com.tiboard.quest3replika.common.Prefs
import com.tiboard.quest3replika.common.Protocol
import com.tiboard.quest3replika.discovery.BeaconListener
import com.tiboard.quest3replika.discovery.NsdScanner
import com.tiboard.quest3replika.discovery.WifiDirect
import com.tiboard.quest3replika.receiver.ReceiverActivity
import com.tiboard.quest3replika.sender.CaptureService

/**
 * Écran d'accueil : choix du mode (Émetteur sur le Quest 3 / Récepteur sur la tablette),
 * réglages du recadrage et lancement de la diffusion ou de la réception.
 */
class MainActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var senderPanel: View
    private lateinit var receiverPanel: View
    private lateinit var senderButton: Button
    private lateinit var senderStatus: TextView
    private lateinit var receiverStatus: TextView
    private lateinit var senderList: LinearLayout
    private var scanner: NsdScanner? = null
    private var beaconListener: BeaconListener? = null
    private var nsdSenders: List<NsdScanner.Sender> = emptyList()
    private val beaconSenders = LinkedHashMap<String, NsdScanner.Sender>()
    private val beaconSeenAt = HashMap<String, Long>()
    private var autoLaunched = false
    private val ui = android.os.Handler(android.os.Looper.getMainLooper())
    private val pruneTick = object : Runnable {
        override fun run() {
            refreshSenders()
            ui.postDelayed(this, 3000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = Prefs(this)

        senderPanel = findViewById(R.id.senderPanel)
        receiverPanel = findViewById(R.id.receiverPanel)
        senderButton = findViewById(R.id.senderButton)
        senderStatus = findViewById(R.id.senderStatus)
        receiverStatus = findViewById(R.id.receiverStatus)
        senderList = findViewById(R.id.senderList)

        val group = findViewById<RadioGroup>(R.id.modeGroup)
        group.check(if (prefs.mode == Prefs.MODE_RECEIVER) R.id.modeReceiver else R.id.modeSender)
        group.setOnCheckedChangeListener { _, id ->
            prefs.mode = if (id == R.id.modeReceiver) Prefs.MODE_RECEIVER else Prefs.MODE_SENDER
            applyMode()
        }

        setupDirectControls()
        setupSenderControls()
        setupReceiverControls()
        // Aucune demande de permission ici : le casque ne doit afficher aucune fenêtre superflue.
        // (Les notifications restent muettes tant que POST_NOTIFICATIONS n'est pas accordée.)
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
            findViewById<RadioGroup>(R.id.modeGroup).check(R.id.modeSender)
            requestProjection()
        }
    }

    override fun onResume() {
        super.onResume()
        CaptureService.statusListener = { text -> runOnUiThread { renderSenderState(text) } }
        WifiDirect.listener = { text -> runOnUiThread { renderDirect(text) } }
        renderDirect(WifiDirect.status)
        renderSenderState(CaptureService.status)
        applyMode()
    }

    override fun onPause() {
        CaptureService.statusListener = null
        WifiDirect.listener = null
        stopScanning()
        super.onPause()
    }

    private fun applyMode() {
        val sender = prefs.mode == Prefs.MODE_SENDER
        senderPanel.visibility = if (sender) View.VISIBLE else View.GONE
        receiverPanel.visibility = if (sender) View.GONE else View.VISIBLE
        if (sender) stopScanning() else startScanning()
    }

    // ---------------- Liaison directe Wi-Fi Direct ----------------

    private var pendingDirect: Runnable? = null

    private fun setupDirectControls() {
        WifiDirect.onPeerChosen = { _, address -> prefs.lastDirectAddress = address }
        WifiDirect.onPeers = { list -> runOnUiThread { renderDirectPeers(list) } }
        updateChannelButton()
        findViewById<Button>(R.id.directChannelButton).setOnClickListener {
            prefs.directChannel = (prefs.directChannel + 1) % 4
            updateChannelButton()
            withDirectPermission { WifiDirect.startHost(this, prefs.directChannel) }
        }
        findViewById<Button>(R.id.senderDirectButton).setOnClickListener {
            withDirectPermission { WifiDirect.startClient(this, prefs.lastDirectAddress) }
        }
        findViewById<Button>(R.id.directHostButton).setOnClickListener {
            withDirectPermission { WifiDirect.startHost(this, prefs.directChannel) }
        }
    }

    private fun withDirectPermission(action: Runnable) {
        if (WifiDirect.hasPermission(this)) {
            action.run()
        } else {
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
        if (grantResults.firstOrNull() == android.content.pm.PackageManager.PERMISSION_GRANTED) action?.run()
        else Toast.makeText(this, R.string.direct_permission_denied, Toast.LENGTH_LONG).show()
    }

    private fun updateChannelButton() {
        findViewById<Button>(R.id.directChannelButton).text =
            getString(R.string.direct_channel, WifiDirect.CHANNEL_NUMBERS[prefs.directChannel])
    }

    private fun renderDirectPeers(list: List<android.net.wifi.p2p.WifiP2pDevice>) {
        val box = findViewById<LinearLayout>(R.id.senderDirectList)
        box.removeAllViews()
        for (d in list) {
            val b = Button(ContextThemeWrapper(this, R.style.GhostButton), null, 0)
            b.setBackgroundResource(R.drawable.btn_ghost)
            b.setTextColor(getColor(R.color.text_primary))
            b.isAllCaps = false
            b.text = WifiDirect.label(d)
            b.setOnClickListener {
                box.removeAllViews()
                WifiDirect.connectTo(d)
            }
            box.addView(b)
        }
    }

    private fun renderDirect(text: String?) {
        findViewById<TextView>(R.id.senderDirectStatus).text = text ?: ""
        findViewById<TextView>(R.id.directHostStatus).text = text ?: ""
    }

    // ---------------- Émetteur ----------------

    private fun setupSenderControls() {
        val crop = findViewById<Switch>(R.id.cropSwitch)
        crop.isChecked = prefs.cropEnabled
        crop.setOnCheckedChangeListener { _, checked ->
            prefs.cropEnabled = checked
            updateCropLabels()
        }

        val fill = findViewById<Switch>(R.id.fillSwitch)
        fill.isChecked = prefs.fillMode
        fill.setOnCheckedChangeListener { _, checked -> prefs.fillMode = checked }

        bindSeek(R.id.zoomSeek, prefs.cropZoom - 100) { prefs.cropZoom = it + 100 }
        bindSeek(R.id.offsetXSeek, prefs.cropOffsetX + 100) { prefs.cropOffsetX = it - 100 }
        bindSeek(R.id.offsetYSeek, prefs.cropOffsetY + 100) { prefs.cropOffsetY = it - 100 }
        bindSeek(R.id.bitrateSeek, prefs.bitrateMbps - 2) { prefs.bitrateMbps = it + 2 }
        updateCropLabels()

        val nameField = findViewById<EditText>(R.id.headsetName)
        nameField.setText(prefs.headsetName)
        nameField.setOnFocusChangeListener { _, focused ->
            if (!focused) prefs.headsetName = nameField.text.toString()
        }
        findViewById<TextView>(R.id.headsetCode).text = getString(R.string.headset_code, prefs.deviceId)

        senderButton.setOnClickListener {
            prefs.headsetName = nameField.text.toString()
            if (CaptureService.isRunning) {
                CaptureService.stop(this)
            } else {
                requestProjection()
            }
        }
    }

    private fun bindSeek(id: Int, initial: Int, onChange: (Int) -> Unit) {
        val seek = findViewById<SeekBar>(id)
        seek.progress = initial
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    onChange(progress)
                    updateCropLabels()
                }
            }

            override fun onStartTrackingTouch(sb: SeekBar) {}
            override fun onStopTrackingTouch(sb: SeekBar) {}
        })
    }

    private fun updateCropLabels() {
        val enabled = true
        findViewById<TextView>(R.id.zoomLabel).text = "${getString(R.string.sender_zoom)} : ${prefs.cropZoom} %"
        findViewById<TextView>(R.id.offsetXLabel).text = "${getString(R.string.sender_offset_x)} : ${prefs.cropOffsetX}"
        findViewById<TextView>(R.id.offsetYLabel).text = "${getString(R.string.sender_offset_y)} : ${prefs.cropOffsetY}"
        findViewById<TextView>(R.id.bitrateLabel).text = "${getString(R.string.sender_bitrate)} : ${prefs.bitrateMbps} Mbit/s"
        for (id in intArrayOf(R.id.zoomSeek, R.id.offsetXSeek, R.id.offsetYSeek, R.id.zoomLabel, R.id.offsetXLabel, R.id.offsetYLabel)) {
            findViewById<View>(id).isEnabled = enabled
            findViewById<View>(id).alpha = if (enabled) 1f else 0.4f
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
            senderStatus.text = "Démarrage…"
            // Mode discret : l'application disparaît du casque, le joueur ne voit que son jeu ou sa vidéo.
            finishAndRemoveTask()
        } else {
            Toast.makeText(this, R.string.projection_denied, Toast.LENGTH_LONG).show()
        }
    }

    private fun renderSenderState(text: String?) {
        val running = CaptureService.isRunning
        senderButton.setText(if (running) R.string.sender_stop else R.string.sender_start)
        senderStatus.text = text ?: getString(R.string.sender_idle)
    }

    // ---------------- Récepteur ----------------

    private fun setupReceiverControls() {
        val auto = findViewById<CheckBox>(R.id.autoConnect)
        auto.isChecked = prefs.autoConnect
        auto.setOnCheckedChangeListener { _, c -> prefs.autoConnect = c }

        findViewById<Button>(R.id.forgetPaired).setOnClickListener {
            prefs.pairedSenderId = null
            prefs.pairedSenderName = null
            updatePairedInfo()
            refreshSenders()
        }
        updatePairedInfo()

        val ip = findViewById<EditText>(R.id.manualIp)
        ip.setText(prefs.lastManualIp)
        findViewById<Button>(R.id.openHotspot).setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
            } catch (e: Exception) {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }
        findViewById<Button>(R.id.manualConnect).setOnClickListener {
            val raw = ip.text.toString().trim()
            if (raw.isEmpty()) return@setOnClickListener
            val host = raw.substringBefore(':')
            val port = raw.substringAfter(':', "").toIntOrNull() ?: Protocol.DEFAULT_PORT
            prefs.lastManualIp = raw
            openReceiver(null, host, port)
        }
    }

    private fun startScanning() {
        if (scanner != null) return
        receiverStatus.setText(R.string.receiver_searching)
        updateDirectInfo()
        scanner = NsdScanner(this) { list -> nsdSenders = list; refreshSenders() }.also { it.start() }
        beaconListener = BeaconListener(this) { s ->
            runOnUiThread {
                val key = s.id ?: s.host
                val isNew = key !in beaconSenders
                beaconSenders[key] = s
                beaconSeenAt[key] = System.currentTimeMillis()
                if (isNew) refreshSenders()
            }
        }.also { it.start() }
        ui.postDelayed(pruneTick, 3000)
    }

    private fun stopScanning() {
        ui.removeCallbacks(pruneTick)
        scanner?.stop()
        scanner = null
        beaconListener?.stop()
        beaconListener = null
    }

    /** Fusionne les casques trouvés par mDNS et par balise (même casque = même code), sans les casques disparus. */
    private fun refreshSenders() {
        val now = System.currentTimeMillis()
        beaconSeenAt.entries.removeAll { (key, t) ->
            (now - t > BEACON_EXPIRY_MS).also { gone -> if (gone) beaconSenders.remove(key) }
        }
        val out = LinkedHashMap<String, NsdScanner.Sender>()
        for (s in nsdSenders + beaconSenders.values) out.putIfAbsent(s.id ?: s.host, s)
        renderSenders(out.values.toList())
    }

    private fun updatePairedInfo() {
        val id = prefs.pairedSenderId
        findViewById<TextView>(R.id.pairedInfo).text =
            if (id == null) getString(R.string.paired_none)
            else getString(R.string.paired_with, prefs.pairedSenderName ?: "Casque", id)
        findViewById<View>(R.id.forgetPaired).visibility = if (id == null) View.GONE else View.VISIBLE
        findViewById<TextView>(R.id.tabletCode).text = getString(R.string.tablet_code, prefs.deviceId)
    }

    private fun updateDirectInfo() {
        val ips = Permissions.localIpv4Addresses()
        findViewById<TextView>(R.id.directIp).text =
            if (ips.isEmpty()) getString(R.string.direct_no_ip) else getString(R.string.direct_ip, ips.joinToString(", "))
    }

    private fun renderSenders(list: List<NsdScanner.Sender>) {
        senderList.removeAllViews()
        val paired = prefs.pairedSenderId
        receiverStatus.setText(
            when {
                list.isEmpty() -> R.string.receiver_searching
                paired == null -> R.string.receiver_found_pair
                else -> R.string.receiver_found
            }
        )
        for (s in list) {
            val b = Button(ContextThemeWrapper(this, R.style.GhostButton), null, 0)
            b.setBackgroundResource(R.drawable.btn_ghost)
            b.setTextColor(getColor(R.color.text_primary))
            val star = if (s.id != null && s.id == paired) "★ " else ""
            val code = if (s.id != null) " · code ${s.id}" else ""
            b.text = "$star${s.name}$code\n${s.host}:${s.port}"
            b.isAllCaps = false
            b.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (10 * resources.displayMetrics.density).toInt() }
            b.setOnClickListener {
                // Toucher un casque l'associe à cette tablette (choix explicite, mémorisé).
                if (s.id != null) {
                    prefs.pairedSenderId = s.id
                    prefs.pairedSenderName = s.name
                    updatePairedInfo()
                }
                openReceiver(s)
            }
            senderList.addView(b)
        }
        // Connexion automatique UNIQUEMENT au casque associé. Avant : « le premier trouvé »,
        // donc avec deux casques chaque tablette prenait l'un ou l'autre au hasard.
        if (prefs.autoConnect && !autoLaunched && paired != null) {
            list.firstOrNull { it.id == paired }?.let {
                autoLaunched = true
                openReceiver(it)
            }
        }
    }

    private fun openReceiver(s: NsdScanner.Sender) = openReceiver(s.name, s.host, s.port, s.id)

    private fun openReceiver(name: String?, host: String, port: Int, id: String? = null) {
        if (name != null) prefs.lastSenderName = name
        startActivity(
            Intent(this, ReceiverActivity::class.java)
                .putExtra(ReceiverActivity.EXTRA_NAME, name)
                .putExtra(ReceiverActivity.EXTRA_ID, id)
                .putExtra(ReceiverActivity.EXTRA_HOST, host)
                .putExtra(ReceiverActivity.EXTRA_PORT, port)
        )
    }

    companion object {
        private const val REQ_PROJECTION = 2001
        private const val REQ_DIRECT = 2002
        const val EXTRA_AUTOSTART = "autostart"
        private const val BEACON_EXPIRY_MS = 8000L
    }
}
