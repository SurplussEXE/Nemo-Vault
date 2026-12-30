# Chat Beta (v0.3.0)

Owner-reported physical test (2026-12-30): ARMv7 Android 13 runtime probe PASS; Login Beta signed in a Free ChatGPT account, read real usage, and retained session after closing/reopening. ARM64 native build and APK packaging were verified; physical runtime not yet verified.

## Verify on a phone
1. Install the ABI-specific Chat Beta APK alongside the Login Beta. It has a separate application ID (id.nemovault.probe.chat), and requires another official device-code sign-in.
2. Open Codex Chat. Model list comes from App Server; individual model entitlement may still be rejected by the service. Select a model and a reported supported reasoning effort.
3. Type a small text prompt (e.g. "Reply with NEMO_CHAT_OK and a short greeting"). Verify actual streamed text and completed status, then send a follow-up referring to that response.
4. Test Stop on a longer reply; verify status, do not assume usage is refunded.
5. Reopen the app and check local History if account and workspace IDs are available. A stored transcript can be viewed/deleted, not resumed into the engine. No history is sent automatically to a new chat.
6. Sign out and sign in with another account; verify history is inaccessible across identities. Never send tokens, codes, credentials or raw logs to support.

## Safety and limits
The pinned official App Server supports experimental isolatedDynamicTools. Start uses explicit instructions, an ephemeral thread, no dynamic tools, environments=[], read-only sandbox and never-approve. Before turn/start the response must confirm isolation and read-only/no-network tool sandbox. The normal model API can still access OpenAI over HTTPS. The dynamic-only engine tool registry is empty. Any unexpected tool events or server requests are blocked and the connection is closed; no fallback to an ordinary agent thread is attempted. The command sandbox itself remains unverified. No command, file change, local project, MCP, attachments or tool execution is supported in this build. Raw reasoning and raw RPC logs are not surfaced.
Bounded single-session UI accepts 8,000 chars per prompt, 20 turns, 96,000 chars per response and a 3-minute streaming timeout with an interrupt attempt. Text is shown plainly, including literal Markdown/code; rich rendering and attachments are future work. Local SQLite transcript storage is keyed by hashed canonical userId+workspace routing account ID. History is disabled if either is absent. This is not audited encryption or a production-ready app. Tests exercise synthetic gate/stream events, not live model execution.

Engine artifacts: ARMv7 run 52668245178; ARM64 run 52584319302. CI validates SHA, ELF, APK signature, ABI and non-debuggable package and runs JVM unit tests. The login-only workflow is manual to avoid redundant packaging on chat development. The CI signing key is ephemeral; later updates may require reinstalling. No Skydive or accessibility control feature is planned.
