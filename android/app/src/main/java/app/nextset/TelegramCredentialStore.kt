package app.nextset

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal object TelegramCredentialStore {
    private const val alias = "next_set_telegram_credential_v1"
    private const val legacyEntry = "relay_key"
    private const val legacyOrigin = "https://reptrack-telegram-relay-staging.iaprotiv3.workers.dev"

    @Synchronized
    fun load(preferences: SharedPreferences, origin: String): String? {
        migrate(preferences)
        if (origin.isEmpty()) return null
        val entries = preferences.getString(entry(origin), null)?.split(':', limit = 2) ?: return null
        val decoder = Base64.getDecoder()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(create = false), GCMParameterSpec(128, decoder.decode(entries[0])))
        cipher.updateAAD(origin.toByteArray(Charsets.UTF_8))
        return cipher.doFinal(decoder.decode(entries[1])).toString(Charsets.UTF_8)
    }

    @Synchronized
    fun save(preferences: SharedPreferences, origin: String, credential: String) {
        require(origin.isNotEmpty())
        val encrypted = encrypt(origin, credential)
        check(preferences.edit().putString(entry(origin), encrypted).commit()) {
            "Не удалось сохранить привязку Telegram."
        }
    }

    @Synchronized
    fun migrate(preferences: SharedPreferences) {
        val legacy = preferences.getString(legacyEntry, null)?.takeIf(String::isNotBlank) ?: return
        val editor = preferences.edit()
        if (!preferences.contains(entry(legacyOrigin))) {
            editor.putString(entry(legacyOrigin), encrypt(legacyOrigin, legacy))
        }
        check(editor.remove(legacyEntry).commit()) { "Не удалось перенести привязку Telegram." }
    }

    private fun entry(origin: String) = "relay_key_v1:$origin"

    private fun encrypt(origin: String, credential: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(create = true))
        cipher.updateAAD(origin.toByteArray(Charsets.UTF_8))
        val encoder = Base64.getEncoder()
        return encoder.encodeToString(cipher.iv) + ":" +
            encoder.encodeToString(cipher.doFinal(credential.toByteArray(Charsets.UTF_8)))
    }

    private fun key(create: Boolean): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        check(create) { "Ключ привязки Telegram недоступен." }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
        }.generateKey()
    }
}
