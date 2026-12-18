import Foundation

public let SAMPLE_RATE: Int = 44100

/// تسجيل آخر 70 ثانية من التعليق الصوتي (مكافئ لـ CommentaryRingBuffer في Kotlin)
public final class CommentaryRingBuffer {
    private let capacity: Int
    private var buffer: [Float]
    private var writePos: Int = 0
    private var totalWritten: Int64 = 0
    private let lock = NSLock()

    public init(seconds: Int = 70) {
        self.capacity = max(1, seconds * SAMPLE_RATE)
        self.buffer = [Float](repeating: 0, count: self.capacity)
    }

    public func pushPcm16(_ pcm: [Int16]) {
        lock.lock()
        defer { lock.unlock() }

        for sample in pcm {
            buffer[writePos] = Float(sample) / 32768.0
            writePos = (writePos + 1) % capacity
            totalWritten += 1
        }
    }

    public func snapshotRecent(seconds: Int) -> [Float] {
        lock.lock()
        defer { lock.unlock() }

        let count = min(capacity, max(0, seconds * SAMPLE_RATE))
        if count == 0 { return [] }

        var result = [Float](repeating: 0, count: count)
        let available = Int(min(totalWritten, Int64(capacity)))
        let actualCount = min(count, available)
        if actualCount == 0 { return result }

        let startOffset = count - actualCount
        var readPos = (writePos - actualCount + capacity) % capacity
        for i in 0..<actualCount {
            result[startOffset + i] = buffer[readPos]
            readPos = (readPos + 1) % capacity
        }
        return result
    }
}

public final class AutoSyncManager {
    public let ringBuffer: CommentaryRingBuffer
    public private(set) var estimatedDelaySeconds: Double = 0.0

    public init(bufferSeconds: Int = 70) {
        self.ringBuffer = CommentaryRingBuffer(seconds: bufferSeconds)
    }

    public func updateEstimatedDelay(seconds: Double) {
        estimatedDelaySeconds = max(0.0, seconds)
    }
}
