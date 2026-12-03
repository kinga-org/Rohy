// POC phase 14: can a file "copied on the phone" be pasted in the Finder with Cmd+V,
// with the transfer starting only at paste time?
//
// The phone is faked by a local source file read in chunks at a capped speed.
//
// Usage: ./FilePastePoc <promise|lazyurl> <source file> [MB/s]
//   promise  — NSFilePromiseProvider on the general pasteboard. Finder must call
//              writePromiseTo(url:) when the user pastes; we publish a Progress on the file.
//   lazyurl  — NSPasteboardItem with a lazy data provider for public.file-url. The provider runs
//              when someone asks for the URL; it streams the file to a temp path, then answers.
//
// Every step is logged with a timestamp so we can see who asks for what, and when.

import AppKit
import UniformTypeIdentifiers

func log(_ s: String) {
    let f = DateFormatter()
    f.dateFormat = "HH:mm:ss.SSS"
    print("[\(f.string(from: Date()))] \(s)")
    fflush(stdout)
}

/// Fake phone: copies `source` to `dest` in 1 MiB chunks at `mbps`, reporting progress.
func fakeTransfer(from source: URL, to dest: URL, mbps: Double, progress: Progress?) throws {
    let input = try FileHandle(forReadingFrom: source)
    defer { try? input.close() }
    FileManager.default.createFile(atPath: dest.path, contents: nil)
    let output = try FileHandle(forWritingTo: dest)
    defer { try? output.close() }
    let chunk = 1 << 20
    let delay = Double(chunk) / (mbps * 1_000_000)
    var sent: Int64 = 0
    var lastLog = Date()
    while true {
        if progress?.isCancelled == true {
            log("transfer cancelled at \(sent >> 20) MiB")
            throw CocoaError(.userCancelled)
        }
        guard let data = try input.read(upToCount: chunk), !data.isEmpty else { break }
        try output.write(contentsOf: data)
        sent += Int64(data.count)
        progress?.completedUnitCount = sent
        if Date().timeIntervalSince(lastLog) > 1 {
            log("sent \(sent >> 20) MiB")
            lastLog = Date()
        }
        Thread.sleep(forTimeInterval: delay)
    }
    log("transfer done: \(sent >> 20) MiB")
}

final class PromiseDelegate: NSObject, NSFilePromiseProviderDelegate {
    let source: URL
    let mbps: Double
    let queue = OperationQueue()

    init(source: URL, mbps: Double) {
        self.source = source
        self.mbps = mbps
    }

    func filePromiseProvider(_ provider: NSFilePromiseProvider, fileNameForType fileType: String) -> String {
        log("promise: fileNameForType(\(fileType)) -> \(source.lastPathComponent)")
        return source.lastPathComponent
    }

    func filePromiseProvider(_ provider: NSFilePromiseProvider, writePromiseTo url: URL, completionHandler: @escaping (Error?) -> Void) {
        log("promise: writePromiseTo \(url.path)  <-- paste started the transfer")
        let size = (try? source.resourceValues(forKeys: [.fileSizeKey]).fileSize).map(Int64.init) ?? 0
        let progress = Progress(totalUnitCount: size)
        progress.kind = .file
        progress.fileOperationKind = .copying
        progress.fileURL = url
        progress.isCancellable = true
        progress.publish()
        do {
            try fakeTransfer(from: source, to: url, mbps: mbps, progress: progress)
            progress.unpublish()
            completionHandler(nil)
        } catch {
            progress.unpublish()
            try? FileManager.default.removeItem(at: url)
            completionHandler(error)
        }
    }

    func operationQueue(for provider: NSFilePromiseProvider) -> OperationQueue { queue }
}

final class LazyURLProvider: NSObject, NSPasteboardItemDataProvider {
    let source: URL
    let mbps: Double

    init(source: URL, mbps: Double) {
        self.source = source
        self.mbps = mbps
    }

    func pasteboard(_ pasteboard: NSPasteboard?, item: NSPasteboardItem, provideDataForType type: NSPasteboard.PasteboardType) {
        log("lazyurl: asked for \(type.rawValue)  <-- someone read the pasteboard")
        let dir = FileManager.default.temporaryDirectory.appendingPathComponent("rohy-poc-\(UUID().uuidString)")
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        let dest = dir.appendingPathComponent(source.lastPathComponent)
        do {
            try fakeTransfer(from: source, to: dest, mbps: mbps, progress: nil)
            item.setString(dest.absoluteString, forType: type)
            log("lazyurl: answered \(dest.path)")
        } catch {
            log("lazyurl: failed \(error)")
        }
    }

    func pasteboardFinishedWithDataProvider(_ pasteboard: NSPasteboard) {
        log("pasteboard finished with provider (another copy replaced ours)")
    }
}

final class AppDelegate: NSObject, NSApplicationDelegate {
    var keep: [AnyObject] = []

    func applicationDidFinishLaunching(_ notification: Notification) {
        let args = CommandLine.arguments
        guard args.count >= 3 else {
            print("usage: FilePastePoc <promise|lazyurl> <source file> [MB/s]")
            exit(2)
        }
        let mode = args[1]
        let source = URL(fileURLWithPath: args[2]).standardizedFileURL
        let mbps = args.count > 3 ? Double(args[3]) ?? 25 : 25
        guard FileManager.default.fileExists(atPath: source.path) else {
            print("no such file: \(source.path)")
            exit(2)
        }
        let pb = NSPasteboard.general
        pb.clearContents()
        switch mode {
        case "promise":
            let type = UTType(filenameExtension: source.pathExtension)?.identifier ?? UTType.data.identifier
            let delegate = PromiseDelegate(source: source, mbps: mbps)
            let provider = NSFilePromiseProvider(fileType: type, delegate: delegate)
            keep = [delegate, provider]
            let ok = pb.writeObjects([provider])
            log("promise written to pasteboard: \(ok), types: \(pb.types?.map(\.rawValue) ?? [])")
        case "lazyurl":
            let provider = LazyURLProvider(source: source, mbps: mbps)
            let item = NSPasteboardItem()
            item.setDataProvider(provider, forTypes: [.fileURL])
            keep = [provider, item]
            let ok = pb.writeObjects([item])
            log("lazy file-url written to pasteboard: \(ok)")
        default:
            print("unknown mode \(mode)")
            exit(2)
        }
        log("ready: \(source.lastPathComponent) at \(mbps) MB/s. Now press Cmd+V in a Finder window.")
    }
}

let app = NSApplication.shared
let delegate = AppDelegate()
app.delegate = delegate
app.setActivationPolicy(.accessory)
app.run()
