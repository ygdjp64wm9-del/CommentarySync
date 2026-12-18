import SwiftUI

public struct ContentView: View {
    @State private var manager = AutoSyncManager(bufferSeconds: 70)
    @State private var delayInput: Double = 0.0
    @State private var statusText: String = "جاهز للمزامنة (44100 Hz)"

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
                }

                VStack(alignment: .leading, spacing: 8) {
                    Text("التأخير المقدّر: \(manager.estimatedDelaySeconds, specifier: "%.1f") ثانية")
                        .font(.headline)
                    Slider(value: $delayInput, in: 0...70, step: 0.5)
                        .onChange(of: delayInput) { _, newValue in
                            manager.updateEstimatedDelay(seconds: newValue)
                        }
                }
                .padding()
                .background(.thinMaterial, in: RoundedRectangle(cornerRadius: 12))

                HStack(spacing: 12) {
                    Button("محاكاة عينة صوتية") {
                        let dummySamples = [Int16](repeating: 1200, count: 4410)
                        manager.ringBuffer.pushPcm16(dummySamples)
                        statusText = "تمت إضافة 0.1 ثانية إلى الذاكرة"
                    }
                    .buttonStyle(.borderedProminent)

                    Button("تصفير التأخير") {
                        delayInput = 0.0
                        manager.updateEstimatedDelay(seconds: 0.0)
                        statusText = "تمت إعادة ضبط التأخير"
                    }
                    .buttonStyle(.bordered)
                }

                Spacer()
            }
            .padding()
            .navigationTitle("المزامنة")
        }
    }
}
