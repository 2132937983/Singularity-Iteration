// SPDX-License-Identifier: Apache-2.0
// PROJECT BASTION II: the offline studio. It opens a web page that nobody sees and asks it for pictures: a page with WebGL2, no game.
//   studio DIRS PAGE still OUTDIR SPEC.json          every entry of SPEC (a list) is given to window.shoot and becomes OUTDIR/<name>.png
//   studio DIRS PAGE film OUT.mp4 RATE SPEC.json     SPEC {w h from to ...}: one picture for each frame, straight into an H.264 film
//   studio DIRS PAGE eval CODE                       the result of one script
// DIRS: folders of files, divided by ':'; the first one that has a file gives it.
import AppKit
import AVFoundation
import WebKit

let a = CommandLine.arguments
guard a.count > 4 else { print("studio DIRS PAGE still|film|eval ..."); exit(2) }
let dirs = a[1].split(separator: ":").map { URL(fileURLWithPath: String($0)) }

final class Files: NSObject, WKURLSchemeHandler {
    func webView(_ w: WKWebView, start task: WKURLSchemeTask) {
        let path = String(task.request.url!.path.dropFirst())
        for d in dirs {
            let f = d.appendingPathComponent(path).standardizedFileURL
            guard f.path.hasPrefix(d.standardizedFileURL.path), let data = try? Data(contentsOf: f) else { continue }
            let kind = ["html": "text/html", "js": "text/javascript", "json": "application/json", "png": "image/png"][f.pathExtension] ?? "application/octet-stream"
            task.didReceive(HTTPURLResponse(url: task.request.url!, statusCode: 200, httpVersion: nil, headerFields: ["Content-Type": kind, "Content-Length": "\(data.count)", "Access-Control-Allow-Origin": "*"])!)
            task.didReceive(data); task.didFinish()
            return
        }
        FileHandle.standardError.write("no file \(path)\n".data(using: .utf8)!)
        task.didReceive(HTTPURLResponse(url: task.request.url!, statusCode: 404, httpVersion: nil, headerFields: nil)!); task.didFinish()
    }
    func webView(_ w: WKWebView, stop task: WKURLSchemeTask) { }
}

final class Log: NSObject, WKScriptMessageHandler {
    func userContentController(_ c: WKUserContentController, didReceive m: WKScriptMessage) { FileHandle.standardError.write("\(m.body)\n".data(using: .utf8)!) }
}

@MainActor final class Studio: NSObject, WKNavigationDelegate {
    let web: WKWebView
    var loaded: CheckedContinuation<Void, Never>?

    override init() {
        let c = WKWebViewConfiguration()
        c.setURLSchemeHandler(Files(), forURLScheme: "studio")
        c.userContentController.add(Log(), name: "log")
        c.userContentController.addUserScript(WKUserScript(source: "for(const k of ['log','warn','error']){const o=console[k];console[k]=(...x)=>{webkit.messageHandlers.log.postMessage(x.map(v=>v&&v.stack||(typeof v=='object'?JSON.stringify(v):String(v))).join(' '));o(...x)}}addEventListener('error',e=>console.error(e.message,e.filename,e.lineno));addEventListener('unhandledrejection',e=>console.error(e.reason))", injectionTime: .atDocumentStart, forMainFrameOnly: true))
        web = WKWebView(frame: NSRect(x: 0, y: 0, width: 640, height: 360), configuration: c)
        super.init()
        web.navigationDelegate = self
    }

    func open(_ page: String) async {
        await withCheckedContinuation { loaded = $0; web.load(URLRequest(url: URL(string: "studio://x/" + page)!)) }
    }
    func webView(_ w: WKWebView, didFinish n: WKNavigation!) { loaded?.resume(); loaded = nil }

    func ask(_ code: String, _ args: [String: Any] = [:]) async throws -> Any? { try await web.callAsyncJavaScript(code, arguments: args, in: nil, contentWorld: .page) }

    func picture(_ spec: Any) async throws -> Data {
        guard let s = try await ask("return await window.shoot(spec)", ["spec": spec]) as? String, let c = s.firstIndex(of: ","), let d = Data(base64Encoded: String(s[s.index(after: c)...])) else { throw NSError(domain: "no picture", code: 1) }
        return d
    }

