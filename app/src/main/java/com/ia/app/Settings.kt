package com.ia.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var name: String
        get() = prefs.getString("name", "Nova")!!
        set(value) = prefs.edit().putString("name", value).apply()

    var personality: String
        get() = prefs.getString("personality", "Cercana, curiosa y honesta")!!
        set(value) = prefs.edit().putString("personality", value).apply()

    var model: String
        get() = prefs.getString("model", "gemini-flash-latest")!!
        set(value) = prefs.edit().putString("model", value).apply()

    var mode: String
        get() = prefs.getString("mode", "auto")!!
        set(value) = prefs.edit().putString("mode", value).apply()

    var localModel: String
        get() = prefs.getString("localModel", "")!!
        set(value) = prefs.edit().putString("localModel", value).apply()

    var speak: Boolean
        get() = prefs.getBoolean("speak", false)
        set(value) = prefs.edit().putBoolean("speak", value).apply()

    var topics: Set<String>
        get() = prefs.getStringSet("topics", emptySet())!!.toSet()
        set(value) = prefs.edit().putStringSet("topics", value).apply()

    var token: String
        get() = runCatching {
            val data = Base64.decode(prefs.getString("token", "")!!, Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data.copyOfRange(0, 12)))
            String(cipher.doFinal(data.copyOfRange(12, data.size)))
        }.getOrDefault("")
        set(value) {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key())
            val data = cipher.iv + cipher.doFinal(value.toByteArray())
            prefs.edit().putString("token", Base64.encodeToString(data, Base64.NO_WRAP)).apply()
        }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey("token", null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder("token", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }
}
