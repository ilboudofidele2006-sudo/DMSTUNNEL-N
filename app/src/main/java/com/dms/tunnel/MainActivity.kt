package com.dms.tunnel

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.net.VpnService
import android.os.*
import android.view.Gravity
import android.view.View
import android.widget.*

class Rond(c: Context) : View(c) {
    var couleur = Color.GRAY
        set(v) { field = v; invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val x = width / 2f
        val y = height / 2f
        val r = minOf(x, y) * 0.9f
        p.style = Paint.Style.FILL
        p.color = couleur
        p.alpha = 60
        canvas.drawCircle(x, y, r, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = r * 0.07f
        p.strokeCap = Paint.Cap.ROUND
        p.alpha = 255
        canvas.drawCircle(x, y, r, p)
        val s = r * 0.35f
        canvas.drawArc(x - s, y - s, x + s, y + s, -60f, 300f, false, p)
        canvas.drawLine(x, y - s * 1.3f, x, y - s * 0.2f, p)
    }
}

class MainActivity : Activity() {
    private lateinit var rond: Rond
    private lateinit var etat: TextView
    private lateinit var fiche: TextView
    private val horloge = Handler(Looper.getMainLooper())
    private val reglages by lazy { getSharedPreferences("dms", MODE_PRIVATE) }
    private var lien = ""

    private val suivi = object : Runnable {
        override fun run() {
            if (Tunnel.actif) {
                val s = (SystemClock.elapsedRealtime() - Tunnel.debut) / 1000
                etat.text = "Connecté  %02d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60)
                rond.couleur = Color.rgb(34, 197, 94)
            } else {
                etat.text = "Déconnecté"
                rond.couleur = Color.rgb(56, 189, 248)
            }
            horloge.postDelayed(this, 500)
        }
    }

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()

    private fun texte(t: String, taille: Float) = TextView(this).apply {
        text = t
        textSize = taille
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lien = reglages.getString("lien", "") ?: ""

        val haut = LinearLayout(this)
        haut.gravity = Gravity.CENTER_VERTICAL
        val titre = texte("DMS TUNNEL", 26f)
        titre.gravity = Gravity.START
        haut.addView(titre, LinearLayout.LayoutParams(0, -2, 1f))
        val plus = texte("+", 36f)
        plus.setPadding(dp(16), 0, dp(16), 0)
        plus.setOnClickListener { importer() }
        haut.addView(plus)

        rond = Rond(this)
        rond.setOnClickListener { basculer() }
        etat = texte("", 20f)

        fiche = texte("", 16f)
        fiche.setPadding(dp(16), dp(16), dp(16), dp(16))
        fiche.background = GradientDrawable().apply {
            setColor(Color.rgb(30, 41, 59))
            cornerRadius = dp(20).toFloat()
        }

        val ecran = LinearLayout(this)
        ecran.orientation = LinearLayout.VERTICAL
        ecran.gravity = Gravity.CENTER_HORIZONTAL
        ecran.fitsSystemWindows = true
        ecran.setBackgroundColor(Color.rgb(15, 23, 42))
        val cadre = LinearLayout(this)
        cadre.orientation = LinearLayout.VERTICAL
        cadre.gravity = Gravity.CENTER_HORIZONTAL
        cadre.setPadding(dp(20), dp(12), dp(20), dp(12))
        cadre.addView(haut, -1, -2)
        cadre.addView(rond, dp(260), dp(260))
        cadre.addView(etat, -1, -2)
        val marge = LinearLayout.LayoutParams(-1, -2)
        marge.topMargin = dp(32)
        cadre.addView(fiche, marge)
        ecran.addView(cadre, -1, -1)
        setContentView(ecran)
        afficher()
    }

    override fun onResume() { super.onResume(); suivi.run() }
    override fun onPause() { horloge.removeCallbacks(suivi); super.onPause() }

    private fun afficher() {
        fiche.text = if (lien.isEmpty()) "Touchez + pour importer" else decrire(lien)
    }

    private fun basculer() {
        if (Tunnel.actif) {
            startService(Intent(this, Tunnel::class.java))
            return
        }
        if (lien.isEmpty()) { importer(); return }
        val demande = VpnService.prepare(this)
        if (demande != null) startActivityForResult(demande, 1) else lancer()
    }

    private fun lancer() {
        startService(Intent(this, Tunnel::class.java).putExtra("lien", lien))
    }