    func run() async throws {
        await open(a[2])
        _ = try await ask("try { await import(new URL('studio.js', location.href).href); } catch (x) { throw new Error(x.message + ' ' + (x.stack || '').split('\\n')[0]); } return await window.ready")
        switch a[3] {
        case "eval": print(try await ask(a[4]) ?? "nil")
        case "still":
            try FileManager.default.createDirectory(atPath: a[4], withIntermediateDirectories: true)
            for s in try JSONSerialization.jsonObject(with: Data(contentsOf: URL(fileURLWithPath: a[5]))) as! [[String: Any]] {
                let name = s["name"] as! String
                try await picture(s).write(to: URL(fileURLWithPath: a[4]).appendingPathComponent(name + ".png"))
                print(name)
            }
        default: try await film()
        }
    }

    func film() async throws {
        let rate = Int32(a[5])!, base = try JSONSerialization.jsonObject(with: Data(contentsOf: URL(fileURLWithPath: a[6]))) as! [String: Any]
        let w = base["w"] as! Int, h = base["h"] as! Int, from = (base["from"] as? NSNumber)?.doubleValue ?? 0, to = (base["to"] as! NSNumber).doubleValue
        let out = URL(fileURLWithPath: a[4])
        try? FileManager.default.removeItem(at: out)
        try FileManager.default.createDirectory(at: out.deletingLastPathComponent(), withIntermediateDirectories: true)
        let writer = try AVAssetWriter(outputURL: out, fileType: .mp4)
        let bits = (base["bits"] as? NSNumber)?.doubleValue ?? 6
        let input = AVAssetWriterInput(mediaType: .video, outputSettings: [AVVideoCodecKey: AVVideoCodecType.h264, AVVideoWidthKey: w, AVVideoHeightKey: h,
            AVVideoCompressionPropertiesKey: [AVVideoAverageBitRateKey: Int(Double(w * h) * bits), AVVideoProfileLevelKey: AVVideoProfileLevelH264HighAutoLevel, AVVideoMaxKeyFrameIntervalKey: Int(rate) * 2],
            AVVideoColorPropertiesKey: [AVVideoColorPrimariesKey: AVVideoColorPrimaries_ITU_R_709_2, AVVideoTransferFunctionKey: AVVideoTransferFunction_ITU_R_709_2, AVVideoYCbCrMatrixKey: AVVideoYCbCrMatrix_ITU_R_709_2]])
        input.expectsMediaDataInRealTime = false
        let ad = AVAssetWriterInputPixelBufferAdaptor(assetWriterInput: input, sourcePixelBufferAttributes: [kCVPixelBufferPixelFormatTypeKey as String: kCVPixelFormatType_32BGRA, kCVPixelBufferWidthKey as String: w, kCVPixelBufferHeightKey as String: h])
        writer.add(input); writer.startWriting(); writer.startSession(atSourceTime: .zero)
        let n = Int(((to - from) * Double(rate)).rounded()), began = Date()
        for i in 0..<n {
            var s = base; s["t"] = from + Double(i) / Double(rate)
            let d = try await picture(s)
            autoreleasepool {
                let im = NSBitmapImageRep(data: d)!.cgImage!
                var b: CVPixelBuffer?
                CVPixelBufferPoolCreatePixelBuffer(nil, ad.pixelBufferPool!, &b)
                CVPixelBufferLockBaseAddress(b!, [])
                let g = CGContext(data: CVPixelBufferGetBaseAddress(b!), width: w, height: h, bitsPerComponent: 8, bytesPerRow: CVPixelBufferGetBytesPerRow(b!), space: im.colorSpace ?? CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: CGImageAlphaInfo.premultipliedFirst.rawValue | CGBitmapInfo.byteOrder32Little.rawValue)!
                g.draw(im, in: CGRect(x: 0, y: 0, width: w, height: h))
                CVPixelBufferUnlockBaseAddress(b!, [])
                while !input.isReadyForMoreMediaData { usleep(1000) }
                ad.append(b!, withPresentationTime: CMTime(value: CMTimeValue(i), timescale: rate))
            }
            if i % 150 == 149 { print("frame \(i + 1)/\(n), \(Int(Date().timeIntervalSince(began))) s"); fflush(stdout) }
        }
        input.markAsFinished()
        await writer.finishWriting()
        print(out.path, n, "frames", writer.status == .completed ? "ok" : String(describing: writer.error), "\(Int(Date().timeIntervalSince(began))) s")
    }
}

let app = NSApplication.shared
app.setActivationPolicy(.prohibited)
Task { @MainActor in
    do { try await Studio().run(); exit(0) } catch { FileHandle.standardError.write("\(error)\n".data(using: .utf8)!); exit(1) }
}
app.run()
