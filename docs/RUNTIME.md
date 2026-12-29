# Runtime investigation
Official protocol: https://learn.chatgpt.com/docs/app-server
Engine upstream: https://github.com/openai/codex
Pinned experimental release: https://github.com/openai/codex/releases/tag/rust-v0.180.0

The local Linux smoke test used a fresh HOME/CODEX_HOME and Codex 0.172.0-alpha.2. initialize returned Linux x86_64 identity, account/read returned null account and requiresOpenaiAuth=true, exit zero. This proves the protocol only.

Android candidate uses the official MUSL standalone app-server archive, exact SHA-256 checked, no modification. Its executable is installed via Android native library extraction; the regular app process launches it with a dedicated clean environment. No privileges or sandbox relaxations. The API 29 x86_64 emulator gate tests execution and protocol. A positive result establishes only this candidate's handshake; later tests must separately establish support for browser/device code authentication, TLS and certificates, streamed turns, and enforceable least-privilege sandbox on a real device. If it fails, investigate a supported native Android target upstream and Android-compatible sandbox. No external host fallback.

Device-code auth reference: account/login/start type chatgptDeviceCode. Do not expose or copy tokens. No login in this offline gate.