    private fun importer() {
        val champ = EditText(this)
        champ.hint = "vless:// ou vmess://"
        champ.maxLines = 4
        AlertDialog.Builder(this)
            .setTitle("Importer")
            .setView(champ)
            .setPositiveButton("Ajouter") { _, _ -> garder(champ.text.toString()) }
            .setNeutralButton("Fichier") { _, _ ->
                val choix = Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
                startActivityForResult(choix.addCategory(Intent.CATEGORY_OPENABLE), 2)
            }
            .setNegativeButton("Annuler", null)
            .show()
    }

    private fun garder(contenu: String) {
        val trouve = Regex("(vless|vmess)://\\S+").find(contenu)?.value
        if (trouve == null || decrire(trouve).startsWith("Lien")) {
            Toast.makeText(this, "Aucun lien valide", Toast.LENGTH_LONG).show()
            return
        }
        lien = trouve
        reglages.edit().putString("lien", lien).apply()
        afficher()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        if (requestCode == 1) lancer()
        if (requestCode == 2) data?.data?.let { uri ->
            val contenu = contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                val tampon = CharArray(100000)
                val n = it.read(tampon)
                if (n > 0) String(tampon, 0, n) else ""
            }
            garder(contenu ?: "")
        }
    }
}
package com.dms.tunnel

import android.app.Activity
import android.app.AlertDialog
import android.content.*
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.net.TrafficStats
import android.net.Uri
import android.net.VpnService
import android.os.*
import android.provider.Settings
import android.util.Base64
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.*

val OR = Color.rgb(201, 160, 99)
val VERT = Color.rgb(34, 224, 138)
val ROSE = Color.rgb(255, 77, 109)
val FOND = Color.rgb(8, 8, 10)
val CARTE = Color.rgb(18, 16, 13)

fun noter(c: Context, message: String) {
    val p = c.getSharedPreferences("dms", Context.MODE_PRIVATE)
    val heure = SimpleDateFormat("dd/MM HH:mm:ss", Locale.FRANCE).format(Date())
    val tout = "$heure  $message\n" + p.getString("journal", "")
    p.edit().putString("journal", tout.take(8000)).apply()
}

