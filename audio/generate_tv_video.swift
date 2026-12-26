import AVFoundation
import CoreGraphics
import CoreText
import Foundation
import AppKit

struct EventItem: Decodable {
    let id: String
    let start_s: Double
    let end_s: Double
}

struct TrackInfo: Decodable {
    let file: String
    let sample_rate: Int
    let duration_s: Double
    let events: [EventItem]
}

struct Manifest: Decodable {
    let tracks: [String: TrackInfo]
}

struct Slide {
    let start: Double
    let end: Double
    let stepTag: String
    let title: String
    let subtitle: String
    let accentHex: UInt32
    let leftActive: Bool
    let rightActive: Bool
    let inverted: Bool
}

func nsColor(_ hex: UInt32, alpha: CGFloat = 1.0) -> NSColor {
    let r = CGFloat((hex >> 16) & 0xFF) / 255.0
    let g = CGFloat((hex >> 8) & 0xFF) / 255.0
    let b = CGFloat(hex & 0xFF) / 255.0
    return NSColor(red: r, green: g, blue: b, alpha: alpha)
}

func drawSlide(_ slide: Slide, currentTime: Double, duration: Double, width: Int, height: Int, ctx: CGContext) {
    let w = CGFloat(width)
    let h = CGFloat(height)

    // Background gradient
    let colorSpace = CGColorSpaceCreateDeviceRGB()
    let bgColors = [nsColor(0x0B1020).cgColor, nsColor(0x131B30).cgColor] as CFArray
    if let grad = CGGradient(colorsSpace: colorSpace, colors: bgColors, locations: [0.0, 1.0]) {
        ctx.drawLinearGradient(grad, start: CGPoint(x: 0, y: h), end: CGPoint(x: w, y: 0), options: [])
    }

    // Subtle accent glow bar at top
    ctx.setFillColor(nsColor(slide.accentHex, alpha: 0.92).cgColor)
    ctx.fill(CGRect(x: 0, y: h - 8, width: w, height: 8))

    // Draw using AppKit graphics context (top-left friendly helper)
    let nsCtx = NSGraphicsContext(cgContext: ctx, flipped: false)
    NSGraphicsContext.saveGraphicsState()
    NSGraphicsContext.current = nsCtx

    // Brand header
    let brandAttrs: [NSAttributedString.Key: Any] = [
        .font: NSFont.systemFont(ofSize: 22, weight: .semibold),
        .foregroundColor: nsColor(0x94A3B8)
    ]
    ("PHASECHECK  •  STEREO WIRING & POLARITY CHECK" as NSString)
        .draw(at: NSPoint(x: 72, y: h - 78), withAttributes: brandAttrs)

    // Step pill
    let pillRect = NSRect(x: 72, y: h - 160, width: 260, height: 42)
    let pillPath = NSBezierPath(roundedRect: pillRect, xRadius: 21, yRadius: 21)
    nsColor(slide.accentHex, alpha: 0.18).setFill()
    pillPath.fill()
    nsColor(slide.accentHex, alpha: 0.70).setStroke()
    pillPath.lineWidth = 2
    pillPath.stroke()

    let pillAttrs: [NSAttributedString.Key: Any] = [
        .font: NSFont.systemFont(ofSize: 18, weight: .bold),
        .foregroundColor: nsColor(slide.accentHex)
    ]
    let pillSize = (slide.stepTag as NSString).size(withAttributes: pillAttrs)
    (slide.stepTag as NSString).draw(
        at: NSPoint(x: pillRect.midX - pillSize.width / 2, y: pillRect.midY - pillSize.height / 2),
        withAttributes: pillAttrs
    )

    // Main title
    let titleAttrs: [NSAttributedString.Key: Any] = [
        .font: NSFont.systemFont(ofSize: 60, weight: .bold),
        .foregroundColor: nsColor(0xF8FAFC)
    ]
    (slide.title as NSString).draw(at: NSPoint(x: 72, y: h - 275), withAttributes: titleAttrs)

    // Subtitle
    let subAttrs: [NSAttributedString.Key: Any] = [
        .font: NSFont.systemFont(ofSize: 28, weight: .regular),
        .foregroundColor: nsColor(0xCBD5E1)
    ]
    (slide.subtitle as NSString).draw(
        in: NSRect(x: 72, y: h - 385, width: w - 144, height: 95),
        withAttributes: subAttrs
    )

    // Speaker visualizers (LEFT & RIGHT cabinets)
    func drawSpeaker(centerX: CGFloat, label: String, active: Bool, inverted: Bool) {
        let boxW: CGFloat = 210
        let boxH: CGFloat = 200
        let boxY: CGFloat = 128
        let rect = NSRect(x: centerX - boxW / 2, y: boxY, width: boxW, height: boxH)
        let path = NSBezierPath(roundedRect: rect, xRadius: 24, yRadius: 24)
        nsColor(active ? 0x1E293B : 0x111827).setFill()
        path.fill()
        nsColor(active ? (inverted ? 0xF59E0B : slide.accentHex) : 0x334155, alpha: active ? 0.95 : 0.6).setStroke()
        path.lineWidth = active ? 5 : 2
        path.stroke()

        // Woofer circle
        let wooferR: CGFloat = 52
        let wooferRect = NSRect(x: centerX - wooferR, y: boxY + 34, width: wooferR * 2, height: wooferR * 2)
        let wooferPath = NSBezierPath(ovalIn: wooferRect)
        nsColor(active ? (inverted ? 0xF59E0B : slide.accentHex) : 0x1E293B, alpha: active ? 0.25 : 0.8).setFill()
        wooferPath.fill()
        nsColor(active ? (inverted ? 0xFBBF24 : slide.accentHex) : 0x475569).setStroke()
        wooferPath.lineWidth = 4
        wooferPath.stroke()

        // Dust cap / polarity symbol
        let sym = active ? (inverted ? "−" : "+") : "·"
        let symAttrs: [NSAttributedString.Key: Any] = [
            .font: NSFont.systemFont(ofSize: active ? 54 : 36, weight: .bold),
            .foregroundColor: nsColor(active ? 0xFFFFFF : 0x475569)
        ]
        let ss = (sym as NSString).size(withAttributes: symAttrs)
        (sym as NSString).draw(at: NSPoint(x: centerX - ss.width / 2, y: boxY + 34 + wooferR - ss.height / 2 + 2), withAttributes: symAttrs)

        // Label above woofer
        let lblAttrs: [NSAttributedString.Key: Any] = [
            .font: NSFont.systemFont(ofSize: 22, weight: .bold),
            .foregroundColor: nsColor(active ? 0xF8FAFC : 0x64748B)
        ]
        let ls = (label as NSString).size(withAttributes: lblAttrs)
        (label as NSString).draw(at: NSPoint(x: centerX - ls.width / 2, y: boxY + boxH - 46), withAttributes: lblAttrs)
    }

    drawSpeaker(centerX: w * 0.30, label: "LEFT SPEAKER", active: slide.leftActive, inverted: false)
    drawSpeaker(centerX: w * 0.70, label: "RIGHT SPEAKER", active: slide.rightActive, inverted: slide.inverted)

    // Bottom AVR hint + progress bar
    let hintAttrs: [NSAttributedString.Key: Any] = [
        .font: NSFont.systemFont(ofSize: 18, weight: .medium),
        .foregroundColor: nsColor(0x94A3B8)
    ]
    ("AVR tip: set Sound Mode to Stereo or Direct (not Dolby Surround / Multi-Ch Stereo)." as NSString)
        .draw(at: NSPoint(x: 72, y: 68), withAttributes: hintAttrs)

    let timeStr = String(format: "%02d:%02d / %02d:%02d", Int(currentTime) / 60, Int(currentTime) % 60, Int(duration) / 60, Int(duration) % 60)
    let ts = (timeStr as NSString).size(withAttributes: hintAttrs)
    (timeStr as NSString).draw(at: NSPoint(x: w - 72 - ts.width, y: 68), withAttributes: hintAttrs)

    // Progress bar
    let barRect = NSRect(x: 72, y: 40, width: w - 144, height: 10)
    let barBg = NSBezierPath(roundedRect: barRect, xRadius: 5, yRadius: 5)
    nsColor(0x1E293B).setFill()
    barBg.fill()

    let frac = max(0.0, min(1.0, currentTime / max(0.001, duration)))
    if frac > 0.002 {
        let fgRect = NSRect(x: 72, y: 40, width: max(10, (w - 144) * CGFloat(frac)), height: 10)
        let fg = NSBezierPath(roundedRect: fgRect, xRadius: 5, yRadius: 5)
        nsColor(slide.accentHex).setFill()
        fg.fill()
    }

    NSGraphicsContext.restoreGraphicsState()
}

