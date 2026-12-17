import Foundation
import XCTest
@testable import RohyCore

struct SrpVectors: Decodable {
    struct Values: Decodable {
        let code: String
        let salt: String
        let a: String
        let b: String
        let verifier: String
        let A: String
        let B: String
        let M1: String
        let M2: String
    }

    let client_public: String
    let server_public: String
    let client_nonce: String
    let server_nonce: String
    let srp: Values

    static func load() throws -> SrpVectors {
        let url = URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
            .appendingPathComponent("protocol/test-vectors.json")
        return try JSONDecoder().decode(SrpVectors.self, from: Data(contentsOf: url))
    }

    func data(_ hex: String) -> Data { Hex.decode(hex)! }

    var transcript: SrpTranscript {
        SrpTranscript(clientKey: data(client_public), serverKey: data(server_public),
                      clientNonce: data(client_nonce), serverNonce: data(server_nonce))
    }

    var server: SrpServer { SrpServer(verifier: data(srp.verifier), b: data(srp.b)) }
}

final class SrpTests: XCTestCase {
    func testMatchesVectors() throws {
        let v = try SrpVectors.load()
        XCTAssertEqual(Hex.encode(Srp.verifier(code: v.srp.code, salt: v.data(v.srp.salt))), v.srp.verifier)
        XCTAssertEqual(Hex.encode(v.server.publicB), v.srp.B)
        let m2 = v.server.verify(a: v.data(v.srp.A), m1: v.data(v.srp.M1), transcript: v.transcript)
        XCTAssertEqual(m2.map(Hex.encode), v.srp.M2)
    }

    func testWrongProofFails() throws {
        let v = try SrpVectors.load()
        var m1 = v.data(v.srp.M1)
        m1[m1.startIndex] ^= 1
        XCTAssertNil(v.server.verify(a: v.data(v.srp.A), m1: m1, transcript: v.transcript))
    }

    func testTranscriptIsBound() throws {
        let v = try SrpVectors.load()
        let swapped = SrpTranscript(clientKey: Data(repeating: 7, count: 32), serverKey: v.data(v.server_public),
                                    clientNonce: v.data(v.client_nonce), serverNonce: v.data(v.server_nonce))
        XCTAssertNil(v.server.verify(a: v.data(v.srp.A), m1: v.data(v.srp.M1), transcript: swapped))
    }

    func testRejectsZeroA() throws {
        let v = try SrpVectors.load()
        let m1 = v.data(v.srp.M1)
        XCTAssertNil(v.server.verify(a: Data(count: Srp.elementLength), m1: m1, transcript: v.transcript))
        XCTAssertNil(v.server.verify(a: Srp.padded(Srp.n), m1: m1, transcript: v.transcript))
    }

    func testRejectsShortA() throws {
        let v = try SrpVectors.load()
        XCTAssertNil(v.server.verify(a: v.data(v.srp.A).dropFirst(), m1: v.data(v.srp.M1), transcript: v.transcript))
    }

    func testNewCodeIsSixDigits() {
        for _ in 0..<1000 {
            let code = Srp.newCode()
            XCTAssertEqual(code.count, 6)
            XCTAssertTrue(code.allSatisfy { $0.isASCII && $0.isNumber })
        }
    }
}
