package com.dms.tunnel

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private var lienChoisi = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        val titre = TextView(this)
        titre.text = "DMS TUNNEL"
        titre.textSize = 32f
        titre.gravity = Gravity.CENTER

        val lien = EditText(this)
        lien.hint = "Collez votre lien vless:// ou vmess://"
        lien.maxLines = 4

        val etat = TextView(this)
        etat.gravity = Gravity.CENTER

        val connecter = Button(this)
        connecter.text = "Connecter"
        connecter.setOnClickListener {
            lienChoisi = lien.text.toString().trim()
            val info = decrire(lienChoisi)
            etat.text = info
            if (info.startsWith("VMess") || info.startsWith("VLESS")) {
                val demande = VpnService.prepare(this)
                if (demande != null) startActivityForResult(demande, 1) else lancer()
            }
        }

        val couper = Button(this)
        couper.text = "Déconnecter"
        couper.setOnClickListener {
            startService(Intent(this, Tunnel::class.java))
            etat.text = "Déconnecté"
        }

        val ecran = LinearLayout(this)
        ecran.orientation = LinearLayout.VERTICAL
        ecran.gravity = Gravity.CENTER
        ecran.fitsSystemWindows = true
        for (vue in listOf(titre, lien, connecter, couper, etat)) ecran.addView(vue)
        setContentView(ecran)
    }

    private fun lancer() {
        startService(Intent(this, Tunnel::class.java).putExtra("lien", lienChoisi))
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1 && resultCode == RESULT_OK) lancer()
    }
}
