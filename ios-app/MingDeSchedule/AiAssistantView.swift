import SwiftUI
import AVFoundation

struct AiChatMessage: Identifiable {
    let id: Int
    let role: String
    let content: String
    var result: [String: Any]? = nil
    var error = false
    var saved = false
}

struct PendingAiConfirmation: Identifiable {
    let id = UUID()
    let messageId: Int
    let draft: [String: Any]
    let update: Bool
}

private func aiEmptyState() -> [String: Any] {
    ["weekLabels": [String](), "weekdays": [String](), "periods": [String](), "rooms": [String]()]
}

/** 服务端可选字段可能返回 NSNull；再次请求前递归移除，避免触发字段类型校验。 */
private func aiCleanValue(_ value: Any?) -> Any? {
    guard let value, !(value is NSNull) else { return nil }
    if let object = value as? [String: Any] {
        var cleaned: [String: Any] = [:]
        for (key, item) in object {
            if let cleanedItem = aiCleanValue(item) { cleaned[key] = cleanedItem }
        }
        return cleaned
    }
    if let array = value as? [Any] {
        return array.compactMap { aiCleanValue($0) }
    }
    return value
}

private func aiSanitizedState(_ source: [String: Any]?) -> [String: Any] {
    var cleaned = aiCleanValue(source) as? [String: Any] ?? [:]
    for key in ["weekLabels", "weekdays", "periods", "rooms"] where cleaned[key] == nil {
        cleaned[key] = [String]()
    }
    return cleaned
}

private func aiStrings(_ value: Any?) -> [String] {
    if let strings = value as? [String] { return strings }
    return (value as? [Any])?.compactMap { $0 as? String } ?? []
}

private func aiDisplay(_ value: Any?) -> String {
    if let array = value as? [Any] { return array.map { "\($0)" }.joined(separator: "、") }
    if let value, !(value is NSNull) { return "\(value)" }
    return "未修改"
}

@MainActor
final class AiAssistantViewModel: ObservableObject {
    @Published var messages = [AiChatMessage(id: 0, role: "assistant", content: "您好，我是 AI 排课助手。可以查询课程或空闲机房，也可以生成排课、调课确认单。语音可在松开后发送，也可上滑选择转文字后编辑，任何保存操作都需要您再次确认。")]
    @Published var input = ""
    @Published var sending = false
    @Published var transcribing = false
    @Published var selectedRooms = Set<String>()
    @Published var editingCourse: [String: Any]? = nil
    @Published var pending: PendingAiConfirmation? = nil
    @Published var recording = false
    @Published var recordSeconds = 0
    @Published var voiceSelectionActive = false
    @Published var voiceCancelSelected = false
    @Published var voiceEditSelected = false
    @Published var transcribeForEdit = false
    @Published var alertMessage: String? = nil

    private var nextId = 1
    private var aiState = aiEmptyState()
    private var recorder: AVAudioRecorder?
    private var recordingURL: URL?
    private var recordingTask: Task<Void, Never>?
    private var requestingPermission = false

    private func append(role: String, content: String, result: [String: Any]? = nil, error: Bool = false) {
        messages.append(AiChatMessage(id: nextId, role: role, content: content, result: result, error: error))
        nextId += 1
    }

    func clear() {
        guard !sending && !transcribing && !recording else { return }
        messages = [AiChatMessage(id: 0, role: "assistant", content: "新对话已开启。请描述新的排课问题或需求。")]
        aiState = aiEmptyState()
        selectedRooms.removeAll()
        editingCourse = nil
        pending = nil
        input = ""
        nextId = 1
    }

    func send(_ raw: String) {
        let text = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !text.isEmpty, !sending, !transcribing, !recording else { return }
        guard text.count <= 2000 else { alertMessage = "单次消息不能超过 2000 字"; return }
        let requestState = aiSanitizedState(aiState)
        let history = messages.filter { $0.id != 0 && !$0.error }.suffix(4).map {
            ["role": $0.role, "content": String($0.content.prefix(600))]
        }
        append(role: "user", content: text)
        input = ""
        sending = true
        Task {
            do {
                let response = try await APIClient.shared.aiChat(message: text, history: history, state: requestState)
                let newState = aiSanitizedState(response["state"] as? [String: Any] ?? requestState)
                aiState = newState
                let valid = Set(aiStrings(newState["rooms"]))
                selectedRooms = selectedRooms.intersection(valid)
                append(role: "assistant", content: response["message"] as? String ?? "已完成查询", result: response)
            } catch {
                append(role: "assistant", content: error.localizedDescription, error: true)
            }
            sending = false
        }
    }

