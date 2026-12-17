import BigInt
import Foundation
import XCTest
@testable import RohyCore

/// Phone side of SRP-6a, for tests only (the app's client is Kotlin). Checked against the shared vectors.
struct SrpTestClient {
    let code: String
    let a: BigUInt
    let publicA: Data

    init(code: String, a: Data = Random.bytes(32)) {
        self.code = code
        self.a = BigUInt(a)
        publicA = Srp.padded(Srp.g.power(self.a, modulus: Srp.n))
    }

    /// (M1, expected M2).
    func proof(salt: Data, b: Data, transcript: SrpTranscript) -> (Data, Data) {
        let bigB = BigUInt(b)
        let u = BigUInt(Srp.hash(publicA, b))
        let x = Srp.x(code: code, salt: salt)
        let kgx = Srp.k * Srp.g.power(x, modulus: Srp.n) % Srp.n
        let base = (bigB + Srp.n - kgx) % Srp.n
        let s = base.power(a + u * x, modulus: Srp.n)
        let key = SymmetricKeyData(Srp.hash(Srp.padded(s)))
        let m1 = key.mac(Srp.confirmation(Srp.clientLabel, transcript: transcript, a: publicA, b: b))
        let m2 = key.mac(Srp.confirmation(Srp.serverLabel, transcript: transcript, a: publicA, b: b, m1: m1))
        return (m1, m2)
    }
}

import CryptoKit

struct SymmetricKeyData {
    let key: SymmetricKey
    init(_ data: Data) { key = SymmetricKey(data: data) }
    func mac(_ message: Data) -> Data { Data(HMAC<SHA256>.authenticationCode(for: message, using: key)) }
}

final class SrpTestClientTests: XCTestCase {
    func testMatchesVectors() throws {
        let v = try SrpVectors.load()
        let client = SrpTestClient(code: v.srp.code, a: v.data(v.srp.a))
        XCTAssertEqual(Hex.encode(client.publicA), v.srp.A)
        let (m1, m2) = client.proof(salt: v.data(v.srp.salt), b: v.data(v.srp.B), transcript: v.transcript)
        XCTAssertEqual(Hex.encode(m1), v.srp.M1)
        XCTAssertEqual(Hex.encode(m2), v.srp.M2)
    }
}
