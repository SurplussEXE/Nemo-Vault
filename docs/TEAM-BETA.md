# v0.9 Intelligent Agent Workspace

Install matching ABI. Separate app ID; sign in again. For memories from v0.8, export Brain JSON (Workspace > Brain backup) from v0.8 and import in v0.9 using the same verified account/workspace. Prior skills, history and task records remain in prior installs. No stable production signing; backup is unencrypted.

## Direct Agent Mode
Toggle Agent Mode on the chat screen, type task, Assign, select named profile or Team workflow. Standard Chat Mode remains text-only. Create starter roles if needed. Pair RuStudio in Workspace > MCP Hub. Permission Manager defaults to scene inspection and creation only; opt into script reads, Part edits, script edits explicitly. Task must select MCP and write permission; every write still requires confirmation. Scope is in memory and resets on pairing. Only local edit-only places allowed. No command execution, Play, scripts running or Team Create writes.

## Team workflow
Select team in Agent Mode, or Agents > Team workflow. The bounded four independent turns run Designer, Developer, Reviewer, Tester in that order. Each receives original goal, same reviewed memory references and preceding completed output plus summarized tool outcomes. Only Developer may request writes if authorized; others read only. Review the initial plan, roles, selected memory, authorized scope and budget. Four turns max, no retries, stop halts further dispatch. Chain halts on incomplete or unconfirmed write outcome. Task history links individual source tasks and team ID/stage. No parallel workers; no background execution guarantee.

## Training Lab scene evaluation
Pair an authorized place, enable inspection, select Evaluate real RuStudio object. Choose exact simple path e.g. Workspace.NemoTest and Part or Model. PASS only if actual get_tree result contains exact matching path and class. Complete query without matching entry is FAIL; incomplete result or network failure is UNSCORED. Recheck up to 3 times, and review a successful lesson into Brain Vault. This is actual scene evaluation, not model weight training.

## Graph and budget
Graph links entries with common project or exact shared tag, up to 24 real nodes/36 links; no fabricated knowledge. Mode Hemat defaults 5 MCP calls per turn (Normal 12); one active turn in both. Memory sharing and backup are account/workspace scoped. No stable upgrade signing, code execution, Git, terminal, generic OAuth MCP, encrypted backup or cross-project live write coordination. Physical verification required for new features and ARM64.
