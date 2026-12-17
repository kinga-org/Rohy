import BigInt
import CryptoKit
import Foundation

/// The X25519 keys and nonces of the connection, bound into M1 and M2 (see docs/protocol.md).
public struct SrpTranscript: Sendable {
    public let clientKey: Data
    public let serverKey: Data
    public let clientNonce: Data
    public let serverNonce: Data

    public init(clientKey: Data, serverKey: Data, clientNonce: Data, serverNonce: Data) {
        self.clientKey = clientKey
        self.serverKey = serverKey
        self.clientNonce = clientNonce
        self.serverNonce = serverNonce
    }

    var bytes: Data { clientKey + serverKey + clientNonce + serverNonce }
}

/// SRP-6a for short-code pairing: RFC 5054 3072-bit group, g = 5, SHA-256, identity "rohy", password = the
/// 6-digit code. Same values as the Rust and Kotlin implementations (vectors "srp" in protocol/test-vectors.json).
public enum Srp {
    public static let elementLength = 384
    public static let codeDigits = 6
    static let clientLabel = Data("rohy/v1 srp client".utf8)
    static let serverLabel = Data("rohy/v1 srp server".utf8)

    /// RFC 5054 appendix A, 3072-bit group (same prime as RFC 3526 group 15).
    static let n = BigUInt(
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
        radix: 16
    )!
    static let g = BigUInt(5)
    static let k = BigUInt(hash(padded(n), padded(g)))

    public static func verifier(code: String, salt: Data) -> Data {
        padded(g.power(x(code: code, salt: salt), modulus: n))
    }

    /// Six decimal digits from the system CSPRNG (random(in:) is unbiased).
    public static func newCode() -> String {
        var generator = SystemRandomNumberGenerator()
        let value = Int.random(in: 0..<1_000_000, using: &generator)
        let digits = String(value)
        return String(repeating: "0", count: codeDigits - digits.count) + digits
    }

    static func padded(_ value: BigUInt) -> Data {
        let bytes = value.serialize()
        return Data(count: elementLength - bytes.count) + bytes
    }

    static func x(code: String, salt: Data) -> BigUInt {
        BigUInt(hash(salt, hash(Data("rohy:\(code)".utf8))))
    }

    static func hash(_ parts: Data...) -> Data {
        var digest = SHA256()
        for part in parts { digest.update(data: part) }
        return Data(digest.finalize())
    }

    /// Parses a padded group element; nil for a wrong length or a value that is 0 mod N.
    static func element(_ bytes: Data) -> BigUInt? {
        guard bytes.count == elementLength else { return nil }
        let value = BigUInt(bytes)
        return value > 0 && value < n ? value : nil
    }

    static func confirmation(_ label: Data, transcript: SrpTranscript, a: Data, b: Data, m1: Data = Data()) -> Data {
        label + transcript.bytes + a + b + m1
    }
}

/// Computer side of SRP-6a.
public struct SrpServer: Sendable {
    private let v: BigUInt
    private let b: BigUInt
    public let publicB: Data

    public init(verifier: Data, b: Data = Random.bytes(32)) {
        v = BigUInt(verifier)
        self.b = BigUInt(b)
        publicB = Srp.padded((Srp.k * v + Srp.g.power(self.b, modulus: Srp.n)) % Srp.n)
    }

    /// Checks the phone's M1 (constant time) and returns M2, or nil for a wrong code or an invalid A.
    public func verify(a: Data, m1: Data, transcript: SrpTranscript) -> Data? {
        let a = Data(a)
        guard let bigA = Srp.element(a) else { return nil }
        let u = BigUInt(Srp.hash(a, publicB))
        guard u > 0 else { return nil }
        let s = (bigA * v.power(u, modulus: Srp.n) % Srp.n).power(b, modulus: Srp.n)
        let key = SymmetricKey(data: Srp.hash(Srp.padded(s)))
        let signed = Srp.confirmation(Srp.clientLabel, transcript: transcript, a: a, b: publicB)
        guard HMAC<SHA256>.isValidAuthenticationCode(m1, authenticating: signed, using: key) else { return nil }
        let reply = Srp.confirmation(Srp.serverLabel, transcript: transcript, a: a, b: publicB, m1: m1)
        return Data(HMAC<SHA256>.authenticationCode(for: reply, using: key))
    }
}
