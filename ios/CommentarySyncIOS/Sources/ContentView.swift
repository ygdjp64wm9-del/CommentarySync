import SwiftUI
#if canImport(AVFoundation)
import AVFoundation
#endif

public struct ContentView: View {
    @State private var manager = AutoSyncManager()
    @State private var delayInput: Double = 0.0
    @State private var statusText: String = "جاهز"
    @State private var isRecording = false
    @State private var audioEngine: AudioEngineManager?

    public init() {}

    public var body: some View {
        NavigationStack {
            VStack(spacing: 20) {
                VStack(spacing: 6) {
                    Text("CommentarySync iOS")
                        .font(.title2.bold())
                    Text(statusText)
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                        .multilineTextAlignment(.center)
                }

                VStack(alignment: .leading, spacing: 8) {
                    Text("التأخير المقدّر: \(delayInput, specifier: "%.1f")s")
                        .font(.headline)
                    Slider(value: $delayInput, in: -10.0...10.0, step: 0.5)
                        .onChange(of: delayInput) { _, newValue in
                            manager.updateEstimatedDelay(newValue)
                        }
                }

                Button(action: toggleRecording) {
                    Label(
                        isRecording ? "إيقاف الميكروفون" : "بدء المزامنة بالصوت",
                        systemImage: isRecording ? "mic.slash.fill" : "mic.fill"
                    )
                    .frame(maxWidth: .infinity)
                }
                .buttonStyle(.borderedProminent)
            }
            .padding()
        }
    }

    private func toggleRecording() {
        if isRecording {
            audioEngine?.stopRecording()
            isRecording = false
            statusText = "تم إيقاف الميكروفون"
            return
        }

        requestMicrophonePermission { granted in
            guard granted else {
                isRecording = false
                statusText = "تم رفض إذن الميكروفون. فعّله من الإعدادات."
                return
            }

            let engine = audioEngine ?? AudioEngineManager(syncManager: manager)
            audioEngine = engine

            do {
                try engine.startRecording()
                isRecording = true
                statusText = "جاري التقاط الصوت ومزامنته..."
            } catch {
                isRecording = false
                statusText = "تعذر تشغيل الميكروفون: \(error.localizedDescription)"
            }
        }
    }

    private func requestMicrophonePermission(completion: @escaping (Bool) -> Void) {
        #if canImport(AVFoundation) && os(iOS)
        if #available(iOS 17.0, *) {
            AVAudioApplication.requestRecordPermission { granted in
                DispatchQueue.main.async { completion(granted) }
            }
        } else {
            AVAudioSession.sharedInstance().requestRecordPermission { granted in
                DispatchQueue.main.async { completion(granted) }
            }
        }
        #else
        completion(true)
        #endif
    }
}