func makePixelBuffer(from slide: Slide, time: Double, duration: Double, width: Int, height: Int, pool: CVPixelBufferPool) -> CVPixelBuffer? {
    var pxBuf: CVPixelBuffer?
    let status = CVPixelBufferPoolCreatePixelBuffer(kCFAllocatorDefault, pool, &pxBuf)
    guard status == kCVReturnSuccess, let buffer = pxBuf else { return nil }
    CVPixelBufferLockBaseAddress(buffer, [])
    defer { CVPixelBufferUnlockBaseAddress(buffer, []) }
    guard let data = CVPixelBufferGetBaseAddress(buffer) else { return nil }
    let bytesPerRow = CVPixelBufferGetBytesPerRow(buffer)
    let colorSpace = CGColorSpaceCreateDeviceRGB()
    let bitmapInfo = CGBitmapInfo.byteOrder32Little.rawValue | CGImageAlphaInfo.premultipliedFirst.rawValue
    guard let ctx = CGContext(data: data, width: width, height: height, bitsPerComponent: 8, bytesPerRow: bytesPerRow, space: colorSpace, bitmapInfo: bitmapInfo) else {
        return nil
    }
    drawSlide(slide, currentTime: time, duration: duration, width: width, height: height, ctx: ctx)
    return buffer
}