    func toggleRoom(_ room: String) {
        if selectedRooms.contains(room) { selectedRooms.remove(room) } else { selectedRooms.insert(room) }
        aiState["rooms"] = selectedRooms.sorted()
    }

    func toggleRoomGroup(_ rooms: [String]) {
        let group = Set(rooms)
        if selectedRooms == group {
            selectedRooms.removeAll()
        } else {
            selectedRooms = group
        }
        aiState["rooms"] = selectedRooms.sorted()
    }

    func useSelectedRooms() {
        guard !selectedRooms.isEmpty else { return }
        send("使用机房\(selectedRooms.sorted().joined(separator: "、"))生成排课确认单")
    }

    func selectCourse(_ course: [String: Any]) {
        editingCourse = course
        let changes = course["pendingChanges"] as? [String: Any]
        let weekday = changes?["weekday"] as? String ?? ""
        let period = changes?["period"] as? String ?? ""
        let room = changes?["room"] as? String ?? ""
        aiState = aiEmptyState()
        aiState["lastIntent"] = "update_course"
        aiState["editingCourseId"] = course["id"]
        aiState["editingCourseIds"] = course["ids"] as? [Any] ?? []
        aiState["weekLabels"] = changes?["weekLabels"] as? [String] ?? []
        aiState["weekdays"] = weekday.isEmpty ? [] : [weekday]
        aiState["periods"] = period.isEmpty ? [] : [period]
        aiState["rooms"] = room.isEmpty ? [] : [room]
        selectedRooms.removeAll()
        if changes != nil {
            send("按上述修改要求生成课程修改确认单")
        }
    }

    func cancelEdit() {
        editingCourse = nil
        aiState = aiEmptyState()
    }

    func requestConfirmation(messageId: Int, draft: [String: Any], update: Bool) {
        pending = PendingAiConfirmation(messageId: messageId, draft: draft, update: update)
    }

    func confirm(_ confirmation: PendingAiConfirmation, store: AppStore) {
        pending = nil
        sending = true
        Task {
            do {
                let text: String
                if confirmation.update {
                    let count = try await APIClient.shared.confirmAiUpdate(confirmation.draft)
                    text = "已确认并保存 \(count) 条课程修改，课表已刷新。"
                } else {
                    let count = try await APIClient.shared.confirmAiCreate(confirmation.draft)
                    text = "已确认并保存课程，共新增 \(count) 条课程记录，课表已刷新。"
                }
                if let index = messages.firstIndex(where: { $0.id == confirmation.messageId }) { messages[index].saved = true }
                append(role: "assistant", content: text)
                aiState = aiEmptyState()
                selectedRooms.removeAll()
                editingCourse = nil
                await store.refresh()
            } catch {
                append(role: "assistant", content: error.localizedDescription, error: true)
            }
            sending = false
        }
    }

    func startRecording() {
        guard !recording && !sending && !transcribing else { return }
        switch AVAudioSession.sharedInstance().recordPermission {
        case .denied:
            alertMessage = "未获得麦克风权限，请在系统设置中允许，或继续使用文字输入"
        case .undetermined:
            guard !requestingPermission else { return }
            requestingPermission = true
            AVAudioSession.sharedInstance().requestRecordPermission { [weak self] granted in
                Task { @MainActor in
                    self?.requestingPermission = false
                    self?.alertMessage = granted ? "麦克风已授权，请再次按住说话" : "未获得麦克风权限，可继续使用文字输入"
                }
            }
        default:
            beginRecording()
        }
    }

