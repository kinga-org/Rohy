import CryptoKit
import Foundation
import XCTest
@testable import RohyCore

/// Minimal phone-side implementation used to drive the server session in tests.
struct TestPhone {
    let key = Curve25519.KeyAgreement.PrivateKey()
    let nonce = Random.bytes(RohyProtocol.nonceLength)
    var sealer: FrameSealer?
    var opener: FrameOpener?

    var publicKey: Data { key.publicKey.rawRepresentation }

    func hello(name: String = "Galaxy", version: Int = RohyProtocol.version) -> String {
        let hello = Hello(v: version, pk: Base64URL.encode(publicKey), n: Base64URL.encode(nonce), name: name)
        return String(decoding: try! JSONEncoder().encode(hello), as: UTF8.self)
    }

    mutating func accept(_ welcomeText: String) throws -> Welcome {
        let welcome = try JSONDecoder().decode(Welcome.self, from: Data(welcomeText.utf8))
        let keys = try SessionKeys.derive(
            privateKey: key, peerPublicKey: Base64URL.decode(welcome.pk)!,
            clientNonce: nonce, serverNonce: Base64URL.decode(welcome.n)!)
        sealer = FrameSealer(key: keys.clientToServer)
        opener = FrameOpener(key: keys.serverToClient)
        return welcome
    }

    mutating func seal(_ message: SecureMessage) throws -> Data {
        try sealer!.seal(message.encoded())
    }

    mutating func open(_ frame: Data) throws -> SecureMessage? {
        SecureMessage.decode(try opener!.open(frame))
    }
}

final class ServerSessionTests: XCTestCase {
    let serverKey = Curve25519.KeyAgreement.PrivateKey()
    var store = InMemoryTrustedDeviceStore()
    let pairing = PairingWindow(makeToken: { Data(repeating: 42, count: 32) })

    override func setUp() {
        store = InMemoryTrustedDeviceStore()
    }

    func makeSession() -> ServerSession {
        ServerSession(identity: serverKey, serverName: "Mac", store: store, pairing: pairing)
    }

    func text(_ actions: [SessionAction]) -> String? {
        for case .sendText(let text) in actions { return text }
        return nil
    }

    func binary(_ actions: [SessionAction]) -> Data? {
        for case .sendBinary(let data) in actions { return data }
        return nil
    }

    func testPairsWithValidTokenThenExchangesClips() throws {
        pairing.open()
        let session = makeSession()
        var phone = TestPhone()

        let welcome = try phone.accept(XCTUnwrap(text(session.receiveText(phone.hello()))))
        XCTAssertEqual(welcome.status, .pairing)
        XCTAssertEqual(Base64URL.decode(welcome.pk), serverKey.publicKey.rawRepresentation)
        XCTAssertNil(session.device)

        let actions = session.receiveBinary(try phone.seal(.pair(token: Data(repeating: 42, count: 32))))
        guard case .paired(let device) = actions.first else { return XCTFail("not paired: \(actions)") }
        XCTAssertEqual(device.name, "Galaxy")
        XCTAssertEqual(store.find(publicKey: phone.publicKey), device)
        XCTAssertEqual(try phone.open(XCTUnwrap(binary(actions))), .paired(name: "Mac"))
        XCTAssertNil(pairing.token)
        XCTAssertEqual(session.device, device)

        let clip = Clip(text: "depuis le téléphone")
        XCTAssertEqual(session.receiveBinary(try phone.seal(.clip(clip))), [.received(clip)])

        let outgoing = Clip(text: "depuis le Mac", sensitive: true)
        XCTAssertEqual(try phone.open(XCTUnwrap(binary(session.send(.clip(outgoing))))), .clip(outgoing))

        XCTAssertEqual(try phone.open(XCTUnwrap(binary(session.receiveBinary(try phone.seal(.ping))))), .pong)
        XCTAssertEqual(session.receiveBinary(try phone.seal(.pong)), [])
    }

