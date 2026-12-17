package app.rohy.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SrpTest {
    private val vectors = Json.parseToJsonElement(File(System.getProperty("rohy.vectors")).readText()).jsonObject
    private val srp = vectors.getValue("srp").jsonObject

    private fun hex(source: JsonObject, name: String) = Hex.decode(source.getValue(name).jsonPrimitive.content)!!

    private val transcript = SrpTranscript(
        clientKey = hex(vectors, "client_public"),
        serverKey = hex(vectors, "server_public"),
        clientNonce = hex(vectors, "client_nonce"),
        serverNonce = hex(vectors, "server_nonce"),
    )
    private val code = srp.getValue("code").jsonPrimitive.content

    @Test
    fun matchesVectors() {
        assertArrayEquals(hex(srp, "verifier"), Srp.verifier(code, hex(srp, "salt")))
        val client = SrpClient(code, hex(srp, "a"))
        assertArrayEquals(hex(srp, "A"), client.publicA)
        val (m1, m2) = client.proof(hex(srp, "salt"), hex(srp, "B"), transcript)!!
        assertArrayEquals(hex(srp, "M1"), m1)
        assertArrayEquals(hex(srp, "M2"), m2)
    }

    @Test
    fun wrongCodeGivesAnotherProof() {
        val (m1, _) = SrpClient("482914", hex(srp, "a")).proof(hex(srp, "salt"), hex(srp, "B"), transcript)!!
        assertTrue(!m1.contentEquals(hex(srp, "M1")))
    }

    @Test
    fun rejectsZeroB() {
        val client = SrpClient(code, hex(srp, "a"))
        assertNull(client.proof(hex(srp, "salt"), ByteArray(Srp.ELEMENT_LENGTH), transcript))
        assertNull(client.proof(hex(srp, "salt"), Srp.padded(Srp.N), transcript))
    }

    @Test
    fun rejectsShortB() {
        val client = SrpClient(code, hex(srp, "a"))
        assertNull(client.proof(hex(srp, "salt"), hex(srp, "B").copyOfRange(1, Srp.ELEMENT_LENGTH), transcript))
    }

    @Test
    fun newCodeIsSixDigits() {
        repeat(1000) {
            val code = Srp.newCode()
            assertEquals(6, code.length)
            assertTrue(code.all { it in '0'..'9' })
        }
    }
}
