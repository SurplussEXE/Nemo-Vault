# v0.8 Agentic Workspace

Install matching ARM32 or ARM64 APK. Separate app ID, sign in again; previous beta databases remain separate. Same-account memory exports are available in v0.8 and later clients that support this format; v0.7 and earlier cannot export with this feature. No stable production signing yet.

## Workspace
Brain and Agents shortcuts remain, Training Lab, Skills, Developer Studio, MCP Hub, review and Brain backup are in Workspace. Compact navigation increases chat space.

## RuStudio
Follow v0.7 pairing steps. Use a disposable local place, verify target. Expanded tools are advertised only when supported by the server. A tool-enabled task can inspect shallow game hierarchy, read Part/Model properties and existing script source by exact ID. Opt into write access and approve individual calls. Create a Model under Workspace, create anchored Parts under an inspected Model ID, update position/size/color of a Part, or replace source of an existing script. Source preview includes full old and proposed text (up to 6000 chars); state rechecked before write, verified readback for script source. Part edits return actual readback. No execution, Play, terminal, deletion, arbitrary properties, cloud or live Team Create writes. Local edit only, maximum 12 calls per task. If a request times out, inspect the place before retrying; no automatic write retries. Best-effort optimistic check, not server-side transactional locking.

## Automatic Reviewer
Create starter profiles. Assign Developer a task and tick Automatically review once with Reviewer. Review combined authorization: at most two Codex turns, second receives first completed response and tool status summary, optional RuStudio inspection if first enabled it, no writes for Reviewer. No background loops. Stop cancels active turn; the second starts only after first recorded COMPLETED and only in active UI. Task history shows source.

## Brain Vault backup
Workspace -> Brain backup -> Export. Explicitly select output document. Plain JSON up to 100 memories, account/workspace fingerprint, metadata, no tokens, conversation history or skills. Keep file private. Import only with same verified account/workspace, preview titles then import. Existing titles are skipped, no overwrite. Import transactional. Verify search, graph, flags and second-account rejection. 
Physical tests not yet verified for new features. CI tests cover validation and APK packaging; not a claim of successful live MCP calls.
