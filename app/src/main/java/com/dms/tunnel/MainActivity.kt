package com.dms.tunnel

import android.app.Activity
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
        bouton.text = "Vérifier le lien"
        bouton.setOnClickListener {
            val texte = lien.text.toString().trim()
            etat.text = when {
                texte.startsWith("vless://") -> "Lien VLESS détecté"
                texte.startsWith("vmess://") -> "Lien VMess détecté"
                else -> "Lien non reconnu"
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
}
