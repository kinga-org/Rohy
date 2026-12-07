import Foundation

/// One entry per phone, however many sockets it opened. A phone that reconnects (Wi-Fi change, wake
/// from sleep) often leaves its old socket open without a word; the newest connection wins.
public enum ConnectedPhones {
    /// The other connections of `device`, to close now that `newest` is authenticated as it.
    public static func superseded<ID: Hashable>(by newest: ID, as device: TrustedDevice, among connections: [(ID, TrustedDevice?)]) -> [ID] {
        connections.compactMap { id, other in id != newest && other?.id == device.id ? id : nil }
    }

    /// Each phone once, in the given order.
    public static func unique(_ devices: [TrustedDevice]) -> [TrustedDevice] {
        var seen = Set<String>()
        return devices.filter { seen.insert($0.id).inserted }
    }
}
