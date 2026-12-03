package app.nextset

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TelegramCredentialStoreTest {
    @Test
    fun migratesLegacyCredentialWithoutForwardingItToAnotherOrigin() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "telegram-credential-test"
        val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)
        val legacyOrigin = "https://reptrack-telegram-relay-staging.iaprotiv3.workers.dev"
        val otherOrigin = "https://relay.example.invalid"
        try {
            prefs.edit().putString("relay_key", "synthetic-legacy-value").commit()
            assertNull(TelegramCredentialStore.load(prefs, otherOrigin))
            assertFalse(prefs.contains("relay_key"))
            assertFalse(prefs.all.values.any { it == "synthetic-legacy-value" })
            assertEquals("synthetic-legacy-value", TelegramCredentialStore.load(prefs, legacyOrigin))
            TelegramCredentialStore.save(prefs, otherOrigin, "synthetic-new-value")
            assertEquals("synthetic-new-value", TelegramCredentialStore.load(prefs, otherOrigin))
            assertEquals("synthetic-legacy-value", TelegramCredentialStore.load(prefs, legacyOrigin))
        } finally {
            context.deleteSharedPreferences(name)
        }
    }
}
