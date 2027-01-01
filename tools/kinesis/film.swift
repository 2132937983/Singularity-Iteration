// SPDX-License-Identifier: Apache-2.0
// 0.1.11.468: pictures into a film (H.264). swift tools/kinesis/film.swift OUT.mp4 RATE FOLDER... : all pictures of the folders, in the order of their names.
import AVFoundation
import CoreImage
import Foundation

let a = CommandLine.arguments
guard a.count > 3, let rate = Int32(a[2]) else { print("film.swift OUT.mp4 RATE FOLDER..."); exit(2) }
let out = URL(fileURLWithPath: a[1])
var files: [URL] = []
for folder in a[3...] {
    let all = try FileManager.default.contentsOfDirectory(at: URL(fileURLWithPath: folder), includingPropertiesForKeys: nil)
    files += all.filter { ["jpg", "png"].contains($0.pathExtension) }.sorted { $0.lastPathComponent < $1.lastPathComponent }
}
guard let first = files.first, let size = CIImage(contentsOf: first)?.extent.size else { print("no pictures"); exit(1) }
try? FileManager.default.removeItem(at: out)
let writer = try AVAssetWriter(outputURL: out, fileType: .mp4)
let w = Int(size.width) & ~1, h = Int(size.height) & ~1
let input = AVAssetWriterInput(mediaType: .video, outputSettings: [
    AVVideoCodecKey: AVVideoCodecType.h264, AVVideoWidthKey: w, AVVideoHeightKey: h,
    AVVideoCompressionPropertiesKey: [AVVideoAverageBitRateKey: w * h * 3, AVVideoProfileLevelKey: AVVideoProfileLevelH264HighAutoLevel, AVVideoMaxKeyFrameIntervalKey: Int(rate) * 2],
])
input.expectsMediaDataInRealTime = false
let adaptor = AVAssetWriterInputPixelBufferAdaptor(assetWriterInput: input, sourcePixelBufferAttributes: [
    kCVPixelBufferPixelFormatTypeKey as String: kCVPixelFormatType_32BGRA, kCVPixelBufferWidthKey as String: w, kCVPixelBufferHeightKey as String: h,
])
writer.add(input)
guard writer.startWriting() else { print(writer.error as Any); exit(1) }
writer.startSession(atSourceTime: .zero)
let context = CIContext()
for (i, f) in files.enumerated() {
    autoreleasepool {
        while !input.isReadyForMoreMediaData { usleep(2000) }
        var buffer: CVPixelBuffer?
        CVPixelBufferPoolCreatePixelBuffer(nil, adaptor.pixelBufferPool!, &buffer)
        guard let b = buffer, let picture = CIImage(contentsOf: f) else { return }
        context.render(picture, to: b, bounds: CGRect(x: 0, y: 0, width: w, height: h), colorSpace: CGColorSpace(name: CGColorSpace.sRGB))
        adaptor.append(b, withPresentationTime: CMTime(value: CMTimeValue(i), timescale: rate))
    }
}
input.markAsFinished()
let done = DispatchSemaphore(value: 0)
writer.finishWriting { done.signal() }
done.wait()
print(out.path, files.count, "pictures", writer.status == .completed ? "ok" : String(describing: writer.error))
