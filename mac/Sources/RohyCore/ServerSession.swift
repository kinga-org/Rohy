import CryptoKit
import Foundation

/// What the network layer must do after the session processed an input.
public enum SessionAction: Equatable {
    case sendText(String)
    case sendBinary(Data)
    case close(CloseCode)
    case paired(TrustedDevice)
    case authenticated(TrustedDevice)
    case received(Clip)
}

/// Server side of one phone connection, without any networking (see docs/protocol.md).
public final class ServerSession {
    private enum State {
        case awaitingHello
        case awaitingPair(Pending)
        case awaitingProof(Pending, Proof)
        case ready(Channel, TrustedDevice)
        case closed
    }

    /// An unknown phone, before it proved it holds the QR token or the code.
    private struct Pending {
        var channel: Channel
        let hello: Hello
        let clientKey: Data
        let clientNonce: Data
        let serverNonce: Data
    }

    /// SRP exchange in progress (short-code pairing).
    private struct Proof {
        let publicA: Data
        let srp: SrpServer
        let generation: UInt64
    }

    private struct Channel {
        var sealer: FrameSealer
        var opener: FrameOpener
    }

    private let identity: Curve25519.KeyAgreement.PrivateKey
    private let serverName: String
    private let store: TrustedDeviceStore
    private let pairing: PairingWindow
    private let makeNonce: () -> Data
    private var state: State = .awaitingHello

    public init(
        identity: Curve25519.KeyAgreement.PrivateKey,
        serverName: String,
        store: TrustedDeviceStore,
        pairing: PairingWindow,
        makeNonce: @escaping () -> Data = { Random.bytes(RohyProtocol.nonceLength) }
    ) {
        self.identity = identity
        self.serverName = serverName
        self.store = store
        self.pairing = pairing
        self.makeNonce = makeNonce
    }

    public var device: TrustedDevice? {
        if case .ready(_, let device) = state { return device }
        return nil
    }

    public var isClosed: Bool {
        if case .closed = state { return true }
        return false
    }

    public func receiveText(_ text: String) -> [SessionAction] {
        switch state {
        case .awaitingHello: return hello(text)
        case .awaitingPair(let pending): return srpStart(pending, text)
        case .awaitingProof(let pending, let proof): return srpProof(pending, proof, text)
        case .ready, .closed: return fail(.invalidFrame)
        }
    }

    private func hello(_ text: String) -> [SessionAction] {
        guard let hello = try? JSONDecoder().decode(Hello.self, from: Data(text.utf8)), hello.t == "hello" else {
            return fail(.invalidFrame)
        }
        guard hello.v == RohyProtocol.version else { return fail(.unsupportedVersion) }
        guard let clientKey = Base64URL.decode(hello.pk), clientKey.count == 32,
              let clientNonce = Base64URL.decode(hello.n), clientNonce.count == RohyProtocol.nonceLength else {
            return fail(.invalidFrame)
        }

        let known = store.find(publicKey: clientKey)
        guard known != nil || pairing.isOpen else { return fail(.forbidden) }

        let serverNonce = makeNonce()
        guard let keys = try? SessionKeys.derive(
            privateKey: identity, peerPublicKey: clientKey, clientNonce: clientNonce, serverNonce: serverNonce
        ) else { return fail(.invalidFrame) }
        let channel = Channel(sealer: FrameSealer(key: keys.serverToClient), opener: FrameOpener(key: keys.clientToServer))

        let welcome = Welcome(
            pk: Base64URL.encode(identity.publicKey.rawRepresentation),
            n: Base64URL.encode(serverNonce),
            status: known == nil ? .pairing : .trusted,
            name: serverName
        )
        let reply = String(decoding: try! JSONEncoder.rohy.encode(welcome), as: UTF8.self)

        if let known {
            state = .ready(channel, known)
            return [.sendText(reply), .authenticated(known)]
        }
        state = .awaitingPair(Pending(channel: channel, hello: hello, clientKey: clientKey,
                                      clientNonce: clientNonce, serverNonce: serverNonce))
        return [.sendText(reply)]
    }

