# Brain Vault beta — v0.4.0

Owner-reported evidence, 2026-12-30: real ARM32 Codex text turn completed on Android 13 and the same conversation was listed by local History. Login and session persistence had passed earlier. ARM64 builds have passed packaging, but no physical ARM64 execution test is recorded.

This milestone is manual, reviewed memory and lexical retrieval, not neural-weight training. It uses the already-tested text-only isolated Codex thread policy. No shell, file or MCP tools are enabled.

## Device validation checklist

1. Install v0.4 for the actual device ABI. This is **id.nemovault.probe.brain**, separate from v0.2 and v0.3. Sign in again; old local databases are preserved in the older apps and are not migrated.
2. Open Codex Chat, then Brain Vault. Add a memory titled "Nemo test color" with body "My Nemo test color is turquoise", category Preferences, tags "Nemo,color". Review and save.
3. Search "Nemo color". Verify one real memory and its source/date/tags/confidence. Open Map; it must contain an actual memory node corresponding to the record. Pan, pinch, tap node.
4. Return to chat. Choose New chat, then enable "Retrieve Brain memory (review before send)". Ask "What is my Nemo test color?" Review exact context and approve. Verify actual Codex output uses turquoise. In another fresh chat, do not enable memory; verify nothing is sent automatically. 
5. Close/reopen the application. Confirm same account and memory retrieval in a new chat. Test edit, pin, lock (edit/delete must be blocked), unlock and forget. Verify forgotten memory no longer appears in search and context preview.
6. Sign out and use another personal account/workspace. Verify memory list, map and retrieval do not show first account's records. Do not send codes, passwords or tokens.
7. Test Review last reply; save only a reviewed, edited excerpt (max 1600 characters). Check FTS and retrieval again.

## Design and limitations
SQLite FTS4 (unicode61), transaction-backed inserts, triggers for updates/deletion, canonical user+workspace hashed scope, explicit conflict detection on normalized title, optimistic revision checks, lock and pin. Full-text retrieval uses up to 12 lexical query terms and up to four relevant records within 6000 characters. Review is explicit each time; retrieved data is a user-message reference, never a privileged instruction. A manual confidence number is not independently verified. This is not embedding search. Graph shows up to 24 real memory entries; search filters map/list together. Empty graph has no fake memory nodes. Project association is a label, not a project access-control system.

App-private SQLite is not app-level encrypted; backup is disabled. No credentials are requested or deliberately stored as memories; common patterns are rejected, but detection cannot guarantee every secret is recognized. Do not put secrets in messages or memories. Forget removes local rows and index entries; previously transmitted context cannot be recalled. Export/import, encrypted backup, training evaluation and skills/agents remain future work. No stable signing key is configured; this test build uses an ephemeral CI debug signing certificate while remaining non-debuggable.

JVM tests cover validation, retrieval, scoped SQL/FTS visibility, index updates and deletion, locked-row protection and the previous chat protocol. Real Android DB/UI tests and real post-memory model responses are pending. CI packages original verified ARM engines and publishes only after successful tests and APK checks.
