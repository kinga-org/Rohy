import Foundation

/// Content of the QR code shown by the Mac.
public struct PairingPayload: Equatable, Sendable {
    public let publicKey: Data
    public let token: Data
    public let name: String
    public let hosts: [String]
    public let port: UInt16

    public init(publicKey: Data, token: Data, name: String, hosts: [String], port: UInt16) {
        self.publicKey = publicKey
        self.token = token
        self.name = name
        self.hosts = hosts
        self.port = port
    }

    public var uri: String {
        var components = URLComponents()
        components.scheme = "rohy"
        components.host = "pair"
        components.queryItems = [
            URLQueryItem(name: "v", value: String(RohyProtocol.version)),
            URLQueryItem(name: "pk", value: Base64URL.encode(publicKey)),
            URLQueryItem(name: "t", value: Base64URL.encode(token)),
            URLQueryItem(name: "n", value: name),
            URLQueryItem(name: "h", value: hosts.joined(separator: ",")),
            URLQueryItem(name: "p", value: String(port)),
        ]
        return components.string!
    }

    public static func parse(_ uri: String) -> PairingPayload? {
        guard let components = URLComponents(string: uri),
              components.scheme == "rohy", components.host == "pair" else { return nil }
        var query: [String: String] = [:]
        for item in components.queryItems ?? [] { query[item.name] = item.value }
        guard query["v"] == String(RohyProtocol.version),
              let publicKey = query["pk"].flatMap(Base64URL.decode), publicKey.count == 32,
              let token = query["t"].flatMap(Base64URL.decode), token.count == RohyProtocol.tokenLength,
              let name = query["n"], !name.isEmpty,
              let port = query["p"].flatMap(UInt16.init) else { return nil }
        let hosts = (query["h"] ?? "").split(separator: ",").map(String.init)
        return PairingPayload(publicKey: publicKey, token: token, name: name, hosts: hosts, port: port)
    }
}

/// What a session needs to run one SRP exchange against the current code.
public struct CodeChallenge: Sendable {
    public let generation: UInt64
    public let salt: Data
    public let verifier: Data
}

/// Short pairing code shown by the Mac (phase 16): 6 digits, valid 120 s, single use, 3 tries.
/// Read by the menu on the main thread and by sessions on the server queue: guarded by a lock.
public final class CodePairing: @unchecked Sendable {
    public static let lifetime: TimeInterval = 120
    public static let tries = 3
    public static let saltLength = 16

    private struct Current {
        let code: String
        let salt: Data
        let verifier: Data
        let expires: Date
        var challenges: Int
        let generation: UInt64
    }

    private let lock = NSLock()
    private var current: Current?
    private var generation: UInt64 = 0

    public init() {}

    public var isOpen: Bool { lock.withLock { current != nil } }

    /// Opens with a new random code, or the given one (tests and the interoperability harness).
    public func open(code: String? = nil, now: Date = Date()) {
        lock.withLock { draw(code ?? Srp.newCode(), now: now) }
    }

    public func close() { lock.withLock { current = nil } }

    /// Code to show and when it expires; nil when closed.
    public func current(now: Date = Date()) -> (code: String, expires: Date)? {
        lock.withLock {
            refresh(now: now)
            return current.map { ($0.code, $0.expires) }
        }
    }

    /// Starts one SRP exchange: counts a try.
    public func challenge(now: Date = Date()) -> CodeChallenge? {
        lock.withLock {
            refresh(now: now)
            guard current != nil else { return nil }
            current!.challenges += 1
            return CodeChallenge(generation: current!.generation, salt: current!.salt, verifier: current!.verifier)
        }
    }

    /// True while the code a challenge was issued for is still the one shown.
    public func isCurrent(_ generation: UInt64) -> Bool {
        lock.withLock { current?.generation == generation }
    }

    /// A phone paired with this code: it cannot be used again.
    public func succeeded(_ generation: UInt64, now: Date = Date()) {
        lock.withLock {
            if current?.generation == generation { draw(Srp.newCode(), now: now) }
        }
    }

    private func refresh(now: Date) {
        guard let current, now >= current.expires || current.challenges >= Self.tries else { return }
        draw(Srp.newCode(), now: now)
    }

    private func draw(_ code: String, now: Date) {
        let salt = Random.bytes(Self.saltLength)
        generation += 1
        current = Current(code: code, salt: salt, verifier: Srp.verifier(code: code, salt: salt),
                          expires: now + Self.lifetime, challenges: 0, generation: generation)
    }
}

/// Single-use pairing token and short code, valid while the pairing window is open on the Mac.
public final class PairingWindow {
    public private(set) var token: Data?
    public let code = CodePairing()
    private let makeToken: () -> Data

    public init(makeToken: @escaping () -> Data = { Random.bytes(RohyProtocol.tokenLength) }) {
        self.makeToken = makeToken
    }

    public var isOpen: Bool { token != nil || code.isOpen }

    /// Opens the window: a new QR token (returned) and a new code.
    @discardableResult
    public func open() -> Data {
        let token = makeToken()
        self.token = token
        code.open()
        return token
    }

    public func close() {
        token = nil
        code.close()
    }

    /// Returns true when the candidate matches. The token is consumed either way.
    public func consume(_ candidate: Data) -> Bool {
        guard let token else { return false }
        self.token = nil
        return constantTimeEquals(token, candidate)
    }
}
