# Training Beta (v0.5)
Install ARMv7 or ARM64 APK matching Android OS ABI. This is a separate app ID, not an update; sign in again. Previous Brain database and chat remain in the old app. No data migration or stable production signing yet.

## Test on physical device
1. Open Chat -> Training Lab -> New exercise. Set task to "Return only lowercase nemo" and exact criterion "NEMO". Approve one run. If model follows the task, local check fails.
2. Retry with feedback "Return only NEMO in uppercase; the evaluation is case-sensitive." Approve one run. Inspect actual answer and criterion; PASS only if exact match.
3. Review lesson for Brain Vault, edit and save. Open Brain, search Training.
4. Draft reusable skill from passed output, or create manually. Name it and save, edit another version, disable old version. Select enabled version for next chat. Review exact outgoing reference before Send. Verify behavior.
5. Import local UTF-8 Markdown/text or ZIP with one SKILL.md. Files are read as inert text only. ZIP paths and sizes are validated, never extracted; other files are ignored. Limits: 256 KiB input, 128 KiB expanded, 32 members, 12000 characters of skill text.
6. Restart: verify attempt and skill history, Brain lesson, and second account cannot access first account. A STARTED row after shutdown is not a confirmed result. Cancel a live attempt with Stop.
 
Acceptance checks are exact (trimmed, case sensitive) or contains (case sensitive). Expected answer stays local except when user explicitly includes it in task/feedback. Three attempts per exercise, one explicit authorization each. No shell, code execution, external tools, remote MCP, reviewer or automatic training loops. This improves context, not model weights. No stable update signing, migration, backup/export, project roles, or encrypted database. Only first 100 records of each kind displayed. Output exceeding cap or matching common secret patterns is not graded or persisted. Secret matching is heuristic; do not enter credentials. 
