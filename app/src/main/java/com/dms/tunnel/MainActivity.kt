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
