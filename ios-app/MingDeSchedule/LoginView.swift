import SwiftUI

struct LoginView: View {
    @EnvironmentObject private var store: AppStore
    @State private var employeeId = ""
    @State private var password = ""
    @State private var admin = false
    @FocusState private var focused: Field?

    private enum Field { case employee, password }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 25) {
                    VStack(spacing: 12) {
                        Image("BrandIcon")
                            .resizable()
                            .scaledToFit()
                            .frame(width: 92, height: 92)
                            .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
                            .shadow(color: .black.opacity(0.1), radius: 8, y: 4)
                        Text("明德实验排课")
                            .mdFont(size: 34, weight: .bold)
                        Text("明德书院实践教学中心")
                            .mdFont(size: 15)
                            .foregroundStyle(Color.secondary)
                    }
                    .padding(.top, 42)

                    SectionCard {
                        Picker("登录身份", selection: $admin) {
                            Text("教师登录").tag(false)
                            Text("管理员登录").tag(true)
                        }
                        .pickerStyle(.segmented)

                        VStack(alignment: .leading, spacing: 8) {
                            Text(admin ? "管理员账号" : "教师工号")
                                .mdFont(size: 15, weight: .medium)
                            TextField(admin ? "请输入管理员账号" : "请输入教师工号", text: $employeeId)
                                .textInputAutocapitalization(.never)
                                .autocorrectionDisabled()
                                .keyboardType(admin ? .default : .numberPad)
                                .focused($focused, equals: .employee)
                                .submitLabel(.next)
                                .onSubmit { focused = .password }
                                .padding(13)
                                .background(Color.mdBackground, in: RoundedRectangle(cornerRadius: 10))
                        }
                        VStack(alignment: .leading, spacing: 8) {
                            Text("密码").mdFont(size: 15, weight: .medium)
                            SecureField("请输入密码", text: $password)
                                .focused($focused, equals: .password)
                                .submitLabel(.go)
                                .onSubmit { Task { await signIn() } }
                                .padding(13)
                                .background(Color.mdBackground, in: RoundedRectangle(cornerRadius: 10))
                        }
                        if let error = store.errorMessage {
                            Label(error, systemImage: "exclamationmark.circle.fill")
                                .mdFont(size: 13)
                                .foregroundStyle(Color.mdExam)
                                .frame(maxWidth: .infinity, alignment: .leading)
                        }
                        Button {
                            Task { await signIn() }
                        } label: {
                            Group {
                                if store.loginBusy {
                                    ProgressView().tint(.white)
                                } else {
                                    Text("登录").mdFont(size: 17, weight: .semibold)
                                }
                            }
                            .frame(maxWidth: .infinity)
                            .frame(height: 46)
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(.mdBlue)
                        .disabled(store.loginBusy || employeeId.trimmingCharacters(in: .whitespaces).isEmpty || password.isEmpty)
                    }

                    Label("课程数据与现有排课系统实时同步", systemImage: "arrow.triangle.2.circlepath")
                        .mdFont(size: 13)
                        .foregroundStyle(Color.secondary)
                }
                .padding(.horizontal, 22)
                .padding(.bottom, 30)
            }
            .background(Color.mdBackground.ignoresSafeArea())
            .scrollDismissesKeyboard(.interactively)
        }
    }

    private func signIn() async {
        focused = nil
        _ = await store.login(
            employeeId: employeeId.trimmingCharacters(in: .whitespacesAndNewlines),
            password: password,
            admin: admin
        )
    }
}

#Preview {
    LoginView().environmentObject(AppStore())
}
