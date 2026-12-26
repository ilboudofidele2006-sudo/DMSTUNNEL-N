package com.dms.tunnel

import android.net.Uri
import android.util.Base64
import org.json.JSONObject

fun decrire(lien: String): String {
    return try {
        when {
            lien.startsWith("vmess://") -> {
                val code = lien.removePrefix("vmess://")
                val json = JSONObject(String(Base64.decode(code, Base64.DEFAULT)))
                val serveur = json.getString("add")
                val port = json.getString("port")
                "VMess\nServeur : $serveur\nPort : $port"
            }
            lien.startsWith("vless://") -> {
                val uri = Uri.parse(lien)
                val serveur = requireNotNull(uri.host)
                require(uri.port > 0 && !uri.userInfo.isNullOrEmpty())
                "VLESS\nServeur : $serveur\nPort : ${uri.port}"
            }
            else -> "Lien non reconnu"
        }
    } catch (e: Exception) {
        "Lien incomplet ou invalide"
    }
}
