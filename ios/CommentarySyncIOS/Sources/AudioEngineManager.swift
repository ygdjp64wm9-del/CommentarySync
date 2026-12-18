import Foundation
#if canImport(AVFoundation)
import AVFoundation
#endif

public final class AudioEngineManager {
    private let syncManager: AutoSyncManager
    private var isRunning = false

    #if canImport(AVFoundation)
    private let engine = AVAudioEngine()
    #endif

    public init(syncManager: AutoSyncManager) {
        self.syncManager = syncManager
    }

    public func startRecording() throws {
        guard !isRunning else { return }

        #if canImport(AVFoundation) && os(iOS)
        let session = AVAudioSession.sharedInstance()
        try session.setCategory(.playAndRecord, mode: .measurement, options: [.defaultToSpeaker, .allowBluetoothHFP])
        try session.setActive(true, options: .notifyOthersOnDeactivation)

        let inputNode = engine.inputNode
        let format = inputNode.outputFormat(forBus: 0)

        inputNode.installTap(onBus: 0, bufferSize: 1024, format: format) { [weak self] buffer, _ in
            guard let self else { return }
            let samples = Self.extractPcm16(from: buffer)
            if !samples.isEmpty {
                self.syncManager.ringBuffer.pushPcm16(samples)
            }
        }

        engine.prepare()
        try engine.start()
        #endif

        isRunning = true
    }

    public func stopRecording() {
        guard isRunning else { return }

        #if canImport(AVFoundation) && os(iOS)
        engine.inputNode.removeTap(onBus: 0)
        engine.stop()
        #endif

        isRunning = false
    }

    #if canImport(AVFoundation)
    private static func extractPcm16(from buffer: AVAudioPCMBuffer) -> [Int16] {
        let frameLength = Int(buffer.frameLength)
        guard frameLength > 0 else { return [] }

        if let channelData = buffer.floatChannelData?[0] {
            var result = [Int16](repeating: 0, count: frameLength)
            for i in 0..<frameLength {
                let clamped = max(-1.0, min(1.0, channelData[i]))
                result[i] = Int16(clamped * 32767.0)
            }
            return result
        }
        return []
    }
    #endif
}