    private func beginRecording() {
        let session = AVAudioSession.sharedInstance()
        do {
            try session.setCategory(.record, mode: .measurement, options: [])
            try session.setActive(true)
            let url = FileManager.default.temporaryDirectory.appendingPathComponent("ai_voice_\(UUID().uuidString).m4a")
            let settings: [String: Any] = [
                AVFormatIDKey: kAudioFormatMPEG4AAC,
                AVSampleRateKey: 16000,
                AVNumberOfChannelsKey: 1,
                AVEncoderAudioQualityKey: AVAudioQuality.medium.rawValue,
            ]
            let audioRecorder = try AVAudioRecorder(url: url, settings: settings)
            guard audioRecorder.record() else { throw APIError(message: "无法开始录音") }
            recorder = audioRecorder
            recordingURL = url
            recordSeconds = 0
            voiceSelectionActive = false
            voiceCancelSelected = false
            voiceEditSelected = false
            recording = true
            recordingTask?.cancel()
            recordingTask = Task { [weak self] in
                while !Task.isCancelled {
                    try? await Task.sleep(nanoseconds: 1_000_000_000)
                    if Task.isCancelled { return }
                    guard let self, self.recording else { return }
                    self.recordSeconds += 1
                    if self.recordSeconds >= 60 {
                        self.stopRecording(send: !self.voiceCancelSelected, edit: self.voiceEditSelected)
                        return
                    }
                }
            }
        } catch {
            recorder = nil
            recordingURL = nil
            recording = false
            voiceSelectionActive = false
            voiceCancelSelected = false
            voiceEditSelected = false
            alertMessage = "无法开始录音，请检查麦克风后重试"
        }
    }

    func updateVoiceSelection(translation: CGSize) {
        guard recording else { return }
        voiceSelectionActive = translation.height < -48
        voiceCancelSelected = voiceSelectionActive && translation.width <= 0
        voiceEditSelected = voiceSelectionActive && translation.width > 0
    }

    func stopRecording(send: Bool, edit: Bool = false) {
        guard let audioRecorder = recorder else { return }
        let duration = audioRecorder.currentTime
        audioRecorder.stop()
        recorder = nil
        recording = false
        voiceSelectionActive = false
        voiceCancelSelected = false
        voiceEditSelected = false
        recordingTask?.cancel()
        recordingTask = nil
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
        guard let url = recordingURL else { return }
        recordingURL = nil
        guard send, duration >= 0.35, let attributes = try? FileManager.default.attributesOfItem(atPath: url.path),
              (attributes[.size] as? NSNumber)?.intValue ?? 0 > 0 else {
            try? FileManager.default.removeItem(at: url)
            if send { alertMessage = "录音时间太短或没有录到声音，请重新按住说话" }
            return
        }
        transcribeForEdit = edit
        transcribing = true
        Task {
            defer {
                try? FileManager.default.removeItem(at: url)
                transcribing = false
                transcribeForEdit = false
            }
            do {
                let text = try await APIClient.shared.transcribeAudio(fileURL: url)
                transcribing = false
                if text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                    alertMessage = "没有识别到有效内容，请重试"
                } else if edit {
                    input = text
                } else {
                    self.send(text)
                }
            } catch {
                alertMessage = error.localizedDescription
            }
        }
    }
}

struct AiAssistantView: View {
    @EnvironmentObject private var store: AppStore
    @ObservedObject var model: AiAssistantViewModel
    @State private var confirmingNewConversation = false

    private var canSchedule: Bool { store.user?.isAdmin == true || store.user?.canSchedule == 1 }