    public func receiveBinary(_ frame: Data) -> [SessionAction] {
        switch state {
        case .awaitingHello, .awaitingProof, .closed:
            return fail(.invalidFrame)
        case .awaitingPair(var pending):
            guard let message = open(frame, with: &pending.channel) else { return fail(.invalidFrame) }
            guard case .pair(let token) = message, pairing.consume(token) else { return fail(.forbidden) }
            return trust(pending)
        case .ready(var channel, let device):
            guard let message = open(frame, with: &channel) else { return fail(.invalidFrame) }
            state = .ready(channel, device)
            switch message {
            case .clip(let clip): return [.received(clip)]
            case .ping: return send(.pong)
            case .pong: return []
            case .pair, .paired: return fail(.invalidFrame)
            }
        }
    }

    /// Saves the phone as trusted and confirms the pairing to it.
    private func trust(_ pending: Pending) -> [SessionAction] {
        let device = TrustedDevice(publicKey: pending.clientKey, name: pending.hello.name)
        store.save(device)
        state = .ready(pending.channel, device)
        return [.paired(device)] + send(.paired(name: serverName))
    }

    /// `srp-start`: counts a try against the current code and sends `srp-challenge`.
    private func srpStart(_ pending: Pending, _ text: String) -> [SessionAction] {
        guard let publicA = Self.field(text, tag: "srp-start", name: "A"), publicA.count == Srp.elementLength else {
            return fail(.invalidFrame)
        }
        guard let challenge = pairing.code.challenge() else { return fail(.forbidden) }
        let srp = SrpServer(verifier: challenge.verifier)
        let reply: [String: String] = [
            "t": "srp-challenge", "s": Base64URL.encode(challenge.salt), "B": Base64URL.encode(srp.publicB),
        ]
        state = .awaitingProof(pending, Proof(publicA: publicA, srp: srp, generation: challenge.generation))
        return [.sendText(Self.json(reply))]
    }

    /// `srp-proof`: a right proof for the code still shown pairs the phone; anything else is 4401.
    private func srpProof(_ pending: Pending, _ proof: Proof, _ text: String) -> [SessionAction] {
        guard let m1 = Self.field(text, tag: "srp-proof", name: "m") else { return fail(.invalidFrame) }
        let transcript = SrpTranscript(clientKey: pending.clientKey, serverKey: identity.publicKey.rawRepresentation,
                                       clientNonce: pending.clientNonce, serverNonce: pending.serverNonce)
        guard let m2 = proof.srp.verify(a: proof.publicA, m1: m1, transcript: transcript),
              pairing.code.isCurrent(proof.generation) else { return fail(.wrongCode) }
        pairing.code.succeeded(proof.generation)
        let ok = SessionAction.sendText(Self.json(["t": "srp-ok", "m": Base64URL.encode(m2)]))
        return [ok] + trust(pending)
    }

    /// Reads a base64url field of an SRP text message of the given type.
    private static func field(_ text: String, tag: String, name: String) -> Data? {
        guard let object = try? JSONSerialization.jsonObject(with: Data(text.utf8)) as? [String: Any],
              object["t"] as? String == tag, let value = object[name] as? String else { return nil }
        return Base64URL.decode(value)
    }

    private static func json(_ object: [String: String]) -> String {
        let data = try! JSONSerialization.data(withJSONObject: object, options: [.sortedKeys, .withoutEscapingSlashes])
        return String(decoding: data, as: UTF8.self)
    }

    /// Encrypts a message for the phone. Returns nothing when the session is not authenticated.
    public func send(_ message: SecureMessage) -> [SessionAction] {
        guard case .ready(var channel, let device) = state,
              let frame = try? channel.sealer.seal(message.encoded()) else { return [] }
        state = .ready(channel, device)
        return [.sendBinary(frame)]
    }

    private func open(_ frame: Data, with channel: inout Channel) -> SecureMessage? {
        guard let plaintext = try? channel.opener.open(frame) else { return nil }
        return SecureMessage.decode(plaintext)
    }

    private func fail(_ code: CloseCode) -> [SessionAction] {
        state = .closed
        return [.close(code)]
    }
}
