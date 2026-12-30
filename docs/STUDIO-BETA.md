# v0.7 Developer Studio / RuStudio MCP Beta

Install the APK matching Android ABI. Separate app ID; prior memory data stays in earlier installs. Sign in again. No official endorsement, no paid service, no auth proxy.

## RuStudio connection (physical test pending)
1. Open your own disposable local test place in RuStudio; enable MCP. In MCP General wait for Remote Relay connected. Copy the actual HTTPS Remote Relay Endpoint URL and Copy Token separately. Never paste credentials in chat or public logs.
2. In Nemo Vault -> Open Codex Chat -> MCP Hub, paste endpoint and token into the private fields. Connect and identify target. Confirm title, platform and Workspace ID. Test connection / inspect Workspace.
3. Agents -> Developer -> Assign task. Check Enable RuStudio tools; leave write unchecked. Ask "Inspect Workspace and report the existing parts using the tool." Review dispatch. Verify actual tool outcomes, not just prose.
4. For an authorized local edit-only place, select Enable RuStudio tools and Allow proposed Part creations. Ask "Create one anchored orange Part named NemoTest at [0,5,0], size [4,2,4]." Review prompt, then approve exactly one write showing target and arguments. Check Part actually appears in RuStudio; no success on timeout. If RuStudio requests its own confirmation, approve only the matching operation. The user may need to switch between applications; Android may suspend either app. If connection fails, reconnect and inspect before retrying.
5. Handoff completed task to Reviewer, enable read tools, ask it to verify scene. Both operate on the same approved target one at a time. Shared Brain memories require review as before.

The relay source documents bearer token and MCP handshake (2025-11-25/2025-06-18/2025-03-26), session_info and get_tree. Client uses HTTPS only, no redirects; JSON and bounded SSE. No generic OAuth, session URLs and tokens remain only in process memory, not sent to Codex. Target rechecked by platform/pid/title/file/place/project/mode/datamodel and Workspace ID immediately before each operation. This is best-effort identity verification, not server transaction locking. Do not switch projects during a tool call. Only local edit places allow new anchored Part writes; no cloud/live Team Create, scripts, delete, modify existing parts, arbitrary tools, shell, file transfer or terminal. Max eight calls per turn, explicit per-write approval, no automatic retry. Unknown outcomes must be inspected manually. A killed app may leave an unconfirmed audit record; a write already sent cannot be cancelled reliably.

## Local editor
Open a selected UTF-8 file up to 24000 characters. Edit in the draft editor; export to a user-chosen document with Android's Create Document picker. Prepare Codex review inserts the selected text (up to 6000 chars) into chat for explicit review, no automatic file change. Draft stays in memory during the activity; save a copy before closing. No project-wide editor, syntax highlighting, diff/patch apply, Git, terminal or web preview yet.

References: https://github.com/rustudio-org/rustudio (scripts/mcp-e2e.mjs, src/mcp/server.rs, src/mcp/tools.rs, src/mcp/exec.rs, scripts/mcp-relay.mjs); official Codex protocol at pinned upstream commit cc8ab2ea5654c15673ca3095fee461c88429a0c3 (dynamic tool spec and item/tool/call response). Integration implementation is original; no copied RuStudio code.
