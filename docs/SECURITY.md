# Security and privacy
The diagnostic does not request INTERNET, storage, or broad filesystem permissions. It creates a clean short-lived profile under app cache, invokes only initialize/initialized/account/read, and deletes the profile on completion. It does not read real account tokens, print raw protocol output, collect telemetry, or export data. Android's app sandbox remains in effect, but it alone is not sufficient to isolate agent-generated commands from the app's own private data. No agent tool execution is exposed until enforceable project isolation has been tested.

The production design requires official App Server authentication with device-code or supported browser OAuth, engine-controlled credential storage, account-isolated local databases, explicit approvals, bounded tasks, and redacted logs. No host/proxy service, credential scraping, or shared master API keys. These are future requirements, not implemented features.

## Login Beta variant
See [LOGIN-BETA.md](LOGIN-BETA.md). It adds INTERNET only to the separate non-debuggable authentication variant. Official engine-managed device-code login is implemented for testing; actual login, token refresh, logout and TLS compatibility are not yet verified on a device. Private no-backup file credentials are engine-owned, not hardware-backed by this client. No command execution is exposed.

## Chat Beta
See [CHAT-BETA.md](CHAT-BETA.md). Chat is text-only using the explicitly confirmed isolated dynamic-only tool policy; no tools or local environments are registered. No fallback to ordinary agent execution. Account/workspace-scoped local transcript storage is not encrypted by this client. Real chat, sandbox, cancellation, and cross-account history isolation tests on devices remain pending.

## Brain Vault Beta
See [BRAIN-BETA.md](BRAIN-BETA.md). Memories are account/workspace-scoped, private local SQLite with FTS4, not app-level encrypted. The UI requires verified identity for operations and explicit review of context before sending it as user data. Common secret patterns are rejected, not exhaustive. No automatic training, credential memory, or privileged instruction injection. Real Android isolation, restart and retrieval tests remain pending.
