package com.tiboard.quest3replika.common

import android.content.Context
import android.content.SharedPreferences
import android.graphics.RectF
import android.os.Build

/** Réglages persistants de l'application (version simplifiée : Wi-Fi Direct uniquement, aucun réglage d'image). */
class Prefs(context: Context) {
    val sp: SharedPreferences = context.applicationContext.getSharedPreferences("quest3replika", Context.MODE_PRIVATE)

    /**
     * Mode de l'appareil : détecté tout seul (casque Meta Quest = émetteur, sinon récepteur).
     * Une valeur enregistrée (appui long sur le logo, ou script de captures) reste prioritaire.
     */
    var mode: String
        get() = sp.getString(KEY_MODE, null) ?: detectedMode()
        set(v) = sp.edit().putString(KEY_MODE, v).apply()

    /** Débit vidéo fixe (Mbit/s). */
    val bitrateMbps: Int get() = 5

    /** Code unique et stable de cet appareil (4 caractères), tiré au hasard une fois pour toutes. */
    val deviceId: String
        get() {
            sp.getString(KEY_DEVICE_ID, null)?.let { return it }
            val chars = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
            val id = (1..4).map { chars.random() }.joinToString("")
            sp.edit().putString(KEY_DEVICE_ID, id).apply()
            return id
        }

    /** Nom de ce casque affiché sur les tablettes (par défaut « Casque <code> »). */
    var headsetName: String
        get() = sp.getString(KEY_HEADSET_NAME, null)?.takeIf { it.isNotBlank() } ?: "Casque $deviceId"
        set(v) = sp.edit().putString(KEY_HEADSET_NAME, v.replace('|', ' ').trim().take(30)).apply()

    /** Nom de cette tablette, transmis au casque à la connexion. */
    val tabletName: String get() = "Tablette $deviceId"

    /** Casque (émetteur) : code de la tablette associée, rejointe automatiquement en Wi-Fi Direct. */
    var pairedTabletCode: String?
        get() = sp.getString(KEY_PAIRED_TABLET, null)
        set(v) = sp.edit().putString(KEY_PAIRED_TABLET, v).apply()

    /** Casque associé à cette tablette : la tablette ne se connecte automatiquement qu'à lui. */
    var pairedSenderId: String?
        get() = sp.getString(KEY_PAIRED_ID, null)
        set(v) = sp.edit().putString(KEY_PAIRED_ID, v).apply()

    var pairedSenderName: String?
        get() = sp.getString(KEY_PAIRED_NAME, null)
        set(v) = sp.edit().putString(KEY_PAIRED_NAME, v).apply()

    /** Canal 5 GHz du lien direct de cette tablette (0..3 = canaux 36, 40, 44, 48). Choisi au hasard une fois. */
    var directChannel: Int
        get() {
            if (!sp.contains("direct_channel")) sp.edit().putInt("direct_channel", (0..3).random()).apply()
            return sp.getInt("direct_channel", 0).coerceIn(0, 3)
        }
        set(v) = sp.edit().putInt("direct_channel", v.coerceIn(0, 3)).apply()

    /** true : l'image remplit la tablette en 16:9 (haut/bas coupés) ; false : image entière avec bandes noires. */
    var fillMode: Boolean
        get() = sp.getBoolean(KEY_FILL, true)
        set(v) = sp.edit().putBoolean(KEY_FILL, v).apply()

    /** Zone source (fractions de l'image capturée, origine en haut à gauche) et zone de destination dans la sortie. */
    data class Frame(val src: RectF, val dst: RectF)

    /**
     * Calcule le cadrage de la vidéo de sortie, toujours en paysage ([outAspect], 16:9 par défaut).
     *  - image entière, centrée ;
     *  - « remplir » : la fenêtre source prend le ratio de la sortie (on coupe en haut/bas ou sur les côtés) ;
     *  - « tout voir » : la fenêtre garde son ratio et s'affiche centrée avec des bandes noires.
     */
    fun frame(capW: Int, capH: Int, outAspect: Float): Frame {
        val base = RectF(0f, 0f, 1f, 1f)
        var w = base.width()
        var h = base.height()
        var dst = RectF(0f, 0f, 1f, 1f)
        val a = (w * capW) / (h * capH)
        if (fillMode) {
            if (a < outAspect) h = w * capW / (outAspect * capH) else w = h * capH * outAspect / capW
        } else if (a >= outAspect) {
            val dh = outAspect / a
            dst = RectF(0f, (1f - dh) / 2f, 1f, (1f + dh) / 2f)
        } else {
            val dw = a / outAspect
            dst = RectF((1f - dw) / 2f, 0f, (1f + dw) / 2f, 1f)
        }
        val cx = base.centerX()
        val cy = base.centerY()
        return Frame(RectF(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f), dst)
    }

    private fun detectedMode(): String {
        val id = (Build.MANUFACTURER + " " + Build.BRAND + " " + Build.MODEL).lowercase()
        return if ("oculus" in id || "quest" in id || id.startsWith("meta")) MODE_SENDER else MODE_RECEIVER
    }

    companion object {
        const val MODE_SENDER = "sender"
        const val MODE_RECEIVER = "receiver"

        const val KEY_MODE = "mode"
        const val KEY_FILL = "fill_mode"
        const val KEY_DEVICE_ID = "device_id"
        const val KEY_HEADSET_NAME = "headset_name"
        const val KEY_PAIRED_ID = "paired_sender_id"
        const val KEY_PAIRED_NAME = "paired_sender_name"
        const val KEY_PAIRED_TABLET = "paired_tablet_code"
    }
}
