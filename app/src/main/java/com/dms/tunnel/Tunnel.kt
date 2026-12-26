package com.dms.tunnel

import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.util.Base64
import android.widget.Toast
import libv2ray.CoreCallbackHandler
import libv2ray.CoreController
import libv2ray.Libv2ray
import org.json.JSONArray
import org.json.JSONObject

class Tunnel : VpnService() {
    companion object { @Volatile var actif = false; var debut = 0L }
    private var interfaceVpn: ParcelFileDescriptor? = null
    private var moteur: CoreController? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val lien = intent?.getStringExtra("lien")
        if (lien == null) {
            arreter()
            stopSelf()
        } else {
            Thread { demarrer(lien) }.start()
        }
        return START_NOT_STICKY
    }

    @Synchronized
    private fun demarrer(lien: String) {
        try {
            arreter()
            val config = configurer(lien)
            Libv2ray.initCoreEnv(filesDir.absolutePath, "")
            val vpn = Builder()
                .setSession("DMS TUNNEL")
                .setMtu(1500)
                .addAddress("10.10.0.1", 30)
                .addRoute("0.0.0.0", 0)
                .addDnsServer("1.1.1.1")
                .addDisallowedApplication(packageName)
                .establish() ?: error("VPN non autorisé")
            interfaceVpn = vpn
            val controle = Libv2ray.newCoreController(object : CoreCallbackHandler {
                override fun startup(): Long = 0
                override fun shutdown(): Long = 0
                override fun onEmitStatus(p0: Long, p1: String?): Long = 0
            })
            moteur = controle
            controle.startLoop(config, vpn.fd)
            actif = true
            debut = android.os.SystemClock.elapsedRealtime()
            message("Tunnel démarré")
        } catch (e: Exception) {
            arreter()
            message("Erreur : ${e.message}")
            stopSelf()
        }
    }

    private fun configurer(lien: String): String {
        val serveur: String
        val port: Int
        val identifiant: String
        val protocole: String
        val options = HashMap<String, String>()

        if (lien.startsWith("vmess://")) {
            val j = JSONObject(String(Base64.decode(lien.removePrefix("vmess://"), Base64.DEFAULT)))
            protocole = "vmess"
            serveur = j.getString("add")
            port = j.getInt("port")
            identifiant = j.getString("id")
            options["type"] = j.optString("net", "tcp")
            options["security"] = j.optString("tls")
            options["sni"] = j.optString("sni")
            options["host"] = j.optString("host")
            options["path"] = j.optString("path")
            options["serviceName"] = j.optString("path")
            options["chiffrement"] = j.optString("scy")
            options["alterId"] = j.optString("aid")
        } else {
            val u = Uri.parse(lien)
            protocole = "vless"
            serveur = u.host!!
            port = u.port
            identifiant = u.userInfo!!
            for (cle in u.queryParameterNames) options[cle] = u.getQueryParameter(cle) ?: ""
        }

        fun option(cle: String, defaut: String = "") = options[cle]?.ifEmpty { defaut } ?: defaut

        val utilisateur = JSONObject().put("id", identifiant)
        if (protocole == "vmess") {
            utilisateur.put("security", option("chiffrement", "auto"))
            utilisateur.put("alterId", option("alterId", "0").toInt())
        } else {
            utilisateur.put("encryption", option("encryption", "none"))
            utilisateur.put("flow", option("flow"))
        }

        val reseau = option("type", "tcp")
        val securite = option("security", "none")
        val flux = JSONObject().put("network", reseau).put("security", securite)
        val sni = option("sni", option("host", serveur))
        val chemin = option("path", "/")

        if (securite == "tls") {
            flux.put("tlsSettings", JSONObject()
                .put("serverName", sni)
                .put("fingerprint", option("fp", "chrome")))
        }
        if (securite == "reality") {
            flux.put("realitySettings", JSONObject()
                .put("serverName", sni)
                .put("fingerprint", option("fp", "chrome"))
                .put("publicKey", option("pbk"))
                .put("shortId", option("sid"))
                .put("spiderX", option("spx")))
        }
        when (reseau) {
            "ws", "xhttp", "httpupgrade" -> flux.put("${reseau}Settings",
                JSONObject().put("path", chemin).put("host", option("host")))
            "grpc" -> flux.put("grpcSettings",
                JSONObject().put("serviceName", option("serviceName")))
        }

        val sortie = JSONObject()
            .put("protocol", protocole)
            .put("settings", JSONObject().put("vnext", JSONArray().put(JSONObject()
                .put("address", serveur)
                .put("port", port)
                .put("users", JSONArray().put(utilisateur)))))
            .put("streamSettings", flux)

        val entree = JSONObject()
            .put("protocol", "tun")
            .put("settings", JSONObject().put("name", "xray0").put("MTU", 1500))

        return JSONObject()
            .put("inbounds", JSONArray().put(entree))
            .put("outbounds", JSONArray().put(sortie))
            .toString()
    }

    private fun message(texte: String) {
        noter(this, texte)
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(applicationContext, texte, Toast.LENGTH_LONG).show()
        }
    }

    @Synchronized
    private fun arreter() {
        try { moteur?.stopLoop() } catch (_: Exception) {}
        moteur = null
        actif = false
        try { interfaceVpn?.close() } catch (_: Exception) {}
        interfaceVpn = null
    }

    override fun onDestroy() {
        arreter()
        super.onDestroy()
    }
}