class Rond(c: Context) : View(c) {
    var couleur = ROSE
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val x = width / 2f
        val y = height / 2f
        val r = minOf(x, y) * 0.78f
        val onde = (SystemClock.uptimeMillis() % 2000) / 2000f
        p.color = couleur
        p.style = Paint.Style.FILL
        p.alpha = (60 * (1 - onde)).toInt()
        canvas.drawCircle(x, y, r * (1 + 0.25f * onde), p)
        p.alpha = 70
        canvas.drawCircle(x, y, r, p)
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = r * 0.06f
        p.alpha = 255
        canvas.drawCircle(x, y, r, p)
        val s = r * 0.35f
        canvas.drawArc(x - s, y - s, x + s, y + s, -60f, 300f, false, p)
        canvas.drawLine(x, y - s * 1.3f, x, y - s * 0.2f, p)
        postInvalidateDelayed(40)
    }
}

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("dms", MODE_PRIVATE) }
    private val horloge = Handler(Looper.getMainLooper())
    private lateinit var page: LinearLayout
    private lateinit var barre: LinearLayout
    private var onglet = 0
    private var rond: Rond? = null
    private var etat: TextView? = null
    private var stats: TextView? = null
    private var vuJournal = ""
    private var baseRecu = 0L
    private var baseEnvoi = 0L

    private val suivi = object : Runnable {
        override fun run() {
            compter()
            if (onglet == 0) actualiser()
            if (onglet == 2 && vuJournal != prefs.getString("journal", "")) montrer(2)
            horloge.postDelayed(this, 1000)
        }
    }

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    private fun accent() = prefs.getInt("accent", OR)
    private fun liens() = (prefs.getString("liens", null) ?: prefs.getString("lien", "")!!)
        .split("\n").filter { it.isNotBlank() }
    private fun actifLien() = prefs.getString("lien", "")!!

    private fun nom(l: String): String = try {
        if (l.startsWith("vmess://"))
            JSONObject(String(Base64.decode(l.drop(8), Base64.DEFAULT))).optString("ps", "VMess")
        else Uri.parse(l).fragment ?: "VLESS"
    } catch (e: Exception) { "Serveur" }

    private fun texte(t: String, taille: Float = 15f, couleur: Int = Color.WHITE) =
        TextView(this).apply {
            text = t
            textSize = taille * prefs.getFloat("echelle", 1f)
            setTextColor(couleur)
        }

    private fun forme(fond: Int, bord: Int) = GradientDrawable().apply {
        setColor(fond)
        setStroke(dp(1), bord)
        cornerRadius = dp(22).toFloat()
    }

    private fun carte(t: String, bord: Int = accent(), couleur: Int = Color.WHITE,
                      action: (() -> Unit)? = null) = texte(t, 16f, couleur).apply {
        background = forme(CARTE, bord)
        setPadding(dp(18), dp(16), dp(18), dp(16))
        if (action != null) setOnClickListener { action() }
    }

    private fun ajouter(v: View, haut: Int = 12) {
        val l = LinearLayout.LayoutParams(-1, -2)
        l.topMargin = dp(haut)
        page.addView(v, l)
    }

    private fun dialogue(titre: String, message: String) {
        AlertDialog.Builder(this).setTitle(titre).setMessage(message)
            .setPositiveButton("OK", null).show()
    }

    private fun taille(o: Long) = when {
        o < 1_000_000 -> "${o / 1000} Ko"
        o < 1_000_000_000 -> "%.1f Mo".format(o / 1e6)
        else -> "%.2f Go".format(o / 1e9)
    }

    private fun jour(recul: Int): String {
        val c = Calendar.getInstance()
        c.add(Calendar.DATE, -recul)
        return "j" + SimpleDateFormat("yyyyMMdd", Locale.US).format(c.time)
    }

    private fun octets() = TrafficStats.getUidRxBytes(Process.myUid()) +
        TrafficStats.getUidTxBytes(Process.myUid())

    private fun compter() {
        val total = octets()
        val avant = prefs.getLong("dernier", total)
        val delta = if (total >= avant) total - avant else total
        prefs.edit().putLong("dernier", total)
            .putLong(jour(0), prefs.getLong(jour(0), 0) + delta).apply()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        baseRecu = TrafficStats.getUidRxBytes(Process.myUid())
        baseEnvoi = TrafficStats.getUidTxBytes(Process.myUid())
        val racine = LinearLayout(this)
        racine.orientation = LinearLayout.VERTICAL
        racine.fitsSystemWindows = true
        racine.setBackgroundColor(FOND)
        page = LinearLayout(this)
        page.orientation = LinearLayout.VERTICAL
        page.setPadding(dp(16), dp(8), dp(16), dp(16))
        val defilement = ScrollView(this)
        defilement.addView(page)
        racine.addView(defilement, LinearLayout.LayoutParams(-1, 0, 1f))
        barre = LinearLayout(this)
        racine.addView(barre, -1, -2)
        setContentView(racine)
        montrer(0)
    }

    override fun onResume() { super.onResume(); suivi.run() }
    override fun onPause() { horloge.removeCallbacks(suivi); super.onPause() }

    private fun montrer(n: Int) {
        onglet = n
        page.removeAllViews()
        rond = null
        when (n) {
            0 -> accueil()
            1 -> serveurs()
            2 -> journal()
            else -> parametres()
        }
        barre.removeAllViews()
        listOf("⌂\nACCUEIL", "▤\nSERVEURS", "≡\nJOURNAL", "⚙\nPARAMÈTRES").forEachIndexed { i, t ->
            val b = texte(t, 12f, if (i == n) accent() else Color.GRAY)
            b.gravity = Gravity.CENTER
            b.setPadding(0, dp(8), 0, dp(8))
            b.setOnClickListener { montrer(i) }
            barre.addView(b, LinearLayout.LayoutParams(0, -2, 1f))
        }
    }

    private fun accueil() {
        val tete = LinearLayout(this)
        tete.gravity = Gravity.CENTER_VERTICAL
        tete.background = forme(CARTE, accent())
        tete.setPadding(dp(18), dp(10), dp(10), dp(10))
        tete.addView(texte("🛡 DMS TUNNEL\nVPN • RAPIDE • SÉCURISÉ", 18f),
            LinearLayout.LayoutParams(0, -2, 1f))
        val plus = texte("+", 32f)
        plus.setPadding(dp(18), 0, dp(18), 0)
        plus.setOnClickListener { importer() }
        tete.addView(plus)
        ajouter(tete, 0)
        val n = liens().size
        ajouter(texte(if (n == 0) "Aucune configuration : touchez + pour en ajouter"
            else "$n configuration(s) enregistrée(s)", 14f, Color.BLACK).apply {
            background = forme(Color.rgb(255, 196, 0), Color.TRANSPARENT)
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(10), dp(8), dp(10))
        })
        rond = Rond(this).apply { setOnClickListener { basculer() } }
        page.addView(rond, LinearLayout.LayoutParams(-1, dp(250)))
        etat = texte("", 20f).apply { gravity = Gravity.CENTER }
        ajouter(etat!!, 0)
        stats = carte("").apply { gravity = Gravity.CENTER }
        ajouter(stats!!)
        val l = actifLien()
        ajouter(carte(if (l.isEmpty()) "Configuration active\nAucune"
            else "Configuration active\n${nom(l)}\n${decrire(l)}") { montrer(1) })
        actualiser()
    }

    private fun actualiser() {
        val actif = Tunnel.actif
        rond?.couleur = if (actif) VERT else ROSE
        val s = if (actif) (SystemClock.elapsedRealtime() - Tunnel.debut) / 1000 else 0
        etat?.text = if (actif) "● Connecté\nAppuyez pour vous déconnecter"
            else "● Déconnecté\nAppuyez pour vous connecter"
        etat?.setTextColor(if (actif) VERT else ROSE)
        stats?.text = "Durée %02d:%02d:%02d\n↓ Reçu %s    ↑ Envoyé %s".format(
            s / 3600, s / 60 % 60, s % 60,
            taille(TrafficStats.getUidRxBytes(Process.myUid()) - baseRecu),
            taille(TrafficStats.getUidTxBytes(Process.myUid()) - baseEnvoi))
    }

    private fun basculer() {
        if (Tunnel.actif) {
            startService(Intent(this, Tunnel::class.java))
            noter(this, "Déconnexion demandée")
            return
        }
        if (actifLien().isEmpty()) { importer(); return }
        noter(this, "Connexion à ${nom(actifLien())}")
        val demande = VpnService.prepare(this)
        if (demande != null) startActivityForResult(demande, 1) else lancer()
    }

    private fun lancer() {
        baseRecu = TrafficStats.getUidRxBytes(Process.myUid())
        baseEnvoi = TrafficStats.getUidTxBytes(Process.myUid())
        startService(Intent(this, Tunnel::class.java).putExtra("lien", actifLien()))
    }

    private fun serveurs() {
        ajouter(texte("SERVEURS", 28f, accent()), 0)
        ajouter(texte("Touchez pour choisir, appui long pour supprimer", 14f, Color.GRAY), 0)
        val cartes = mutableListOf<Pair<String, TextView>>()
        ajouter(carte("⚡ TESTER LA LATENCE", couleur = accent()) {
            cartes.forEach { (l, v) -> tester(l, v) }
        })
        liens().forEach { l ->
            val choisi = l == actifLien()
            val v = carte(nom(l) + if (choisi) "   ✔ ACTIF" else "", if (choisi) VERT else accent()) {
                if (Tunnel.actif) dialogue("VPN actif", "Déconnectez-vous avant de changer.")
                else { prefs.edit().putString("lien", l).apply(); montrer(1) }
            }
            v.setOnLongClickListener {
                AlertDialog.Builder(this).setTitle("Supprimer ${nom(l)} ?")
                    .setPositiveButton("Supprimer") { _, _ ->
                        val reste = liens().filter { it != l }
                        val suivant = if (choisi) reste.firstOrNull() ?: "" else actifLien()
                        prefs.edit().putString("liens", reste.joinToString("\n"))
                            .putString("lien", suivant).apply()
                        montrer(1)
                    }.setNegativeButton("Annuler", null).show()
                true
            }
            cartes.add(l to v)
            ajouter(v)
        }
        ajouter(carte("+ Ajouter une configuration", VERT, VERT) { importer() })
    }

    private fun tester(l: String, v: TextView) {
        val info = decrire(l).split("\n")
        if (info.size < 3) return
        val hote = info[1].substringAfter(": ")
        val port = info[2].substringAfter(": ").toIntOrNull() ?: return
        v.text = "${nom(l)}\nTest en cours…"
        Thread {
            val resultat = try {
                val debut = SystemClock.elapsedRealtime()
                Socket().use { it.connect(InetSocketAddress(hote, port), 5000) }
                "${SystemClock.elapsedRealtime() - debut} ms"
            } catch (e: Exception) { "injoignable" }
            noter(this, "Latence ${nom(l)} : $resultat")
            runOnUiThread { v.text = "${nom(l)}\n$resultat" }
        }.start()
    }

    private fun copier(t: String) {
        val presse = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        presse.setPrimaryClip(ClipData.newPlainText("DMS TUNNEL", t))
        Toast.makeText(this, "Copié", Toast.LENGTH_SHORT).show()
    }

    private fun journal() {
        vuJournal = prefs.getString("journal", "")!!
        ajouter(texte("JOURNAL", 28f, accent()), 0)
        ajouter(carte("📋 COPIER", couleur = accent()) { copier(vuJournal) })
        ajouter(carte("🧹 EFFACER", ROSE, ROSE) {
            prefs.edit().remove("journal").apply()
            montrer(2)
        })
        ajouter(texte(vuJournal.ifEmpty { "Aucun événement pour le moment." }, 14f, Color.LTGRAY), 20)
    }

    private fun ouvrir(intent: Intent) {
        try { startActivity(intent) } catch (e: Exception) { dialogue("Impossible", "Écran non disponible.") }
    }

    private fun parametres() {
        ajouter(texte("Paramètres", 28f), 0)
        val id = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID) ?: "inconnu"
        fun ligne(t: String, action: () -> Unit) = ajouter(carte(t, action = action))
        ligne("⟳  Update\nVoir les nouvelles versions") {
            ouvrir(Intent(Intent.ACTION_VIEW,
                Uri.parse("https://github.com/ilboudofidele2006-sudo/DMSTUNNEL-N/actions")))
        }
        ligne("📖  Guide d'utilisation") {
            dialogue("Guide", "1. Touchez + et collez un lien VLESS ou VMess.\n" +
                "2. Choisissez-le dans Serveurs.\n3. Touchez le rond.\n" +
                "Il faut un forfait internet ou le Wi-Fi.")
        }
        ligne("🪪  Mon ID appareil\n$id • touchez pour copier") { copier(id) }
        ligne("👥  Revendeurs") { dialogue("Revendeurs", "Aucun revendeur pour le moment.") }
        ligne("🎨  Thème et texte") {
            val choix = arrayOf("Or", "Bleu", "Violet", "Texte petit", "Texte normal", "Texte grand")
            val couleurs = listOf(OR, Color.rgb(56, 189, 248), Color.rgb(167, 110, 255))
            AlertDialog.Builder(this).setItems(choix) { _, i ->
                if (i < 3) prefs.edit().putInt("accent", couleurs[i]).apply()
                else prefs.edit().putFloat("echelle", listOf(0.9f, 1f, 1.15f)[i - 3]).apply()
                montrer(3)
            }.show()
        }
        ligne("📊  Consommation\nAujourd'hui • 7 jours • 30 jours") {
            compter()
            fun somme(n: Int) = taille((0 until n).sumOf { prefs.getLong(jour(it), 0) })
            dialogue("Consommation (estimation)",
                "Aujourd'hui : ${somme(1)}\n7 jours : ${somme(7)}\n30 jours : ${somme(30)}")
        }
        ligne("≡  Journal détaillé") { montrer(2) }
        ligne("⚙  Réglages avancés\nVPN permanent et protection Android") {
            ouvrir(Intent("android.net.vpn.SETTINGS"))
        }
        ajouter(texte("DMS TUNNEL v1.0", 13f, Color.GRAY).apply { gravity = Gravity.CENTER })
    }

    private fun importer() {
        val champ = EditText(this)
        champ.hint = "vless:// ou vmess://"
        champ.maxLines = 4
        AlertDialog.Builder(this).setTitle("Ajouter").setView(champ)
            .setPositiveButton("Ajouter") { _, _ -> garder(champ.text.toString()) }
            .setNeutralButton("Fichier") { _, _ ->
                val choix = Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
                startActivityForResult(choix.addCategory(Intent.CATEGORY_OPENABLE), 2)
            }
            .setNegativeButton("Annuler", null).show()
    }

    private fun garder(contenu: String) {
        val trouves = Regex("(vless|vmess)://\\S+").findAll(contenu).map { it.value }
            .filter { !decrire(it).startsWith("Lien") }.toList()
        if (trouves.isEmpty()) {
            dialogue("Import", "Aucun lien valide.")
            return
        }
        val tous = (liens() + trouves).distinct()
        val choisi = if (Tunnel.actif) actifLien() else trouves.first()
        prefs.edit().putString("liens", tous.joinToString("\n")).putString("lien", choisi).apply()
        noter(this, "${trouves.size} configuration(s) importée(s)")
        montrer(onglet)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        if (requestCode == 1) lancer()
        if (requestCode == 2) data?.data?.let { uri ->
            val contenu = contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                val tampon = CharArray(100000)
                val n = it.read(tampon)
                if (n > 0) String(tampon, 0, n) else ""
            }
            garder(contenu ?: "")
        }
    }
}
