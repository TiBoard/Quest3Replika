package com.tiboard.quest3replika.discovery

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.WpsInfo
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pManager
import android.net.wifi.p2p.nsd.WifiP2pDnsSdServiceInfo
import android.net.wifi.p2p.nsd.WifiP2pDnsSdServiceRequest
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.net.InetAddress
import java.net.NetworkInterface
import java.security.MessageDigest

/**
 * Lien Wi-Fi Direct tablette <-> casque, seul mode de connexion de l'application.
 *
 *  - Tablette : crée TOUJOURS le même groupe, « DIRECT-QR-<code de la tablette> », avec un mot de passe
 *    déduit de ce code et son canal 5 GHz. Elle annonce son code par un service Wi-Fi Direct (DNS-SD).
 *  - Casque : la première fois, l'utilisateur touche le nom de sa tablette ; le casque mémorise son CODE
 *    (pas son adresse matérielle, qui change à chaque redémarrage sur Android récent) et rejoint ensuite
 *    le groupe tout seul avec le nom et le mot de passe connus, sans invitation à accepter sur la tablette.
 *
 * Avant (1.3.0) : nom de groupe tiré au hasard à chaque création et casque attaché à l'adresse matérielle,
 * donc après un redémarrage le casque ne retrouvait plus sa tablette.
 */
object WifiDirect {
    const val GROUP_OWNER_IP = "192.168.49.1"
    /** Sous-réseau des appareils reliés par Wi-Fi Direct (Android). */
    const val P2P_SUBNET = "192.168.49."

    private const val NAME_PREFIX = "DIRECT-QR-"
    private const val SD_INSTANCE = "Quest3Replika"
    private const val SD_TYPE = "_q3r._tcp"
    private const val RETRY_MS = 8000L

    /** Fréquences (MHz) des canaux 5 GHz sans radar : 36, 40, 44, 48. */
    private val CHANNELS = intArrayOf(5180, 5200, 5220, 5240)

    /** Une tablette visible depuis le casque. [code] null = vue seulement comme appareil (sans son service). */
    data class Tablet(val code: String?, val label: String, val address: String)

    private var manager: WifiP2pManager? = null
    private var channel: WifiP2pManager.Channel? = null
    private var receiver: BroadcastReceiver? = null
    private val main = Handler(Looper.getMainLooper())

    private var host = false
    private var hostCode: String? = null
    private var hostChannel = 0

    /** Casque : code de la tablette à rejoindre (null = pas encore choisie). */
    private var wantedCode: String? = null
    private var joining = false
    private val found = LinkedHashMap<String, Tablet>()

    @Volatile var connected = false
        private set
    @Volatile var status: String? = null
        private set
    var listener: ((String) -> Unit)? = null
    /** Casque : liste des tablettes visibles (pour le premier choix). */
    var onTablets: ((List<Tablet>) -> Unit)? = null
    /** Casque : code de la tablette rejointe (à mémoriser). */
    var onJoined: ((String) -> Unit)? = null

    fun networkName(code: String) = NAME_PREFIX + code

    /** Mot de passe du groupe, déduit du code de la tablette (le casque le recalcule sans échange). */
    fun passphrase(code: String): String {
        val d = MessageDigest.getInstance("SHA-256").digest("Quest3Replika|$code".toByteArray())
        return "q3r" + d.take(8).joinToString("") { "%02x".format(it) }
    }

    fun codeFromNetworkName(name: String?): String? =
        name?.takeIf { it.startsWith(NAME_PREFIX) }?.removePrefix(NAME_PREFIX)?.takeIf { it.isNotBlank() }

