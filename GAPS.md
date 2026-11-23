# Gaps

What the app needed that the ACP Java SDK (or Agent Client) did not provide, what the app did instead, and whether it
belongs in the SDK.

| Date | Gap | What the app does | Belongs in the SDK? |
| --- | --- | --- | --- |
| 2026-11-23 | No link between an authenticated user and an ACP session. Over HTTP the principal reaches the endpoint (`AcpHttpExchange.principal()`) but not the handlers; in-process there is no user at all | A `Conversation` registry (user, claim, ACP session, working directory); identity passed in `_meta` on `session/new`; a custom argument resolver gives handlers the caller | Proposal: principal to handlers in remote mode; sessions bound to their creator; a small session registry with an owner |
| 2026-11-23 | The SDK refuses a second prompt on a busy session (`-32600`); nothing queues a shared conversation | An application queue, following Agent Client's `ConversationInbox` tutorial | Open |
