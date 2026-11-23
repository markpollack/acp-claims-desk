# ACP claims desk

A small insurance claims application, the PetClinic for the [ACP Java SDK](https://github.com/agentclientprotocol/java-sdk):
an adjuster's desk where chat with an agent is central.

- **ACP stays inside the application.** The browser talks to ordinary REST endpoints; behind them, an in-process ACP
  client talks to one `@AcpAgent` class, which drives an agent CLI (Claude Code) over stdio.
- **Security carries through to the conversation.** Spring Security decides who may see which claim, and that decision
  shapes the agent's session and the files it can read.
- **Updates reach the UI without a new protocol.** Server-sent events into a React front end.

It starts as a Spring Boot app generated with JHipster, then ports to Quarkus and Micronaut.

Status: step 3 of 4. The domain is in [`domain/`](domain/README.md) and [`claims.jdl`](claims.jdl); the application in
`src/` is what JHipster 9.4.0 generated from it, with the sample claims and people loaded as dev data, and a chat with
the agent on each claim's page. People and permissions (step 4) come next: as generated, every signed-in user still
sees every claim through the entity pages. The gaps the app explores are in [`GAPS.md`](GAPS.md) as they are found.

## Run it

Java 21 is required; the build installs its own Node. The chat needs Claude Code, logged in, and Node.js 22 or later on
the `PATH` for its ACP adapter; the build's own Node 24 will do.

```bash
PATH=$PWD/target/node:$PATH ./mvnw   # dev profile, H2 on disk under target/h2db, http://localhost:8080
./mvnw verify                        # the backend tests; a fake agent CLI stands in for Claude Code
./npmw test                          # the React client tests
```

If port 8080 is taken, use `./mvnw -Dspring-boot.run.arguments=--server.port=8089`. To start again from the sample
data, stop the app and delete `target/h2db`. The app starts Claude Code itself, so launch it from an ordinary
shell, not from inside a Claude Code session.

## Chat with the agent

Sign in as bob, open CLM-2026-0001 and ask "Is this covered?". The answer streams into the panel beside the claim.

```
browser --REST + server-sent events--> ClaimChatResource --> ChatService
  --in-process ACP (InMemoryTransportPair)--> ClaimsAgent (@AcpAgent)
  --ACP over stdio--> Claude Code (@agentclientprotocol/claude-agent-acp)
```

- `POST /api/claims/{id}/conversation` opens your conversation about the claim and starts Claude Code for it;
  `GET .../events` is its server-sent event stream (`said`, `message`, `tool`, `permission`, `done`, `failed`);
  `POST .../messages` sends a message; `DELETE ...` ends the conversation and stops Claude Code. The browser reads the
  stream with `fetch`, so it carries the same `Authorization: Bearer` header as every other call; the token never goes
  in a URL.
- [`ClaimsAgent`](src/main/java/com/example/claimsdesk/agent/ClaimsAgent.java) is the agent class. `@NewSession`
  copies the policy wording and that claim's files from `domain/` into a new working directory under
  `target/conversations/` and starts one Claude Code session there; `@Prompt` forwards each prompt and streams Claude
  Code's updates back; `@CloseSession` and application shutdown stop the CLI.
- The person acting is taken from the server's authenticated principal and travels in `_meta`
  (`claimsdesk.actor`) on `session/new` and on every `session/prompt`. For now the chat lets the claim's assigned
  adjuster or a supervisor in, and refuses everyone else before anything reaches the agent.
- Claude Code's permission requests come back over ACP. Until step 4 adds the round trip to the UI, the application
  answers them itself with `reject` and shows each request and answer in the panel.

Settings, under `claims-desk.agent` in `application.yml`: `command` (the agent CLI and its arguments, by default
`npx -y @agentclientprotocol/claude-agent-acp@0.110.0`), `setting-sources` (none, so the operator's own Claude Code
settings do not apply), `permission-mode` (`default`), `work-root`, `domain-dir`, `start-timeout` and
`permission-answer` (`reject`).

### The working directory

The working directory decides which files are handed to the agent. The app makes no claim about filesystem isolation
between claims. What was observed with adapter 0.110.0 and Claude Code 2.1.330, probing with a synthetic marker file
outside the working directory, is in [`GAPS.md`](GAPS.md), each outcome with the configuration it was seen under.
Step 4 decides how permission requests are answered.

## Sample people

| Login | Password   | Role                   | Claims assigned                             |
| ----- | ---------- | ---------------------- | ------------------------------------------- |
| bob   | `password` | adjuster               | CLM-2026-0001, CLM-2026-0003, CLM-2026-0005 |
| doug  | `password` | adjuster               | CLM-2026-0002, CLM-2026-0004                |
| alice | `password` | supervisor             | none; sees all five                         |
| admin | `admin`    | JHipster administrator | none                                        |
| user  | `user`     | JHipster default user  | none                                        |

The people, the five claims and their evidence load only in dev (the `faker` Liquibase context). As generated, the
entity pages and REST resources let any signed-in user see every claim; restricting adjusters to their own claims is
step 4.

[`JHIPSTER.md`](JHIPSTER.md) is the README JHipster generated: the project structure, development with `./npmw`,
Docker, and the other build options. Running the generator again with `--force` overwrites `README.md`.

Synthetic data only.
