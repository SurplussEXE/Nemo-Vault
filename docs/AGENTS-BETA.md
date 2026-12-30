# Multi-Agent Workspace Beta v0.6

Install the APK matching the Android OS ABI. This is a separate app ID from previous beta packages; sign in again. Old memory and skill records stay in the old app. No migration or stable release signing.

## Real physical-device test

1. Open Codex Chat -> Agents -> Add Developer, Designer, Reviewer, Tester. Or create your own agent (maximum 12 profiles).
2. Assign Developer: “Propose a Roblox shop system in three steps.” Review exact prompt and authorize one turn.
3. From completed result, tap Handoff / reply to another agent -> Reviewer. Ask for critique. Review the exact message including the Developer's actual saved output. Authorize. Reviewer runs in a fresh isolated thread and its own task record references the source.
4. Handoff Reviewer response back to Developer, or to Tester. Each dispatch uses one real turn and user approval. Maximum four handoff hops per chain.
5. Review the completed result into Brain Vault. Save a short titled memory such as “Roblox shop rules”. Start a task for another agent using the same keywords and check the shared Brain retrieval box. Inspect the exact outgoing context and authorize. Check the task result shows one or more references.
6. Close and reopen. Inspect task history and source handoff links. A STARTED row without a final result is unconfirmed, not a claimed success.
7. Cancel a real active task with Stop. Verify second account cannot see first account's profiles, history or Brain memories. Verify ARM64 physically.

Only one running turn at a time (chat, practice or agent task). Profiles are roles using actual supported Codex models, not separate loaded neural networks. Each task creates an independent ephemeral thread; explicit handoff and memory carry context, not implicit shared chat history. No automatic background retries or writes. Brain sharing scoped to verified account and workspace, not project-specific permissions. Output capped at 12000 characters; detected secrets or oversize output not saved or forwarded. Secret detection is heuristic. No app-level encryption or export. No profile editing/deletion in this beta; latest 100 tasks shown. Command execution, project edit tools and MCP remain disabled.
