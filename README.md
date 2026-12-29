![Nemo Vault mascot](branding/nemo.svg)

# Nemo Vault
**A brain that grows with you.**

> **AFTER ALL RED , ALL ERRORS. HERE WE HAVE NATIVE ANDROID ANTIGRAVITY MOBILE**

Project motto and intended milestone — not a claim that the runtime is working yet.

Nemo Vault is a private, independent Android-native AI workspace in development, inspired by agentic IDE workflows. It is not Google Antigravity or an official OpenAI application. Source access and any distribution require owner approval.

## Milestone 0 — standalone runtime feasibility
This is a real **offline runtime diagnostic**, not the finished AI workspace. It embeds an unmodified official Codex App Server Linux MUSL release candidate, attempts to launch it from the Android package in the regular Android app sandbox, and checks JSONL initialization and the clean account state. Linux binaries are not assumed Android-compatible. No external runtime, host, Termux, root, authentication or AI calls are used by this diagnostic.

- Local isolated Linux protocol smoke test: passed (Codex 0.172.0-alpha.2).
- Android emulator and installation: verified; the Linux MUSL engine fails handshake (exit 159).
- Native ARM64 compilation: reached MXC SDK desktop-only platform restriction after OpenSSL workaround; not yet successful.
- Login, streaming, command sandbox, Brain Vault and training: not implemented/verified.
- ARM64: candidate fetch only; no hardware test. ARM32: no supported official candidate verified.

## Build diagnostic (development computer or CI only)
Install JDK 17, Gradle 8.10.2, Android SDK platform 35 and build-tools 35.0.0. Run:
```sh
bash tools/fetch-engine.sh x86_64
gradle :app:assembleDebug
gradle :app:connectedDebugAndroidTest
```
Use an x86_64 Android emulator, API 30. CI builds the diagnostic and tests a real child process. A failed test is a blocker, not a passing milestone. The experimental ARM64 candidate can be prepared with `bash tools/fetch-engine.sh arm64-v8a` and `gradle -PprobeAbi=arm64-v8a :app:assembleDebug`; do not distribute as supported without testing.

## Roadmap
1. Prove packaged engine and enforceable command/filesystem sandbox; investigate Android-native NDK port if candidate fails.
2. Official engine-controlled ChatGPT login and real streamed conversation.
3. Account-isolated SQLite Brain Vault, retrieval, and evaluated training.
4. Brain Map, skills, agents, project editor, Git and MCP.

No secret tokens in this app. No paid service or proxy. No disabling sandbox to solve compatibility. Nemo Vault is not endorsed by OpenAI. See [security and privacy](docs/SECURITY.md) and [runtime gate](docs/RUNTIME.md).

Nemo Vault's new original development is private and not licensed for public redistribution. Earlier licensing grants are not retroactively revoked. Third-party code, including Codex, remains under its respective upstream licenses; see [LICENSE](LICENSE) and [historical Apache license text](LICENSE-APACHE-2.0.txt).