    fun isSupported(context: Context): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI_DIRECT)

    fun neededPermission(): String =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.NEARBY_WIFI_DEVICES else Manifest.permission.ACCESS_FINE_LOCATION

    fun hasPermission(context: Context): Boolean =
        context.checkSelfPermission(neededPermission()) == PackageManager.PERMISSION_GRANTED

    fun requestPermission(activity: Activity, code: Int) {
        activity.requestPermissions(arrayOf(neededPermission()), code)
    }

    private fun say(text: String) {
        status = text
        main.post { listener?.invoke(text) }
    }

    private fun init(context: Context): Boolean {
        val ctx = context.applicationContext
        if (manager == null) manager = ctx.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
        val m = manager ?: return false
        if (channel == null) channel = m.initialize(ctx, Looper.getMainLooper(), null)
        if (receiver == null) {
            receiver = object : BroadcastReceiver() {
                override fun onReceive(c: Context, i: Intent) = onEvent(i.action)
            }
            val f = IntentFilter().apply {
                addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
            }
            if (Build.VERSION.SDK_INT >= 33) ctx.registerReceiver(receiver, f, Context.RECEIVER_NOT_EXPORTED)
            else ctx.registerReceiver(receiver, f)
        }
        return channel != null
    }

    // ======================= Tablette =======================

    /**
     * Crée (ou garde) le groupe de cette tablette. Appelé à chaque ouverture de l'appli :
     * si le groupe existe déjà avec le bon nom, on n'y touche pas (le casque reste connecté).
     */
    @SuppressLint("MissingPermission")
    fun startHost(context: Context, code: String, channelIndex: Int) {
        if (!isSupported(context)) return say("Wi-Fi Direct non disponible sur cet appareil.")
        if (Build.VERSION.SDK_INT < 29) return say("Android 10 ou plus récent est nécessaire pour le lien direct.")
        if (!init(context)) return say("Wi-Fi Direct indisponible.")
        host = true
        hostCode = code
        hostChannel = channelIndex
        val m = manager!!
        val ch = channel!!
        m.requestGroupInfo(ch) { g ->
            if (g != null && g.isGroupOwner && g.networkName == networkName(code)) {
                advertise()
                refreshHost()
            } else {
                say("Création du lien Wi-Fi Direct…")
                m.removeGroup(ch, object : WifiP2pManager.ActionListener {
                    override fun onSuccess() = createGroup()
                    override fun onFailure(reason: Int) = createGroup()
                })
            }
        }
    }

    @SuppressLint("MissingPermission", "NewApi")
    private fun createGroup(attempt: Int = 0) {
        val m = manager ?: return
        val ch = channel ?: return
        val code = hostCode ?: return
        val b = WifiP2pConfig.Builder()
            .setNetworkName(networkName(code))
            .setPassphrase(passphrase(code))
        // 1er essai sur le canal propre à cette tablette ; si refusé, bande 5 GHz libre, puis automatique.
        when (attempt) {
            0 -> b.setGroupOperatingFrequency(CHANNELS[hostChannel.coerceIn(0, 3)])
            1 -> b.setGroupOperatingBand(WifiP2pConfig.GROUP_OWNER_BAND_5GHZ)
        }
        m.createGroup(ch, b.build(), object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                advertise()
                main.postDelayed({ refreshHost() }, 800)
            }

            override fun onFailure(reason: Int) {
                if (attempt < 2) main.postDelayed({ createGroup(attempt + 1) }, 500)
                else {
                    say("Échec du lien Wi-Fi Direct (code $reason). Activez le Wi-Fi ; nouvel essai…")
                    main.postDelayed({ if (host) createGroup(0) }, RETRY_MS)
                }
            }
        })
    }

    /** Annonce le code de la tablette, pour que le casque l'affiche et sache quel groupe rejoindre. */
    @SuppressLint("MissingPermission")
    private fun advertise() {
        val m = manager ?: return
        val ch = channel ?: return
        val code = hostCode ?: return
        val info = WifiP2pDnsSdServiceInfo.newInstance(SD_INSTANCE, SD_TYPE, mapOf("c" to code))
        m.clearLocalServices(ch, object : WifiP2pManager.ActionListener {
            override fun onSuccess() = m.addLocalService(ch, info, null)
            override fun onFailure(reason: Int) = m.addLocalService(ch, info, null)
        })
        // Reste visible (écoute) pour la recherche de service du casque.
        m.discoverPeers(ch, null)
    }

    @SuppressLint("MissingPermission")
    private fun refreshHost() {
        val m = manager ?: return
        val ch = channel ?: return
        m.requestGroupInfo(ch) { g ->
            val n = g?.clientList?.size ?: 0
            connected = n > 0
            say(
                when {
                    g == null -> "Lien Wi-Fi Direct en cours de création…"
                    n == 0 -> "Lien Wi-Fi Direct prêt · en attente d'un casque"
                    else -> "Lien Wi-Fi Direct actif"
                }
            )
        }
    }

    // ======================= Casque =======================

    /**
     * Démarre côté casque. [code] = tablette mémorisée : on la rejoint tout seul (et on réessaie tant
     * qu'elle n'est pas là). null : on cherche les tablettes pour le premier choix.
     */
    @SuppressLint("MissingPermission")
    fun startClient(context: Context, code: String?) {
        if (!isSupported(context)) return say("Wi-Fi Direct non disponible sur cet appareil.")
        if (Build.VERSION.SDK_INT < 29) return say("Android 10 ou plus récent est nécessaire pour le lien direct.")
        if (!init(context)) return say("Wi-Fi Direct indisponible.")
        host = false
        wantedCode = code
        main.removeCallbacks(clientTick)
        if (code == null) {
            found.clear()
            onTablets?.invoke(emptyList())
            say("Recherche des tablettes en Wi-Fi Direct…")
            startServiceDiscovery()
        }
        clientTick.run()
    }

    /** Casque : vérifie le lien et le refait si besoin, toutes les quelques secondes. */
    private val clientTick = object : Runnable {
        override fun run() {
            if (host) return
            val code = wantedCode
            if (code != null) checkAndJoin(code) else rediscover()
            main.postDelayed(this, RETRY_MS)
        }
    }

    fun stopClient() {
        main.removeCallbacks(clientTick)
        val m = manager ?: return
        val ch = channel ?: return
        m.stopPeerDiscovery(ch, null)
        m.clearServiceRequests(ch, null)
    }

    @SuppressLint("MissingPermission")
    private fun checkAndJoin(code: String) {
        val m = manager ?: return
        val ch = channel ?: return
        m.requestGroupInfo(ch) { g ->
            val name = networkName(code)
            when {
                g != null && !g.isGroupOwner && g.networkName == name -> {
                    joining = false
                    connected = true
                    say("Connecté à Tablette $code")
                    onJoined?.invoke(code)
                }
                joining -> {}
                else -> {
                    connected = false
                    say("Connexion à Tablette $code…")
                    if (g != null) {
                        // Relié à un autre groupe : on le quitte d'abord.
                        m.removeGroup(ch, object : WifiP2pManager.ActionListener {
                            override fun onSuccess() = join(code)
                            override fun onFailure(reason: Int) = join(code)
                        })
                    } else {
                        join(code)
                    }
                }
            }
        }
    }

    /** Rejoint le groupe de la tablette avec son nom et son mot de passe : aucune invitation à accepter. */
    @SuppressLint("MissingPermission", "NewApi")
    private fun join(code: String) {
        val m = manager ?: return
        val ch = channel ?: return
        joining = true
        val cfg = WifiP2pConfig.Builder()
            .setNetworkName(networkName(code))
            .setPassphrase(passphrase(code))
            .build()
        m.connect(ch, cfg, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                // Le résultat arrive par WIFI_P2P_CONNECTION_CHANGED ; garde-fou si rien ne vient.
                main.postDelayed({ joining = false }, RETRY_MS * 2)
            }

            override fun onFailure(reason: Int) {
                joining = false
                say("Tablette $code introuvable pour l'instant (allumée, appli ouverte ?). Nouvel essai…")
            }
        })
    }

    @SuppressLint("MissingPermission")
    private fun startServiceDiscovery() {
        val m = manager ?: return
        val ch = channel ?: return
        m.setDnsSdResponseListeners(
            ch,
            { _, _, _ -> },
            { _, record, dev ->
                val code = record?.get("c")
                if (code != null && dev != null) addTablet(Tablet(code, "Tablette $code", dev.deviceAddress))
            },
        )
        m.clearServiceRequests(ch, object : WifiP2pManager.ActionListener {
            override fun onSuccess() = m.addServiceRequest(ch, WifiP2pDnsSdServiceRequest.newInstance(), null)
            override fun onFailure(reason: Int) = m.addServiceRequest(ch, WifiP2pDnsSdServiceRequest.newInstance(), null)
        })
    }

    @SuppressLint("MissingPermission")
    private fun rediscover() {
        val m = manager ?: return
        val ch = channel ?: return
        m.discoverPeers(ch, null)
        m.discoverServices(ch, null)
    }

    private fun addTablet(t: Tablet) {
        // Un appareil vu d'abord sans son code est remplacé par sa version avec code.
        val prev = found[t.address]
        if (prev != null && prev.code != null && t.code == null) return
        found[t.address] = t
        main.post { onTablets?.invoke(found.values.toList()) }
    }

    /** Casque : l'utilisateur a touché une tablette dans la liste. */
    @SuppressLint("MissingPermission")
    fun choose(t: Tablet) {
        val code = t.code
        if (code != null) {
            wantedCode = code
            onJoined?.invoke(code)
            stopDiscoveryOnly()
            checkAndJoin(code)
            return
        }
        // Tablette vue sans son code (service pas encore reçu) : invitation classique, une seule fois.
        val m = manager ?: return
        val ch = channel ?: return
        say("Connexion à « ${t.label} »… (acceptez l'invitation sur la tablette)")
        val cfg = WifiP2pConfig().apply {
            deviceAddress = t.address
            wps.setup = WpsInfo.PBC
            groupOwnerIntent = 0
        }
        m.connect(ch, cfg, null)
    }

    private fun stopDiscoveryOnly() {
        val m = manager ?: return
        val ch = channel ?: return
        m.clearServiceRequests(ch, null)
    }

    @SuppressLint("MissingPermission")
    private fun onEvent(action: String?) {
        val m = manager ?: return
        val ch = channel ?: return
        when (action) {
            WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> {
                if (host) refreshHost()
                else if (wantedCode == null) m.requestPeers(ch) { list ->
                    for (d in list.deviceList) if (d.isGroupOwner) addTablet(Tablet(null, label(d), d.deviceAddress))
                }
            }

            WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                if (host) return refreshHost()
                m.requestGroupInfo(ch) { g ->
                    if (g != null && !g.isGroupOwner) {
                        joining = false
                        val code = codeFromNetworkName(g.networkName)
                        if (code != null && (wantedCode == null || wantedCode == code)) {
                            wantedCode = code
                            connected = true
                            stopDiscoveryOnly()
                            say("Connecté à Tablette $code")
                            onJoined?.invoke(code)
                        }
                    } else if (g == null && connected) {
                        connected = false
                        wantedCode?.let { say("Lien perdu avec Tablette $it. Reconnexion…") }
                    }
                }
            }
        }
    }

    private fun label(dev: WifiP2pDevice): String = "${dev.deviceName} (${dev.deviceAddress.takeLast(5).uppercase()})"

    /** Adresses de diffusion de l'interface Wi-Fi Direct (p2p-*), pour la balise du casque. */
    fun broadcastTargets(): List<InetAddress> {
        val out = ArrayList<InetAddress>()
        try {
            for (ni in NetworkInterface.getNetworkInterfaces()) {
                if (!ni.name.startsWith("p2p")) continue
                for (ia in ni.interfaceAddresses) ia.broadcast?.let { out += it }
            }
            out += InetAddress.getByName(GROUP_OWNER_IP)
        } catch (_: Exception) {
        }
        return out
    }
}
