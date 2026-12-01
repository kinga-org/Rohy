package app.rohy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CopySendRulesTest {
    private fun decide(
        text: String = "hello",
        sensitive: Boolean = false,
        enabled: Boolean = true,
        connected: Boolean = true,
        lastSyncedHash: Int? = null,
    ) = CopySendRules.decide(text, sensitive, enabled, connected, lastSyncedHash)

    @Test
    fun `sends a new text when on and connected`() {
        assertEquals(CopyDecision.Send, decide())
    }

    @Test
    fun `never sends when the switch is off`() {
        assertEquals(CopyDecision.Disabled, decide(enabled = false, sensitive = true))
    }

    @Test
    fun `does not queue while offline`() {
        assertEquals(CopyDecision.Offline, decide(connected = false))
    }

    @Test
    fun `never sends a sensitive text automatically`() {
        assertEquals(CopyDecision.Sensitive, decide(sensitive = true))
    }

    @Test
    fun `does not send back what the computer just sent`() {
        assertEquals(CopyDecision.AlreadySynced, decide(lastSyncedHash = "hello".hashCode()))
    }

    @Test
    fun `same text twice is already synced`() {
        assertEquals(CopyDecision.AlreadySynced, decide(text = "a", lastSyncedHash = "a".hashCode()))
        assertEquals(CopyDecision.Send, decide(text = "b", lastSyncedHash = "a".hashCode()))
    }

    @Test
    fun `copy A, receive B, copy A again sends A`() {
        // The last synced text is B (received from the computer), so copying A again goes out.
        assertEquals(CopyDecision.Send, decide(text = "A", lastSyncedHash = "B".hashCode()))
    }

    @Test
    fun `a received sensitive clip is already synced, with no journal line`() {
        val decision = decide(text = "secret", sensitive = true, lastSyncedHash = "secret".hashCode())
        assertEquals(CopyDecision.AlreadySynced, decision)
        assertNull(CopySendRules.journalLine(decision, 6))
    }

    @Test
    fun `journal lines never contain the text`() {
        assertEquals("Envoi automatique (12 caractères)", CopySendRules.journalLine(CopyDecision.Send, 12))
        assertEquals("Copie marquée secrète : pas envoyée", CopySendRules.journalLine(CopyDecision.Sensitive, 5))
        assertNull(CopySendRules.journalLine(CopyDecision.AlreadySynced, 3))
        assertNull(CopySendRules.journalLine(CopyDecision.Offline, 3))
        assertNull(CopySendRules.journalLine(CopyDecision.Disabled, 3))
    }

    @Test
    fun `a sensitive verification code is sent as a code`() {
        assertEquals(CopyDecision.SendCode, decide(text = "482913", sensitive = true))
    }

    @Test
    fun `a sensitive password stays blocked`() {
        assertEquals(CopyDecision.Sensitive, decide(text = "hunter2", sensitive = true))
    }

    @Test
    fun `a non sensitive code is a plain send`() {
        assertEquals(CopyDecision.Send, decide(text = "482913"))
    }

    @Test
    fun `a sensitive code still respects the switch and the echo`() {
        assertEquals(CopyDecision.Disabled, decide(text = "482913", sensitive = true, enabled = false))
        assertEquals(
            CopyDecision.AlreadySynced,
            decide(text = "482913", sensitive = true, lastSyncedHash = "482913".hashCode()),
        )
    }

    @Test
    fun `looksLike accepts codes`() {
        for (t in listOf("482913", "4829", "48291375", "482 913", "482-913")) {
            assertTrue(t, VerificationCode.looksLike(t))
        }
    }

    @Test
    fun `looksLike rejects non codes`() {
        for (t in listOf("482", "482913751", "4F7K92QX", "mot2passe", "1234 5678 9012", "")) {
            assertFalse(t, VerificationCode.looksLike(t))
        }
    }

    @Test
    fun `looksLike follows the spec shape on the untrimmed text`() {
        for (t in listOf("12 34 56", "123-45-678", "12345 678", " 482913")) {
            assertTrue(t, VerificationCode.looksLike(t))
        }
        for (t in listOf("482913\n", "\u0664\u0668\u0662\u0669\u0661\u0663")) {
            assertFalse(t, VerificationCode.looksLike(t))
        }
    }

    @Test
    fun `a sent code goes stale after 60 seconds`() {
        assertFalse(CopySendRules.isStale(sentAtMillis = 1_000, nowMillis = 1_000 + 59_999))
        assertTrue(CopySendRules.isStale(sentAtMillis = 1_000, nowMillis = 1_000 + 60_000))
    }

    @Test
    fun `the code's synced hash is forgotten once stale`() {
        val code = "482913".hashCode()
        // Fresh: the code is still on the computer, a re-copy is AlreadySynced.
        assertEquals(code, CopySendRules.syncedHashFor(code, code, sentAtMillis = 0, nowMillis = 59_999))
        // Stale: the computer cleared it, a re-copy is sent again.
        assertNull(CopySendRules.syncedHashFor(code, code, sentAtMillis = 0, nowMillis = 60_000))
        // Something else crossed since: keep it.
        val other = "bonjour".hashCode()
        assertEquals(other, CopySendRules.syncedHashFor(other, code, sentAtMillis = 0, nowMillis = 60_000))
        // No code sent yet.
        assertEquals(other, CopySendRules.syncedHashFor(other, null, sentAtMillis = null, nowMillis = 60_000))
        assertEquals(
            CopyDecision.SendCode,
            decide(text = "482913", sensitive = true, lastSyncedHash = CopySendRules.syncedHashFor(code, code, 0, 60_000)),
        )
    }

    @Test
    fun `code journal line never contains the code`() {
        assertEquals("Code de vérification envoyé", CopySendRules.journalLine(CopyDecision.SendCode, 6))
    }
}
