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

        val bouton = Button(this)
        bouton.text = "Connecter"
        bouton.setOnClickListener {
            val texte = lien.text.toString().trim()
            val info = decrire(texte)
            etat.text = info
            if (info.startsWith("VMess") || info.startsWith("VLESS")) {
                val demande = VpnService.prepare(this)
                if (demande != null) startActivityForResult(demande, 1)
                else etat.text = "VPN déjà autorisé"
            }
        }

        val ecran = LinearLayout(this)
        ecran.orientation = LinearLayout.VERTICAL
        ecran.gravity = Gravity.CENTER
        ecran.fitsSystemWindows = true
        ecran.addView(titre)
        ecran.addView(lien)
        ecran.addView(bouton)
        ecran.addView(etat)

        setContentView(ecran)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1) {
            val message = if (resultCode == RESULT_OK) "VPN autorisé" else "Autorisation refusée"
            android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_LONG).show()
        }
    }
}
