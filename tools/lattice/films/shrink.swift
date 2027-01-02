// swift shrink.swift IN.mp4 OUT.mp4 WIDTH BITS_PER_SECOND: the same film, smaller, for a page.
import AVFoundation
let a = CommandLine.arguments
guard a.count > 4, let wide = Int(a[3]), let bits = Int(a[4]) else { print("shrink.swift IN OUT WIDTH BITS"); exit(2) }
let asset = AVURLAsset(url: URL(fileURLWithPath: a[1])), out = URL(fileURLWithPath: a[2])
try? FileManager.default.removeItem(at: out)
let done = DispatchSemaphore(value: 0)
Task { do {
    let track = try await asset.loadTracks(withMediaType: .video)[0], size = try await track.load(.naturalSize)
    let high = Int((Double(wide) * size.height / size.width / 2).rounded()) * 2
    let reader = try AVAssetReader(asset: asset), writer = try AVAssetWriter(outputURL: out, fileType: .mp4)
    let from = AVAssetReaderTrackOutput(track: track, outputSettings: [kCVPixelBufferPixelFormatTypeKey as String: kCVPixelFormatType_420YpCbCr8BiPlanarVideoRange,
        kCVPixelBufferWidthKey as String: wide, kCVPixelBufferHeightKey as String: high])
    let to = AVAssetWriterInput(mediaType: .video, outputSettings: [AVVideoCodecKey: AVVideoCodecType.h264, AVVideoWidthKey: wide, AVVideoHeightKey: high,
        AVVideoCompressionPropertiesKey: [AVVideoAverageBitRateKey: bits, AVVideoProfileLevelKey: AVVideoProfileLevelH264HighAutoLevel, AVVideoMaxKeyFrameIntervalKey: 60]])
    to.expectsMediaDataInRealTime = false
    writer.shouldOptimizeForNetworkUse = true
    reader.add(from); writer.add(to)
    reader.startReading(); writer.startWriting(); writer.startSession(atSourceTime: .zero)
    while let b = from.copyNextSampleBuffer() {
        while !to.isReadyForMoreMediaData { usleep(2000) }
        to.append(b)
    }
    to.markAsFinished()
    await writer.finishWriting()
    print(a[2], writer.status == .completed ? "ok" : "\(String(describing: writer.error))")
    done.signal()
} catch { print(a[1], error); exit(1) } }
done.wait()
