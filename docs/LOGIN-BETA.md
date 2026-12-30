# Personal Login Beta

2026-12-30: The owner reported PASS from a physical Xiaomi 23028RN4DG, Android 13/API 33, armeabi-v7a, for the offline engine initialization and clean account/read. ARM64 passed compilation and APK packaging, but no physical ARM64 runtime test is recorded.

This variant reuses the exact engine artifacts (ARMv7 run 52668245178, ARM64 run 52584319302). It is a separate application ID (id.nemovault.probe.auth) and does not replace the offline probe. Both builds are non-debuggable but signed with an ephemeral CI debug signing key for personal testing. A future separately signed build may require a fresh install; don't use this as a production release.

## Test
1. Install the correct APK from the Login Beta Actions artifacts. No API key, PC, Termux or proxy is required.
2. Wait for SIGNED OUT. Tap Continue with ChatGPT. The engine uses official account/login/start (chatgptDeviceCode).
3. Open the official browser sign-in page and enter the short-lived code from your own app. Enable device-code login in ChatGPT account Security settings if required; workspace restrictions must be respected. Do not share the code or authentication information.
4. Return to the app. It must confirm ChatGPT account/read and display the actual plan. Refresh usage limits if desired.
5. Close and reopen the app, confirm account/read reports the persisted login, then test Sign out and verify SIGNED OUT. Test cancellation separately.
6. If blocked, report only the stage/status; never send a sign-in code, token, account profile, or raw logs. Process death can interrupt browser authorization: reopen and check account/read before retrying.

## Safety and scope
Only the auth variant requests INTERNET. TLS uses the Android system trust store exported as PEM, not disabled verification; user-installed CA roots are not included. The engine owns its credentials under private no-backup storage using its file credential store. This is not a claim of hardware-backed token storage or audited secret handling. The UI does not read credential files, log the raw RPC stream, or export secrets. Android blocks screenshots on the sign-in screen. No server-side tool, prompt, shell, patch, MCP or generic RPC is exposed. Chat, sandbox and account isolation remain unverified and disabled. No automated real login using CI credentials.

See https://learn.chatgpt.com/docs/app-server and https://learn.chatgpt.com/docs/auth. This is a personal local client, not an endorsed app or hosted subscription-auth service. No public release is created automatically; release scope needs owner approval.