let audioDir = URL(fileURLWithPath: #filePath).deletingLastPathComponent().path
let manifestURL = URL(fileURLWithPath: "\(audioDir)/test_manifest.json")
let wavURL = URL(fileURLWithPath: "\(audioDir)/stereo_check_full.wav")
let tempVideoURL = URL(fileURLWithPath: "\(audioDir)/_temp_video.mp4")
let outputURL = URL(fileURLWithPath: "\(audioDir)/stereo_check_tv.mp4")

let manifestData = try Data(contentsOf: manifestURL)
let manifest = try JSONDecoder().decode(Manifest.self, from: manifestData)
guard let full = manifest.tracks["full"] else {
    fatalError("Missing full track in manifest")
}

func eventStart(_ id: String) -> Double {
    full.events.first(where: { $0.id == id })?.start_s ?? 0.0
}

let totalDur = full.duration_s
let slides: [Slide] = [
    Slide(
        start: 0.0, end: eventStart("marker_left"),
        stepTag: "PREPARE",
        title: "Open PhaseCheck App",
        subtitle: "Tap the 'TV Sync' tab on your phone, turn volume to a moderate level,\nand sit centered between your left and right speakers.",
        accentHex: 0x38BDF8, leftActive: false, rightActive: false, inverted: false
    ),
    Slide(
        start: eventStart("marker_left"), end: eventStart("marker_right"),
        stepTag: "STEP 1 OF 3",
        title: "Testing LEFT Speaker",
        subtitle: "Playing 5 asymmetric polarity pulses + presence burst on LEFT only.\nVerify sound comes purely from your LEFT speaker.",
        accentHex: 0x22C55E, leftActive: true, rightActive: false, inverted: false
    ),
    Slide(
        start: eventStart("marker_right"), end: eventStart("marker_phase"),
        stepTag: "STEP 2 OF 3",
        title: "Testing RIGHT Speaker",
        subtitle: "Playing 5 asymmetric polarity pulses + presence burst on RIGHT only.\nVerify sound comes purely from your RIGHT speaker.",
        accentHex: 0x3B82F6, leftActive: false, rightActive: true, inverted: false
    ),
    Slide(
        start: eventStart("marker_phase"), end: eventStart("phase_out_low"),
        stepTag: "STEP 3A  •  LOW BAND",
        title: "IN-PHASE  (100–155 Hz)",
        subtitle: "Both speakers moving together (+ / +).\nIf wired correctly, this should sound FULL and centered.",
        accentHex: 0x22C55E, leftActive: true, rightActive: true, inverted: false
    ),
    Slide(
        start: eventStart("phase_out_low"), end: eventStart("phase_in_mid"),
        stepTag: "STEP 3A  •  LOW BAND",
        title: "OUT-OF-PHASE  (100–155 Hz)",
        subtitle: "Right channel inverted (+ / −).\nIf wired correctly, bass should sound THINNER and hollow.",
        accentHex: 0xF59E0B, leftActive: true, rightActive: true, inverted: true
    ),
    Slide(
        start: eventStart("phase_in_mid"), end: eventStart("phase_out_mid"),
        stepTag: "STEP 3B  •  MID BAND",
        title: "IN-PHASE  (160–240 Hz)",
        subtitle: "Both speakers moving together (+ / +).\nComparing loudness against the inverted pass.",
        accentHex: 0x22C55E, leftActive: true, rightActive: true, inverted: false
    ),
    Slide(
        start: eventStart("phase_out_mid"), end: eventStart("phase_in_upper"),
        stepTag: "STEP 3B  •  MID BAND",
        title: "OUT-OF-PHASE  (160–240 Hz)",
        subtitle: "Right channel inverted (+ / −).\nIf this sounds louder than IN-PHASE, one cable is swapped.",
        accentHex: 0xF59E0B, leftActive: true, rightActive: true, inverted: true
    ),
    Slide(
        start: eventStart("phase_in_upper"), end: eventStart("phase_out_upper"),
        stepTag: "STEP 3C  •  UPPER BAND",
        title: "IN-PHASE  (250–360 Hz)",
        subtitle: "Both speakers moving together (+ / +).\nFinal phase confirmation band.",
        accentHex: 0x22C55E, leftActive: true, rightActive: true, inverted: false
    ),
    Slide(
        start: eventStart("phase_out_upper"), end: eventStart("done_1"),
        stepTag: "STEP 3C  •  UPPER BAND",
        title: "OUT-OF-PHASE  (250–360 Hz)",
        subtitle: "Right channel inverted (+ / −).\nAnalyzing band difference in your PhaseCheck app.",
        accentHex: 0xF59E0B, leftActive: true, rightActive: true, inverted: true
    ),
    Slide(
        start: eventStart("done_1"), end: totalDur + 1.0,
        stepTag: "COMPLETE",
        title: "Check Your Phone Results",
        subtitle: "If IN-PHASE was weaker than OUT-OF-PHASE, power off your receiver\nand swap + / − on ONE speaker only, then run this test again.",
        accentHex: 0x22C55E, leftActive: true, rightActive: true, inverted: false
    ),
]

let fm = FileManager.default
try? fm.removeItem(at: tempVideoURL)
try? fm.removeItem(at: outputURL)

let width = 1280
let height = 720
let fps: Int32 = 10
let totalFrames = Int(ceil(totalDur * Double(fps)))

let writer = try AVAssetWriter(outputURL: tempVideoURL, fileType: .mp4)
let videoSettings: [String: Any] = [
    AVVideoCodecKey: AVVideoCodecType.h264,
    AVVideoWidthKey: width,
    AVVideoHeightKey: height,
    AVVideoCompressionPropertiesKey: [
        AVVideoAverageBitRateKey: 1_200_000,
        AVVideoProfileLevelKey: AVVideoProfileLevelH264HighAutoLevel
    ]
]
let vInput = AVAssetWriterInput(mediaType: .video, outputSettings: videoSettings)
vInput.expectsMediaDataInRealTime = false

let pbAttrs: [String: Any] = [
    kCVPixelBufferPixelFormatTypeKey as String: kCVPixelFormatType_32BGRA,
    kCVPixelBufferWidthKey as String: width,
    kCVPixelBufferHeightKey as String: height,
    kCVPixelBufferCGBitmapContextCompatibilityKey as String: true,
    kCVPixelBufferCGImageCompatibilityKey as String: true
]
let adaptor = AVAssetWriterInputPixelBufferAdaptor(assetWriterInput: vInput, sourcePixelBufferAttributes: pbAttrs)
writer.add(vInput)
writer.startWriting()
writer.startSession(atSourceTime: .zero)

guard let pool = adaptor.pixelBufferPool else {
    fatalError("Could not allocate pixel buffer pool")
}

for frameIdx in 0..<totalFrames {
    while !vInput.isReadyForMoreMediaData {
        Thread.sleep(forTimeInterval: 0.005)
    }
    let t = Double(frameIdx) / Double(fps)
    let slide = slides.first(where: { t >= $0.start && t < $0.end }) ?? slides.last!
    if let pb = makePixelBuffer(from: slide, time: t, duration: totalDur, width: width, height: height, pool: pool) {
        let pts = CMTime(value: Int64(frameIdx), timescale: fps)
        adaptor.append(pb, withPresentationTime: pts)
    }
}
vInput.markAsFinished()
let vDone = DispatchSemaphore(value: 0)
writer.finishWriting { vDone.signal() }
vDone.wait()
if writer.status != .completed {
    fatalError("Video write failed: \(String(describing: writer.error))")
}

// Mux video + high-bitrate AAC-LC stereo (320 kbps, 48 kHz) from stereo_check_full.wav
let composition = AVMutableComposition()
let videoAsset = AVURLAsset(url: tempVideoURL)
let audioAsset = AVURLAsset(url: wavURL)
guard let vTrack = videoAsset.tracks(withMediaType: .video).first,
      let aTrack = audioAsset.tracks(withMediaType: .audio).first,
      let compV = composition.addMutableTrack(withMediaType: .video, preferredTrackID: kCMPersistentTrackID_Invalid),
      let compA = composition.addMutableTrack(withMediaType: .audio, preferredTrackID: kCMPersistentTrackID_Invalid) else {
    fatalError("Failed to prepare composition tracks")
}

try compV.insertTimeRange(CMTimeRange(start: .zero, duration: videoAsset.duration), of: vTrack, at: .zero)
try compA.insertTimeRange(CMTimeRange(start: .zero, duration: audioAsset.duration), of: aTrack, at: .zero)

// Write final MP4 with explicit 320 kbps 48 kHz AAC stereo
let muxWriter = try AVAssetWriter(outputURL: outputURL, fileType: .mp4)
let vFormatHint: CMFormatDescription? = vTrack.formatDescriptions.first.map { $0 as! CMFormatDescription }
let muxVInput = AVAssetWriterInput(mediaType: .video, outputSettings: nil, sourceFormatHint: vFormatHint)
muxVInput.expectsMediaDataInRealTime = false
var stereoLayout = AudioChannelLayout()
stereoLayout.mChannelLayoutTag = kAudioChannelLayoutTag_Stereo
let layoutData = Data(bytes: &stereoLayout, count: MemoryLayout<AudioChannelLayout>.size)
let muxAInput = AVAssetWriterInput(mediaType: .audio, outputSettings: [
    AVFormatIDKey: kAudioFormatMPEG4AAC,
    AVSampleRateKey: 48000,
    AVNumberOfChannelsKey: 2,
    AVChannelLayoutKey: layoutData,
    AVEncoderBitRateKey: 320_000,
    AVEncoderAudioQualityKey: AVAudioQuality.max.rawValue
])
muxAInput.expectsMediaDataInRealTime = false
muxWriter.add(muxVInput)
muxWriter.add(muxAInput)

let vReader = try AVAssetReader(asset: videoAsset)
let vOut = AVAssetReaderTrackOutput(track: vTrack, outputSettings: nil)
vReader.add(vOut)

let aReader = try AVAssetReader(asset: audioAsset)
let aOut = AVAssetReaderTrackOutput(track: aTrack, outputSettings: [
    AVFormatIDKey: kAudioFormatLinearPCM,
    AVLinearPCMBitDepthKey: 16,
    AVLinearPCMIsFloatKey: false,
    AVLinearPCMIsNonInterleaved: false,
    AVLinearPCMIsBigEndianKey: false,
    AVSampleRateKey: 48000,
    AVNumberOfChannelsKey: 2
])
aReader.add(aOut)

muxWriter.startWriting()
muxWriter.startSession(atSourceTime: .zero)
vReader.startReading()
aReader.startReading()

let group = DispatchGroup()
let vQueue = DispatchQueue(label: "videoMux")
let aQueue = DispatchQueue(label: "audioMux")

group.enter()
muxVInput.requestMediaDataWhenReady(on: vQueue) {
    while muxVInput.isReadyForMoreMediaData {
        if let sample = vOut.copyNextSampleBuffer() {
            muxVInput.append(sample)
        } else {
            muxVInput.markAsFinished()
            group.leave()
            break
        }
    }
}

group.enter()
muxAInput.requestMediaDataWhenReady(on: aQueue) {
    while muxAInput.isReadyForMoreMediaData {
        if let sample = aOut.copyNextSampleBuffer() {
            muxAInput.append(sample)
        } else {
            muxAInput.markAsFinished()
            group.leave()
            break
        }
    }
}

group.wait()
let mDone = DispatchSemaphore(value: 0)
muxWriter.finishWriting { mDone.signal() }
mDone.wait()
try? fm.removeItem(at: tempVideoURL)

if muxWriter.status != .completed {
    fatalError("Final MP4 mux failed: \(String(describing: muxWriter.error))")
}
print("Generated \(outputURL.path) (\(String(format: "%.2f", totalDur)) s, \(width)x\(height) H.264 + 320 kbps 48 kHz AAC)")
