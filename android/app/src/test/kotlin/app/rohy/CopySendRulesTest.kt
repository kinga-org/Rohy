package app.rohy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