    var body: some View {
        VStack(spacing: 0) {
            AppHeader(title: "AI 排课助手", subtitle: "文字或语音描述需求 · 保存前需确认") {
                EmptyView()
            }
            if !canSchedule {
                Text("当前仅可查询课程和空闲机房，不能通过 AI 新增或修改课程。")
                    .mdFont(size: 12).foregroundStyle(.orange).frame(maxWidth: .infinity, alignment: .leading)
                    .padding(10).background(Color.orange.opacity(0.08))
            }
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    Button("新对话") { confirmingNewConversation = true }
                        .mdFont(size: 12).foregroundStyle(Color.mdBlue)
                        .padding(.horizontal, 11).padding(.vertical, 7)
                        .background(Color.mdSurface, in: Capsule())
                        .overlay(Capsule().stroke(Color.mdBlue.opacity(0.25)))
                        .disabled(model.sending || model.transcribing || model.recording)
                    AiPromptChip(title: "查空机房", text: "查询第18周星期三上午可容纳60人的空闲机房", input: $model.input)
                    AiPromptChip(title: "排课示例", text: "帮我排课：Java程序设计，班级计科2501，45人，第16到17周，星期二第3、4节", input: $model.input)
                    AiPromptChip(title: "修改课程", text: "修改课程", input: $model.input)
                    AiPromptChip(title: "修改示例", text: "把Java程序设计第16周星期二第3、4节的课改到第17周星期三中午", input: $model.input)
                }
                .padding(.horizontal, 12).padding(.vertical, 7)
            }
            chatList
            if let course = model.editingCourse {
                HStack {
                    Text("正在修改《\(course["courseName"] as? String ?? "")》，请输入要修改的内容")
                        .mdFont(size: 12).foregroundStyle(Color.mdBlue)
                    Spacer()
                    Button("取消", action: model.cancelEdit).mdFont(size: 12)
                }
                .padding(8).background(Color.mdBlue.opacity(0.08))
            }
            if model.transcribing {
                Label(model.transcribeForEdit ? "正在识别语音，完成后填入输入框…" : "正在识别语音，成功后直接发送…", systemImage: "waveform")
                    .mdFont(size: 12).foregroundStyle(Color.mdBlue).padding(.vertical, 4)
            }
            inputBar
        }
        .background(Color.mdBackground.ignoresSafeArea())
        .overlay {
            if model.recording {
                ZStack {
                    Color.black.opacity(0.28).ignoresSafeArea()
                    VStack(spacing: 17) {
                        Label("正在录音 \(model.recordSeconds)s", systemImage: "mic.fill")
                            .mdFont(size: 17, weight: .semibold)
                            .foregroundStyle(Color.mdBlue)
                        Text(model.voiceSelectionActive ? "继续左右移动选择，松手执行" : "松开发送 · 上滑选择取消或编辑")
                            .mdFont(size: 12).foregroundStyle(Color.secondary)
                        HStack(spacing: 12) {
                            Label("取消", systemImage: "xmark")
                                .mdFont(size: 14, weight: .medium)
                                .foregroundStyle(model.voiceSelectionActive && model.voiceCancelSelected ? Color.white : Color.primary)
                                .frame(maxWidth: .infinity).padding(.vertical, 16)
                                .background(model.voiceSelectionActive && model.voiceCancelSelected ? Color.mdBlue : Color.mdBackground, in: RoundedRectangle(cornerRadius: 14))
                            Label("转文字后编辑", systemImage: "square.and.pencil")
                                .mdFont(size: 14, weight: .medium)
                                .foregroundStyle(model.voiceSelectionActive && model.voiceEditSelected ? Color.white : Color.primary)
                                .frame(maxWidth: .infinity).padding(.vertical, 16)
                                .background(model.voiceSelectionActive && model.voiceEditSelected ? Color.mdBlue : Color.mdBackground, in: RoundedRectangle(cornerRadius: 14))
                        }
                    }
                    .padding(20)
                    .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 24))
                    .overlay(RoundedRectangle(cornerRadius: 24).stroke(Color.white.opacity(0.45)))
                    .padding(.horizontal, 20)
                    .frame(maxHeight: .infinity, alignment: .bottom)
                    .padding(.bottom, 94)
                }
                .allowsHitTesting(false)
            }
        }
        .alert("提示", isPresented: Binding(get: { model.alertMessage != nil }, set: { if !$0 { model.alertMessage = nil } })) {
            Button("知道了") { model.alertMessage = nil }
        } message: {
            Text(model.alertMessage ?? "")
        }
        .alert(item: $model.pending) { confirmation in
            Alert(
                title: Text(confirmation.update ? "确认保存课程修改？" : "确认保存这门课程？"),
                message: Text(confirmationMessage(confirmation)),
                primaryButton: .default(Text("确认保存")) { model.confirm(confirmation, store: store) },
                secondaryButton: .cancel(Text("返回检查"))
            )
        }
        .confirmationDialog("开启新对话？", isPresented: $confirmingNewConversation, titleVisibility: .visible) {
            Button("清空并开启新对话", role: .destructive, action: model.clear)
            Button("取消", role: .cancel) {}
        } message: {
            Text("当前会话内容将被清空，此操作无法撤销。")
        }
    }

    private var chatList: some View {
        ScrollViewReader { proxy in
            List {
                ForEach(model.messages) { message in
                    AiMessageRow(message: message, model: model, canSchedule: canSchedule)
                        .listRowInsets(EdgeInsets(top: 5, leading: 12, bottom: 5, trailing: 12))
                        .listRowSeparator(.hidden)
                        .listRowBackground(Color.clear)
                        .id(message.id)
                }
                if model.sending {
                    HStack(spacing: 8) {
                        ProgressView().controlSize(.small)
                        Text("正在理解需求并核对真实课表…").mdFont(size: 12).foregroundStyle(Color.secondary)
                    }
                    .listRowSeparator(.hidden).listRowBackground(Color.clear)
                }
            }
            .listStyle(.plain)
            .scrollDismissesKeyboard(.interactively)
            .onChange(of: model.messages.count) { _ in
                if let id = model.messages.last?.id {
                    withAnimation { proxy.scrollTo(id, anchor: .bottom) }
                }
            }
        }
    }

    private var inputBar: some View {
        HStack(spacing: 8) {
            TextField(
                model.editingCourse == nil ? "输入问题，长按语音" : "修改内容，长按语音",
                text: $model.input,
                axis: .vertical
            )
            .mdFont(size: 14)
            .lineLimit(1...4)
            .padding(.horizontal, 14)
            .padding(.vertical, 10)
            .background(Color.mdSurface, in: RoundedRectangle(cornerRadius: 22))
            .disabled(model.transcribing || model.recording)
            .contentShape(RoundedRectangle(cornerRadius: 22))
            .highPriorityGesture(
                LongPressGesture(minimumDuration: 0.35)
                    .onEnded { _ in
                        guard !model.sending && !model.transcribing else { return }
                        UIApplication.shared.sendAction(
                            #selector(UIResponder.resignFirstResponder),
                            to: nil,
                            from: nil,
                            for: nil
                        )
                        model.startRecording()
                    }
            )
            .simultaneousGesture(
                DragGesture(minimumDistance: 0)
                    .onChanged { value in
                        if model.recording { model.updateVoiceSelection(translation: value.translation) }
                    }
                    .onEnded { value in
                        guard model.recording else { return }
                        model.updateVoiceSelection(translation: value.translation)
                        model.stopRecording(send: !model.voiceCancelSelected, edit: model.voiceEditSelected)
                    }
            )
            .accessibilityLabel("输入问题，长按录音，直接松开发送，上滑后左滑取消或右滑转文字后编辑")

            Button { model.send(model.input) } label: {
                Image(systemName: "paperplane.fill")
                    .mdFont(size: 19)
                    .foregroundStyle(
                        model.input.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                            ? Color.secondary : Color.mdBlue
                    )
                    .frame(width: 34, height: 42)
            }
            .disabled(
                model.input.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                    || model.sending || model.transcribing || model.recording
            )
            .accessibilityLabel("发送消息")
        }
        .padding(.horizontal, 10)
        .padding(.top, 8)
        .padding(.bottom, 8)
        .background(Color.mdSurface.shadow(color: .black.opacity(0.08), radius: 3, y: -1))
    }

    private func confirmationMessage(_ confirmation: PendingAiConfirmation) -> String {
        if confirmation.update {
            let count = (confirmation.draft["ids"] as? [Any])?.count ?? 0
            return "本次将正式修改 \(count) 条课表记录，保存前会再次检查课程归属、占用与禁排规则。"
        }
        let d = confirmation.draft
        return "《\(d["courseName"] as? String ?? "")》\n\(d["classInfo"] as? String ?? "") · \((d["studentCount"] as? NSNumber)?.intValue ?? 0) 人\n机房 \(aiStrings(d["rooms"]).joined(separator: "、"))\n保存前会再次检查冲突与禁排规则。"
    }
}

