# Runtime investigation
Official protocol: https://learn.chatgpt.com/docs/app-server
Engine upstream: https://github.com/openai/codex
Pinned experimental release: https://github.com/openai/codex/releases/tag/rust-v0.180.0

The local Linux smoke test used a fresh HOME/CODEX_HOME and Codex 0.172.0-alpha.2. initialize returned Linux x86_64 identity, account/read returned null account and requiresOpenaiAuth=true, exit zero. This proves the protocol only.

Android candidate uses the official MUSL standalone app-server archive, exact SHA-256 checked, no modification. Its executable is installed via Android native library extraction; the regular app process launches it with a dedicated clean environment. No privileges or sandbox relaxations. The API 30 x86_64 AOSP ATD emulator gate tests execution and protocol. A positive result establishes only this candidate's handshake; later tests must separately establish support for browser/device code authentication, TLS and certificates, streamed turns, and enforceable least-privilege sandbox on a real device. If it fails, investigate a supported native Android target upstream and Android-compatible sandbox. No external host fallback.

Device-code auth reference: account/login/start type chatgptDeviceCode. Do not expose or copy tokens. No login in this offline gate.

## CI boot troubleshooting
The first API 29 Google APIs CI run built the APK but repeatedly could not detect emulator-5554 during startup. Runtime compatibility was not established. The next workflow uses a lighter API 30 AOSP ATD image, verifies KVM, caps boot at 180 seconds, enables emulator verbose diagnostics, and uploads the diagnostic APK before attempting emulator startup. API 29 and physical-device support remain unverified.

CI run 52559048879: the API 30 AOSP ATD emulator completed boot (34,073 ms) with working KVM. APK built, installed, and the instrumentation test executed. The engine process exited before responding to initialize (EOFException), so runtime validation FAILED. The next diagnostic reports the child exit code and up to 2 KiB stderr only in the clean offline instrumentation test; the interactive UI does not expose engine stderr. No login or chat work is authorized until this gate passes.

CI run 52560465079: diagnostic APK built successfully; emulator startup failed because the runner had 6007.39 MB available and the default userdata image required 7372.80 MB. No engine test executed in that run. Limit the AVD userdata partition to 3072M and check free disk space before startup.

CI run 52561957515: the emulator still required 7372.80 MB despite the 3072M AVD setting; only 6043 MB remained. Reclaim unneeded preinstalled toolchains on the ephemeral hosted runner and require 9000 MB available before launching. No Codex runtime result was obtained.

CI run 52563194428: disk cleanup worked, boot completed in 27,363 ms, build and APK installation passed. Instrumentation reached the engine, which exited 159 with IOException and empty stderr. This is consistent with SIGSYS (signal 31), but a seccomp violation has not yet been confirmed. Capture the fresh emulator crash buffer and filtered logcat before shutdown. Do not disable Android seccomp, SELinux or agent sandbox. If the Linux-musl candidate is incompatible, investigate an Android-native Rust/NDK build rather than relaxing Android restrictions. Reference: https://source.android.com/docs/core/tests/debug/native-crash

CI run 52564951342 reproduced exit 159 (EOFException, no stderr) after a successful 27.528-second boot. Crash logs did not identify a specific syscall. Retire repeated automatic Linux MUSL probe runs; retain that workflow for manual historical reproduction. Begin an unmodified upstream Rust ARM64 Android cargo check using NDK 27.2.12479018 (API 26 compiler), pinned Codex commit cc8ab2ea5654c15673ca3095fee461c88429a0c3. This is compile feasibility only; a successful result is not a build, APK, valid sandbox, or verified login. Do not bypass sandbox or edit auth. Investigate dependency errors before designing a native engine port.

Native CI 52566665589: NDK 27.2 and Rust 1.99.1 installed, ARM64 Android rust-std downloaded, upstream git dependencies fetched. Cargo exited 101 before compilation because the existing lockfile needs resolution and --locked forbade changes. Next compile check allows Cargo to resolve in the temporary upstream checkout only and archives Cargo.lock plus its diff for review; it neither edits upstream source nor claims reproducible release readiness.

Native CI 52569161798: Cargo successfully resolved dependencies and compiled many Rust crates. It stopped at openssl-sys 0.9.118 because target OpenSSL was absent; host pkg-config cannot supply Android libraries. The next check temporarily enables openssl-sys vendored for Android alone and uses NDK Clang/LLVM tools. No TLS checks or security features are disabled. The Android-only manifest diff and lockfile are archived for review. Runtime certificate trust and TLS verification remain untested.

Native CI 52571821453: vendored OpenSSL progressed; mxc-sdk failed E0433 on three calls to desktop-only policy hash logging in dispatch.rs. Upstream supports execution on Windows/Linux/macOS and explicitly rejects unsupported hosts before those logging calls. The next check applies the matching desktop-only cfg to those three statements in the pinned MXC checkout, without changing host support or any execution path. Use the pinned local MXC dependency and archive exact diffs. This is a compile-only compatibility fix, NOT Android sandbox support. No tools or user tasks may execute until a real fail-closed Android containment design is implemented and tested.