    func testKnownDeviceIsAuthenticatedWithoutPairing() throws {
        var phone = TestPhone()
        let device = TrustedDevice(publicKey: phone.publicKey, name: "Galaxy")
        store.save(device)
        let session = makeSession()
        let actions = session.receiveText(phone.hello())
        XCTAssertEqual(actions.last, .authenticated(device))
        XCTAssertEqual(try phone.accept(XCTUnwrap(text(actions))).status, .trusted)
        XCTAssertEqual(session.receiveBinary(try phone.seal(.clip(Clip(id: "a", text: "x")))),
                       [.received(Clip(id: "a", text: "x"))])
    }

    func testUnknownDeviceIsRejectedWhenPairingIsClosed() {
        pairing.close()
        let session = makeSession()
        XCTAssertEqual(session.receiveText(TestPhone().hello()), [.close(.forbidden)])
        XCTAssertTrue(session.isClosed)
        XCTAssertEqual(session.send(.ping), [])
    }

    func testWrongTokenIsRejectedAndConsumed() throws {
        pairing.open()
        let session = makeSession()
        var phone = TestPhone()
        _ = try phone.accept(XCTUnwrap(text(session.receiveText(phone.hello()))))
        XCTAssertEqual(session.receiveBinary(try phone.seal(.pair(token: Data(repeating: 1, count: 32)))),
                       [.close(.forbidden)])
        XCTAssertNil(pairing.token)
        XCTAssertNil(store.find(publicKey: phone.publicKey))
    }

    func testClipBeforePairingIsForbidden() throws {
        pairing.open()
        let session = makeSession()
        var phone = TestPhone()
        _ = try phone.accept(XCTUnwrap(text(session.receiveText(phone.hello()))))
        XCTAssertEqual(session.receiveBinary(try phone.seal(.clip(Clip(text: "x")))), [.close(.forbidden)])
        XCTAssertEqual(session.send(.ping), [])
    }

    func testReplayedFrameClosesSession() throws {
        var phone = TestPhone()
        store.save(TrustedDevice(publicKey: phone.publicKey, name: "Galaxy"))
        let session = makeSession()
        _ = try phone.accept(XCTUnwrap(text(session.receiveText(phone.hello()))))
        let frame = try phone.seal(.ping)
        XCTAssertNotNil(binary(session.receiveBinary(frame)))
        XCTAssertEqual(session.receiveBinary(frame), [.close(.invalidFrame)])
    }

    func testPairingMessagesAfterAuthenticationAreInvalid() throws {
        var phone = TestPhone()
        store.save(TrustedDevice(publicKey: phone.publicKey, name: "Galaxy"))
        let session = makeSession()
        _ = try phone.accept(XCTUnwrap(text(session.receiveText(phone.hello()))))
        XCTAssertEqual(session.receiveBinary(try phone.seal(.paired(name: "x"))), [.close(.invalidFrame)])
    }

