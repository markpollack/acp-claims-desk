# ACP claims desk

A small insurance claims application, the PetClinic for the [ACP Java SDK](https://github.com/agentclientprotocol/java-sdk):
an adjuster's desk where chat with an agent is central.

- **ACP stays inside the application.** The browser talks to ordinary REST endpoints; behind them, an in-process ACP
  client talks to one `@AcpAgent` class, which drives an agent CLI (Claude Code) over stdio.
- **Security carries through to the conversation.** Spring Security decides who may see which claim, and that decision
  shapes the agent's session and the files it can read.
- **Updates reach the UI without a new protocol.** Server-sent events into a React front end.

It starts as a Spring Boot app generated with JHipster, then ports to Quarkus and Micronaut.

Status: planning. The domain is in [`domain/`](domain/README.md) and [`claims.jdl`](claims.jdl), for review; the gaps
the app explores are in `GAPS.md` as they are found.

Synthetic data only.
