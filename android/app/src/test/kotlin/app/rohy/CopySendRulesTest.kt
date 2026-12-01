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
        lastSentHash: Int? = null,
        lastReceivedHash: Int? = null,
    ) = CopySendRules.decide(text, sensitive, enabled, connected, lastSentHash, lastReceivedHash)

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
        assertEquals(CopyDecision.FromComputer, decide(lastReceivedHash = "hello".hashCode()))
    }

    @Test
    fun `sends the same text once`() {
        assertEquals(CopyDecision.Repeat, decide(text = "a", lastSentHash = "a".hashCode()))
        assertEquals(CopyDecision.Send, decide(text = "b", lastSentHash = "a".hashCode()))
    }

    @Test
    fun `journal lines never contain the text`() {
        assertEquals("Envoi automatique (12 caractères)", CopySendRules.journalLine(CopyDecision.Send, 12))
        assertEquals("Copie marquée secrète : pas envoyée", CopySendRules.journalLine(CopyDecision.Sensitive, 5))
        assertNull(CopySendRules.journalLine(CopyDecision.Repeat, 3))
    }
}
