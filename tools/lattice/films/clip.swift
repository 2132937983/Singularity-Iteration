// swift clip.swift IN.mp4 DIR FROM SECONDS RATE WIDTH: a few seconds of a film as PNG files (loop.py makes an animated WebP of them).
import AVFoundation
import ImageIO
let a = CommandLine.arguments
guard a.count > 6, let from = Double(a[3]), let long = Double(a[4]), let rate = Double(a[5]), let wide = Double(a[6]) else { print("clip.swift IN DIR FROM SECONDS RATE WIDTH"); exit(2) }
let g = AVAssetImageGenerator(asset: AVURLAsset(url: URL(fileURLWithPath: a[1])))
g.requestedTimeToleranceBefore = .zero; g.requestedTimeToleranceAfter = .zero; g.maximumSize = CGSize(width: wide, height: wide)
try FileManager.default.createDirectory(atPath: a[2], withIntermediateDirectories: true)
let done = DispatchSemaphore(value: 0)
Task { do {
    for i in 0..<Int(long * rate) {
        let image = try await g.image(at: CMTime(seconds: from + Double(i) / rate, preferredTimescale: 600)).image
        let d = CGImageDestinationCreateWithURL(URL(fileURLWithPath: String(format: "%@/%04d.png", a[2], i)) as CFURL, "public.png" as CFString, 1, nil)!
        CGImageDestinationAddImage(d, image, nil); CGImageDestinationFinalize(d)
    }
    done.signal()
} catch { print(a[1], error); exit(1) } }
done.wait()