    func testRejectsInvalidHellos() {
        pairing.open()
        let phone = TestPhone()
        let cases: [(String, CloseCode)] = [
            ("not json", .invalidFrame),
            (#"{"t":"welcome","v":1,"pk":"","n":"","name":""}"#, .invalidFrame),
            (phone.hello(version: 2), .unsupportedVersion),
            (#"{"t":"hello","v":1,"pk":"AAAA","n":"AAAAAAAAAAAAAAAAAAAAAA","name":"x"}"#, .invalidFrame),
        ]
        for (hello, code) in cases {
            XCTAssertEqual(makeSession().receiveText(hello), [.close(code)], hello)
        }
    }

    func testRejectsFramesInWrongState() throws {
        let session = makeSession()
        XCTAssertEqual(session.receiveBinary(Data(count: 40)), [.close(.invalidFrame)])
        XCTAssertEqual(session.receiveBinary(Data(count: 40)), [.close(.invalidFrame)])

        var phone = TestPhone()
        store.save(TrustedDevice(publicKey: phone.publicKey, name: "Galaxy"))
        let second = makeSession()
        _ = try phone.accept(XCTUnwrap(text(second.receiveText(phone.hello()))))
        XCTAssertEqual(second.receiveText(phone.hello()), [.close(.invalidFrame)])

        pairing.open()
        let third = makeSession()
        var other = TestPhone()
        _ = try other.accept(XCTUnwrap(text(third.receiveText(other.hello()))))
        XCTAssertEqual(third.receiveBinary(Data(count: 40)), [.close(.invalidFrame)])
    }
}

/// Short-code pairing (phase 16).
final class CodePairingSessionTests: XCTestCase {
    let serverKey = Curve25519.KeyAgreement.PrivateKey()
    var store = InMemoryTrustedDeviceStore()
    var pairing = PairingWindow()
    let code = "482913"

    override func setUp() {
        store = InMemoryTrustedDeviceStore()
        pairing = PairingWindow()
        pairing.code.open(code: code, now: Date())
    }

    func makeSession() -> ServerSession {
        ServerSession(identity: serverKey, serverName: "Mac", store: store, pairing: pairing)
    }

    func text(_ actions: [SessionAction]) -> String? {
        for case .sendText(let text) in actions { return text }
        return nil
    }

    func field(_ text: String, _ name: String) -> Data {
        let object = try! JSONSerialization.jsonObject(with: Data(text.utf8)) as! [String: Any]
        return Base64URL.decode(object[name] as! String)!
    }

    var currentCode: String? { pairing.code.current(now: Date())?.code }

    /// hello, welcome, srp-start.
    func start(_ session: ServerSession, code: String) throws -> (TestPhone, SrpTestClient, String, Welcome) {
        var phone = TestPhone()
        let welcome = try phone.accept(XCTUnwrap(text(session.receiveText(phone.hello()))))
        let client = SrpTestClient(code: code)
        let challenge = try XCTUnwrap(text(session.receiveText(#"{"t":"srp-start","A":"\#(Base64URL.encode(client.publicA))"}"#)))
        return (phone, client, challenge, welcome)
    }

    func prove(_ session: ServerSession, _ phone: TestPhone, _ client: SrpTestClient, _ challenge: String, welcome: Welcome) -> ([SessionAction], Data) {
        let transcript = SrpTranscript(clientKey: phone.publicKey, serverKey: serverKey.publicKey.rawRepresentation,
                                       clientNonce: phone.nonce, serverNonce: Base64URL.decode(welcome.n)!)
        let (m1, m2) = client.proof(salt: field(challenge, "s"), b: field(challenge, "B"), transcript: transcript)
        return (session.receiveText(#"{"t":"srp-proof","m":"\#(Base64URL.encode(m1))"}"#), m2)
    }

    func testPairsWithTheRightCode() throws {
        let session = makeSession()
        var (phone, client, challenge, welcome) = try start(session, code: code)
        XCTAssertEqual(welcome.name, "Mac")
        let (actions, m2) = prove(session, phone, client, challenge, welcome: welcome)
        let ok = try XCTUnwrap(text(actions))
        XCTAssertTrue(ok.contains(#""t":"srp-ok""#))
        XCTAssertEqual(field(ok, "m"), m2)
        guard actions.contains(where: { if case .paired = $0 { return true } else { return false } }) else {
            return XCTFail("not paired: \(actions)")
        }
        var frame: Data?
        for case .sendBinary(let data) in actions { frame = data }
        XCTAssertEqual(try phone.open(XCTUnwrap(frame)), .paired(name: "Mac"))
        XCTAssertNotNil(store.find(publicKey: phone.publicKey))
        XCTAssertNotNil(session.device)
        XCTAssertNotEqual(currentCode, code, "a code is single use")
    }

    func testWrongCodeCloses4401() throws {
        let session = makeSession()
        let (phone, client, challenge, welcome) = try start(session, code: "482914")
        let (actions, _) = prove(session, phone, client, challenge, welcome: welcome)
        XCTAssertEqual(actions, [.close(.wrongCode)])
        XCTAssertNil(store.find(publicKey: phone.publicKey))
    }

    func testThreeChallengesThenNewCode() throws {
        for _ in 0..<2 { _ = try start(makeSession(), code: "000000") }
        XCTAssertEqual(currentCode, code)
        _ = try start(makeSession(), code: "000000")
        XCTAssertNotEqual(currentCode, code)
    }

    func testAChallengeForAReplacedCodeFails() throws {
        let late = makeSession()
        let (latePhone, lateClient, lateChallenge, lateWelcome) = try start(late, code: code)
        let first = makeSession()
        let (phone, client, challenge, welcome) = try start(first, code: code)
        _ = prove(first, phone, client, challenge, welcome: welcome)
        XCTAssertEqual(prove(late, latePhone, lateClient, lateChallenge, welcome: lateWelcome).0, [.close(.wrongCode)])
    }

    func testExpiredCodeIsReplaced() {
        let start = Date()
        let code = CodePairing()
        code.open(code: "482913", now: start)
        XCTAssertEqual(code.current(now: start + 119)?.code, "482913")
        XCTAssertEqual(code.current(now: start + 119)?.expires, start + CodePairing.lifetime)
        let later = start + 121
        XCTAssertEqual(code.current(now: later)?.expires, later + CodePairing.lifetime)
    }

    func testCodeRefusedWhenWindowClosed() throws {
        pairing.close()
        var phone = TestPhone()
        XCTAssertEqual(makeSession().receiveText(phone.hello()), [.close(.forbidden)])
        // QR token open, no code: srp-start is refused.
        let tokenOnly = PairingWindow(makeToken: { Data(repeating: 42, count: 32) })
        tokenOnly.open()
        tokenOnly.code.close()
        let session = ServerSession(identity: serverKey, serverName: "Mac", store: store, pairing: tokenOnly)
        _ = try phone.accept(XCTUnwrap(text(session.receiveText(phone.hello()))))
        let client = SrpTestClient(code: code)
        XCTAssertEqual(session.receiveText(#"{"t":"srp-start","A":"\#(Base64URL.encode(client.publicA))"}"#), [.close(.forbidden)])
    }

    func testProbeConsumesNothing() throws {
        let window = PairingWindow(makeToken: { Data(repeating: 42, count: 32) })
        window.open()
        window.code.open(code: code, now: Date())
        for _ in 0..<5 {
            var phone = TestPhone()
            let session = ServerSession(identity: serverKey, serverName: "Mac", store: store, pairing: window)
            XCTAssertEqual(try phone.accept(XCTUnwrap(text(session.receiveText(phone.hello())))).status, .pairing)
        }
        XCTAssertEqual(window.code.current(now: Date())?.code, code)
        XCTAssertTrue(window.consume(Data(repeating: 42, count: 32)))
    }

    func testInvalidSrpMessagesClose() throws {
        for bad in [#"{"t":"srp-start","A":"AAAA"}"#, #"{"t":"srp-start"}"#, #"{"t":"srp-proof","m":"AAAA"}"#, "not json"] {
            var phone = TestPhone()
            let session = makeSession()
            _ = try phone.accept(XCTUnwrap(text(session.receiveText(phone.hello()))))
            XCTAssertEqual(session.receiveText(bad), [.close(.invalidFrame)], bad)
        }
        let session = makeSession()
        _ = try start(session, code: code)
        XCTAssertEqual(session.receiveBinary(Data(count: 40)), [.close(.invalidFrame)])
    }

    func testWelcomeWithoutNameStillParses() throws {
        let welcome = try JSONDecoder().decode(Welcome.self, from: Data(#"{"t":"welcome","v":1,"pk":"AA","n":"AA","status":"pairing"}"#.utf8))
        XCTAssertNil(welcome.name)
    }
}
