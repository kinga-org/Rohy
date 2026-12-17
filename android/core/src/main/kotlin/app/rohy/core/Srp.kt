package app.rohy.core

import java.math.BigInteger
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** The X25519 keys and nonces of the connection, bound into M1 and M2 (see docs/protocol.md). */
class SrpTranscript(
    val clientKey: ByteArray,
    val serverKey: ByteArray,
    val clientNonce: ByteArray,
    val serverNonce: ByteArray,
)

/**
 * SRP-6a for short-code pairing: RFC 5054 3072-bit group, g = 5, SHA-256, identity "rohy", password = the
 * 6-digit code. Same values as the Rust and Swift implementations (vectors "srp" in protocol/test-vectors.json).
 */
object Srp {
    const val ELEMENT_LENGTH = 384
    const val CODE_DIGITS = 6
    internal const val CLIENT_LABEL = "rohy/v1 srp client"
    internal const val SERVER_LABEL = "rohy/v1 srp server"
    private const val IDENTITY = "rohy"
    private val random = SecureRandom()

    /** RFC 5054 appendix A, 3072-bit group (same prime as RFC 3526 group 15). */
    val N = BigInteger(
            "FFFFFFFFFFFFFFFFC90FDAA22168C234C4C6628B80DC1CD129024E088A67CC74" +
            "020BBEA63B139B22514A08798E3404DDEF9519B3CD3A431B302B0A6DF25F1437" +
            "4FE1356D6D51C245E485B576625E7EC6F44C42E9A637ED6B0BFF5CB6F406B7ED" +
            "EE386BFB5A899FA5AE9F24117C4B1FE649286651ECE45B3DC2007CB8A163BF05" +
            "98DA48361C55D39A69163FA8FD24CF5F83655D23DCA3AD961C62F356208552BB" +
            "9ED529077096966D670C354E4ABC9804F1746C08CA18217C32905E462E36CE3B" +
            "E39E772C180E86039B2783A2EC07A28FB5C55DF06F4C52C9DE2BCBF695581718" +
            "3995497CEA956AE515D2261898FA051015728E5A8AAAC42DAD33170D04507A33" +
            "A85521ABDF1CBA64ECFB850458DBEF0A8AEA71575D060C7DB3970F85A6E1E4C7" +
            "ABF5AE8CDB0933D71E8C94E04A25619DCEE3D2261AD2EE6BF12FFA06D98A0864" +
            "D87602733EC86A64521F2B18177B200CBBE117577A615D6C770988C0BAD946E2" +
            "08E24FA074E5AB3143DB5BFCE0FD108E4B82D120A93AD2CAFFFFFFFFFFFFFFFF",
        16,
    )
    val G: BigInteger = BigInteger.valueOf(5)
    internal val K = BigInteger(1, hash(padded(N), padded(G)))

    fun verifier(code: String, salt: ByteArray): ByteArray = padded(G.modPow(x(code, salt), N))

    /** Six decimal digits from SecureRandom (nextInt is unbiased). */
    fun newCode(): String = random.nextInt(1_000_000).toString().padStart(CODE_DIGITS, '0')

    fun padded(value: BigInteger): ByteArray {
        val bytes = value.toByteArray().let { if (it.size > 1 && it[0] == 0.toByte()) it.copyOfRange(1, it.size) else it }
        return ByteArray(ELEMENT_LENGTH - bytes.size) + bytes
    }

    internal fun x(code: String, salt: ByteArray) = BigInteger(1, hash(salt, hash("$IDENTITY:$code".toByteArray())))

    internal fun hash(vararg parts: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").apply { parts.forEach(::update) }.digest()

    /** Parses a padded group element; null for a wrong length or a value that is 0 mod N. */
    internal fun element(bytes: ByteArray): BigInteger? {
        if (bytes.size != ELEMENT_LENGTH) return null
        val value = BigInteger(1, bytes)
        return value.takeIf { it.signum() > 0 && it < N }
    }

    internal fun confirm(label: String, key: ByteArray, t: SrpTranscript, a: ByteArray, b: ByteArray, m1: ByteArray? = null): ByteArray {
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }
        listOf(label.toByteArray(), t.clientKey, t.serverKey, t.clientNonce, t.serverNonce, a, b).forEach(mac::update)
        m1?.let(mac::update)
        return mac.doFinal()
    }
}

/** Phone side of SRP-6a. */
class SrpClient(private val code: String, a: ByteArray = Random.bytes(32)) {
    private val a = BigInteger(1, a)
    val publicA: ByteArray = Srp.padded(Srp.G.modPow(this.a, Srp.N))

    /** Returns (M1 to send, M2 expected from the computer), or null for an invalid B. */
    fun proof(salt: ByteArray, b: ByteArray, t: SrpTranscript): Pair<ByteArray, ByteArray>? {
        val bigB = Srp.element(b) ?: return null
        val u = BigInteger(1, Srp.hash(publicA, b)).takeIf { it.signum() > 0 } ?: return null
        val x = Srp.x(code, salt)
        val n = Srp.N
        val base = bigB.subtract(Srp.K.multiply(Srp.G.modPow(x, n))).mod(n)
        val s = base.modPow(a.add(u.multiply(x)), n)
        val key = Srp.hash(Srp.padded(s))
        val m1 = Srp.confirm(Srp.CLIENT_LABEL, key, t, publicA, b)
        val m2 = Srp.confirm(Srp.SERVER_LABEL, key, t, publicA, b, m1)
        return m1 to m2
    }
}