private struct AiPromptChip: View {
    let title: String
    let text: String
    @Binding var input: String

    var body: some View {
        Button(title) { input = text }
            .mdFont(size: 12).foregroundStyle(Color.secondary)
            .padding(.horizontal, 11).padding(.vertical, 7)
            .background(Color.mdSurface, in: Capsule())
            .overlay(Capsule().stroke(Color.secondary.opacity(0.18)))
    }
}

private struct AiMessageRow: View {
    let message: AiChatMessage
    @ObservedObject var model: AiAssistantViewModel
    let canSchedule: Bool

    var body: some View {
        VStack(alignment: message.role == "user" ? .trailing : .leading, spacing: 6) {
            HStack {
                if message.role == "user" { Spacer(minLength: 38) }
                Text(message.content)
                    .mdFont(size: 14).lineSpacing(4)
                    .foregroundStyle(message.role == "user" ? Color.white : (message.error ? Color.mdExam : Color.primary))
                    .padding(.horizontal, 12).padding(.vertical, 9)
                    .background(message.role == "user" ? Color.mdBlue : (message.error ? Color.mdExam.opacity(0.08) : Color.mdSurface), in: RoundedRectangle(cornerRadius: 14))
                if message.role != "user" { Spacer(minLength: 38) }
            }
            if let result = message.result {
                if let availability = result["availability"] as? [String: Any] { availabilityCard(availability) }
                if let courses = result["courses"] as? [[String: Any]] { coursesCard(courses) }
                if let draft = result["draft"] as? [String: Any] { AiDraftCard(draft: draft, update: false, saved: message.saved, canSchedule: canSchedule) { model.requestConfirmation(messageId: message.id, draft: draft, update: false) } }
                if let draft = result["updateDraft"] as? [String: Any] { AiDraftCard(draft: draft, update: true, saved: message.saved, canSchedule: canSchedule) { model.requestConfirmation(messageId: message.id, draft: draft, update: true) } }
            }
        }
        .frame(maxWidth: .infinity, alignment: message.role == "user" ? .trailing : .leading)
    }

