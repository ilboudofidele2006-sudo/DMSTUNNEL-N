package com.dms.tunnel

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val titre = TextView(this)
        titre.text = "DMS TUNNEL"
        titre.textSize = 32f
        titre.gravity = Gravity.CENTER

        val bouton = Button(this)
        bouton.text = "Connecter"
        bouton.setOnClickListener {
            titre.text = "Test réussi"
        }

        val ecran = LinearLayout(this)
        ecran.orientation = LinearLayout.VERTICAL
        ecran.gravity = Gravity.CENTER
        ecran.addView(titre)
        ecran.addView(bouton)

        setContentView(ecran)
    }
}