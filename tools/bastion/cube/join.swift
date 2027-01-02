// swift join.swift OUT.mp4 RATE BITS_PER_SECOND DIR[=WORDS] ...: folders of numbered PNG files as one film, one after the other; the words stand in the lower left corner.
import AppKit
import AVFoundation
let a = CommandLine.arguments
guard a.count > 4, let rate = Int32(a[2]), let bits = Int(a[3]) else { print("join.swift OUT RATE BITS DIR[=WORDS] ..."); exit(2) }
struct Part { let dir: String, words: String, files: [String] }
let parts = try a[4...].map { s -> Part in
    let p = s.split(separator: "=", maxSplits: 1).map(String.init)
    return Part(dir: p[0], words: p.count > 1 ? p[1] : "", files: try FileManager.default.contentsOfDirectory(atPath: p[0]).filter { $0.hasSuffix(".png") }.sorted())
}
func picture(_ p: String) -> CGImage { NSBitmapImageRep(data: try! Data(contentsOf: URL(fileURLWithPath: p)))!.cgImage! }
let first = picture(parts[0].dir + "/" + parts[0].files[0]), w = first.width, h = first.height, out = URL(fileURLWithPath: a[1])
try? FileManager.default.removeItem(at: out)
let writer = try AVAssetWriter(outputURL: out, fileType: .mp4)
let to = AVAssetWriterInput(mediaType: .video, outputSettings: [AVVideoCodecKey: AVVideoCodecType.h264, AVVideoWidthKey: w, AVVideoHeightKey: h,
    AVVideoCompressionPropertiesKey: [AVVideoAverageBitRateKey: bits, AVVideoProfileLevelKey: AVVideoProfileLevelH264HighAutoLevel, AVVideoMaxKeyFrameIntervalKey: 48]])
to.expectsMediaDataInRealTime = false
let pool = AVAssetWriterInputPixelBufferAdaptor(assetWriterInput: to, sourcePixelBufferAttributes: [kCVPixelBufferPixelFormatTypeKey as String: kCVPixelFormatType_32BGRA, kCVPixelBufferWidthKey as String: w, kCVPixelBufferHeightKey as String: h])
writer.shouldOptimizeForNetworkUse = true
writer.add(to); writer.startWriting(); writer.startSession(atSourceTime: .zero)
let size = CGFloat(h) / 30, shade = NSShadow()
shade.shadowColor = NSColor(white: 0, alpha: 0.8); shade.shadowBlurRadius = size / 4; shade.shadowOffset = .zero
var n: Int64 = 0
for p in parts {
    let words = NSAttributedString(string: p.words, attributes: [.font: NSFont.systemFont(ofSize: size, weight: .medium), .foregroundColor: NSColor.white, .shadow: shade])
    for f in p.files {
        autoreleasepool {
            while !to.isReadyForMoreMediaData { usleep(2000) }
            var b: CVPixelBuffer?
            CVPixelBufferPoolCreatePixelBuffer(nil, pool.pixelBufferPool!, &b)
            CVPixelBufferLockBaseAddress(b!, [])
            let c = CGContext(data: CVPixelBufferGetBaseAddress(b!), width: w, height: h, bitsPerComponent: 8, bytesPerRow: CVPixelBufferGetBytesPerRow(b!), space: CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: CGImageAlphaInfo.premultipliedFirst.rawValue | CGBitmapInfo.byteOrder32Little.rawValue)!
            c.draw(picture(p.dir + "/" + f), in: CGRect(x: 0, y: 0, width: w, height: h))
            NSGraphicsContext.current = NSGraphicsContext(cgContext: c, flipped: false)
            words.draw(at: NSPoint(x: size, y: size * 0.8))
            NSGraphicsContext.current = nil
            CVPixelBufferUnlockBaseAddress(b!, [])
            pool.append(b!, withPresentationTime: CMTime(value: n, timescale: rate))
            n += 1
        }
    }
}
to.markAsFinished()
let done = DispatchSemaphore(value: 0)
writer.finishWriting { done.signal() }
done.wait()
print(a[1], n, "pictures", writer.status == .completed ? "ok" : "\(String(describing: writer.error))")