    private func availabilityCard(_ availability: [String: Any]) -> some View {
        let rooms = availability["rooms"] as? [[String: Any]] ?? []
        let roomGroups = availability["roomGroups"] as? [[String: Any]] ?? []
        return VStack(alignment: .leading, spacing: 7) {
            Text("机房可用性").mdFont(size: 13, weight: .semibold)
            Text("每间机房可按座位数 +5 人推荐；单机房可多选，连排组合可整组选择")
                .mdFont(size: 11).foregroundStyle(Color.secondary)
            ForEach(rooms.indices, id: \.self) { index in
                let room = rooms[index]
                let number = room["room"] as? String ?? ""
                let available = room["available"] as? Bool ?? false
                let seats = (room["seats"] as? NSNumber)?.intValue ?? 0
                let detailedReasons = aiStrings(room["unavailabilityReasons"])
                let reasons = detailedReasons.isEmpty ? aiStrings(room["reasons"]) : detailedReasons
                Button { model.toggleRoom(number) } label: {
                    VStack(alignment: .leading, spacing: 4) {
                        Text("\(number) · \(seats)座").mdFont(size: 12)
                        Text("空闲\((room["freeSlots"] as? NSNumber)?.intValue ?? 0)/\((room["totalSlots"] as? NSNumber)?.intValue ?? 0) · \(available ? "可选择" : "不可用")")
                            .mdFont(size: 12).foregroundStyle(available ? Color.secondary : Color.mdExam)
                        ForEach(reasons, id: \.self) { reason in
                            Text("• \(reason)")
                                .mdFont(size: 11)
                                .foregroundStyle(Color.mdExam)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(9).background(model.selectedRooms.contains(number) ? Color.mdBlue.opacity(0.13) : Color.mdBackground, in: RoundedRectangle(cornerRadius: 8))
                }
                .buttonStyle(.plain).disabled(!available)
            }
            if !roomGroups.isEmpty {
                Text("连排实验室组合推荐").mdFont(size: 13, weight: .semibold).padding(.top, 4)
                Text("组合内所有机房在全部时段同时空闲，合计容量按每间座位数 +5 人计算")
                    .mdFont(size: 11).foregroundStyle(Color.secondary)
                ForEach(roomGroups.indices, id: \.self) { index in
                    let group = roomGroups[index]
                    let groupRooms = aiStrings(group["rooms"])
                    let selected = !groupRooms.isEmpty && model.selectedRooms == Set(groupRooms)
                    Button { model.toggleRoomGroup(groupRooms) } label: {
                        VStack(alignment: .leading, spacing: 4) {
                            Text("机房 \(groupRooms.joined(separator: "、")) · 合计\((group["seats"] as? NSNumber)?.intValue ?? 0)座")
                                .mdFont(size: 12)
                            Text("共同空闲\((group["freeSlots"] as? NSNumber)?.intValue ?? 0)/\((group["totalSlots"] as? NSNumber)?.intValue ?? 0)")
                                .mdFont(size: 12).foregroundStyle(Color.secondary)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(9).background(selected ? Color.mdBlue.opacity(0.13) : Color.mdBackground, in: RoundedRectangle(cornerRadius: 8))
                    }
                    .buttonStyle(.plain).disabled(groupRooms.isEmpty)
                }
            }
            if !model.selectedRooms.isEmpty {
                Button("使用所选机房生成确认单") { model.useSelectedRooms() }
                    .buttonStyle(.borderedProminent).tint(.mdBlue).frame(maxWidth: .infinity)
            }
        }
        .padding(11).background(Color.mdSurface, in: RoundedRectangle(cornerRadius: 12))
    }

    private func coursesCard(_ courses: [[String: Any]]) -> some View {
        VStack(alignment: .leading, spacing: 7) {
            Text("选择要修改的课程（同课程同班级将整组修改）").mdFont(size: 13, weight: .semibold)
            ForEach(courses.indices, id: \.self) { index in
                let course = courses[index]
                let selected = (model.editingCourse?["id"] as? NSNumber)?.int64Value == (course["id"] as? NSNumber)?.int64Value
                Button { model.selectCourse(course) } label: {
                    VStack(alignment: .leading, spacing: 4) {
                        Text("《\(course["courseName"] as? String ?? "")》 \(course["teacherName"] as? String ?? "") · \(course["classInfo"] as? String ?? "")\n机房 \(aiStrings(course["rooms"]).joined(separator: "、")) · \((course["recordCount"] as? NSNumber)?.intValue ?? 0)条记录")
                            .mdFont(size: 12)
                        Text(selected ? "已选择，请在下方输入修改内容" : "点击选择后修改，可只修改一个属性")
                            .mdFont(size: 11).foregroundStyle(selected ? Color.mdBlue : Color.secondary)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(9).background(selected ? Color.mdBlue.opacity(0.13) : Color.mdBackground, in: RoundedRectangle(cornerRadius: 8))
                }
                .buttonStyle(.plain)
            }
        }
        .padding(11).background(Color.mdSurface, in: RoundedRectangle(cornerRadius: 12))
    }
}

private struct AiDraftCard: View {
    let draft: [String: Any]
    let update: Bool
    let saved: Bool
    let canSchedule: Bool
    let confirm: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 7) {
            HStack {
                Image(systemName: saved ? "checkmark.circle.fill" : "sparkles").foregroundStyle(Color.mdBlue)
                Text(update ? "课程修改确认单" : "排课确认单").mdFont(size: 14, weight: .bold)
                Spacer()
                Text(saved ? "已保存" : "待确认").mdFont(size: 11).foregroundStyle(Color.mdBlue)
            }
            if update {
                let original = draft["original"] as? [String: Any] ?? [:]
                Text("原课程：《\(original["courseName"] as? String ?? "")》 · \(original["classInfo"] as? String ?? "")")
                    .mdFont(size: 12).foregroundStyle(Color.secondary)
                let changes = draft["changes"] as? [String: Any] ?? [:]
                ForEach(changeFields, id: \.0) { key, label in
                    if let value = changes[key] {
                        Text("\(label)：\(aiDisplay(value))").mdFont(size: 13)
                    }
                }
            } else {
                Text("《\(draft["courseName"] as? String ?? "")》 · \(draft["teacherName"] as? String ?? "")")
                    .mdFont(size: 14, weight: .semibold)
                Text("\(draft["classInfo"] as? String ?? "") · \((draft["studentCount"] as? NSNumber)?.intValue ?? 0)人")
                    .mdFont(size: 12).foregroundStyle(Color.secondary)
                Text("机房 \(aiStrings(draft["rooms"]).joined(separator: "、"))").mdFont(size: 13)
                Text("\(aiStrings(draft["weekdays"]).joined(separator: "、")) · \(aiStrings(draft["periods"]).joined(separator: "、"))").mdFont(size: 13)
                Text(aiStrings(draft["weekLabels"]).joined(separator: "、")).mdFont(size: 12).foregroundStyle(Color.secondary)
            }
            if canSchedule {
                Button(action: confirm) {
                    Text(saved ? "课程已保存" : (update ? "核对无误，确认修改" : "核对无误，确认排课")).frame(maxWidth: .infinity)
                }
                .buttonStyle(.borderedProminent).tint(.mdBlue).disabled(saved)
            } else {
                Text("当前账号无排课权限，仅可查看此预览。").mdFont(size: 12).foregroundStyle(Color.mdExam)
            }
        }
        .padding(12).background(Color.mdBlue.opacity(0.06), in: RoundedRectangle(cornerRadius: 12))
    }

    private var changeFields: [(String, String)] {
        [("courseName", "课程"), ("teacherName", "教师"), ("classInfo", "班级"), ("studentCount", "人数"), ("room", "机房"), ("weekday", "星期"), ("period", "节次"), ("weekLabels", "周次")]
    }
}
