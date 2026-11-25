# ACP claims desk

A small insurance claims application, the PetClinic for the [ACP Java SDK](https://github.com/agentclientprotocol/java-sdk):
an adjuster's desk where chat with an agent is central.

- **ACP stays inside the application.** The browser talks to ordinary REST endpoints; behind them, an in-process ACP
  client talks to one `@AcpAgent` class, which drives an agent CLI (Claude Code) over stdio.
- **Security carries through to the conversation.** Spring Security decides who may see which claim, and that decision
  shapes the agent's session and the files it can read.
- **Updates reach the UI without a new protocol.** Server-sent events into a React front end.

It starts as a Spring Boot app generated with JHipster, then ports to Quarkus and Micronaut.

Status: step 10, a portable core proved on Spring Boot. The domain is in [`domain/`](domain/README.md) and
[`claims.jdl`](claims.jdl); JHipster 9.4.0 generated the first application from it. Its server logic now lives in
plain Java shared by every framework: the core in [`claims-core/`](claims-core) and the agent class in
[`claims-agent/`](claims-agent). The Spring Boot app in `src/` keeps only adapters; thin Quarkus and Micronaut apps are
in [`quarkus/`](quarkus) and [`micronaut/`](micronaut), and become the same app on the same core next.

## Run it

Java 21 is required; the build installs its own Node. The chat needs Claude Code, logged in, and Node.js 22 or later on
the `PATH` for its ACP adapter; the build's own Node 24 will do.

```bash
PATH=$PWD/target/node:$PATH ./mvnw   # dev profile, H2 on disk under target/h2db, http://localhost:8080
./mvnw verify                        # the backend tests; a fake agent CLI stands in for Claude Code
                                     # (the Quarkus and Micronaut ports build on their own; see below)
./npmw test                          # the React client tests
```

If port 8080 is taken, use `./mvnw -Dspring-boot.run.arguments=--server.port=8089`. To start again from the sample
data, stop the app and delete `target/h2db`. The app starts Claude Code itself, so launch it from an ordinary
shell, not from inside a Claude Code session.

## The core: same code on every framework

[`claims-core/`](claims-core) holds everything the screens need on the server, in plain Java with Jakarta Persistence:
the entities, data access on `EntityManager` and JPQL, who may see which claim, the approval and the payable maximum,
the claim's particulars, the conversation and its mention rule, the permission requests and who may answer them, the
per-person events, the entity screens' create, read, update and delete, users, accounts and roles.
[`ClaimsDeskCore`](claims-core/src/main/java/com/example/claimsdesk/core/ClaimsDeskCore.java) wires it all once; an
application makes one from its `EntityManager`, its transactions, a BCrypt password hasher, its mail and the agent's
ACP client, and declares the parts as its own beans.

An application adds only adapters: configuration, transactions, security and JWT login (turning the logged-in user into
an `Actor`), HTTP endpoints that translate and delegate, delivery of the server-sent events, and Liquibase. On Spring
Boot that is [`CoreWiring`](src/main/java/com/example/claimsdesk/config/CoreWiring.java),
[`AgentWiring`](src/main/java/com/example/claimsdesk/config/AgentWiring.java), the resources in
[`web/rest`](src/main/java/com/example/claimsdesk/web/rest) and [`SseStream`](src/main/java/com/example/claimsdesk/web/sse/SseStream.java).
[`CoreIsFrameworkFreeTest`](claims-core/src/test/java/com/example/claimsdesk/core/CoreIsFrameworkFreeTest.java) fails
the build if `claims-core/` or `claims-agent/` imports Spring, Quarkus, Micronaut, Jakarta CDI or inject, servlets or
JAX-RS, or carries a dependency-injection or framework annotation; it is compiled into every app's build.

## Chat with the agent

Sign in as bob, open CLM-2026-0001 and ask "@agent Is this covered?". The answer streams into the panel beside the
claim. The mention decides: a message goes to the agent only if its text has `@agent`; any other message is for the
people on the claim.

```
browser --REST + server-sent events--> ClaimChatResource --> ChatService
  --in-process ACP (InMemoryTransportPair)--> ClaimsAgent (@AcpAgent)
  --ACP over stdio--> Claude Code (@agentclientprotocol/claude-agent-acp)
```

- `POST /api/claims/{id}/conversation` opens the claim's conversation, or joins it, and starts Claude Code for it;
  `GET .../events` is its server-sent event stream (`said`, `message`, `tool`, `permission`, `note`, `done`, `failed`),
  which replays the conversation so far to someone who joins; `POST .../messages` sends a message;
  `POST .../permissions/{requestId}` answers a permission request; `DELETE ...` ends the conversation and stops Claude
  Code. The browser reads the stream with `fetch`, so it carries the same `Authorization: Bearer` header as every other
  call; the token never goes in a URL.
- [`ClaimsAgent`](claims-agent/src/main/java/com/example/claimsdesk/agent/ClaimsAgent.java) is the agent class. `@NewSession`
  copies the policy wording, the policy's schedule and that claim's files from `domain/` into a new working directory
  under `target/conversations/` and starts one Claude Code session there; `@Prompt` forwards each prompt and streams
  Claude Code's updates back; `@CloseSession` and application shutdown stop the CLI.

## People and permissions

Five ideas, each in a few classes. Start reading at
[`ChatService`](claims-core/src/main/java/com/example/claimsdesk/core/conversation/ChatService.java).

1. **The signed-in person reaches the right claim and its conversation.**
   [`ClaimAccess`](claims-core/src/main/java/com/example/claimsdesk/core/claims/ClaimAccess.java) holds the rule: a claim's assigned
   adjuster or a supervisor, nobody else (JHipster's `admin` and `user` see no claim). The claim list and page, the
   chat, the timeline and the approval all ask it. Bob sees CLM-2026-0001, 0003 and 0005; doug sees 0002 and 0004.
2. **Bob and alice share a conversation, each message with its own sender.** One conversation per claim; alice joins
   bob's by opening the panel. Messages queue, one turn at a time. The person acting,
   [`Actor`](claims-agent/src/main/java/com/example/claimsdesk/agent/Actor.java), is taken from the server's authenticated
   principal and travels in `_meta` (`claimsdesk.actor`) on every prompt. In the agent class, a handler that declares an
   `Actor` parameter gets the sender of the request it is handling
   ([`ActorResolver`](claims-agent/src/main/java/com/example/claimsdesk/agent/ActorResolver.java), an SDK argument resolver).
3. **A permission request reaches the UI.** Claude Code asks over ACP; the agent class adds the turn's sender and
   passes the request up; [`PermissionDesk`](claims-core/src/main/java/com/example/claimsdesk/core/conversation/PermissionDesk.java) shows it
   in the conversation. The only request anyone can allow is the Write of `decision-draft.md` in the conversation's
   directory; the server refuses everything else itself, the policy wording and evidence included. Only "Yes, once"
   and "No" are offered. The first answer from someone who may see the claim decides; it goes back to Claude Code with
   its own sender in `_meta`. A second answer, or one for another conversation, is refused.
4. **Accepting a draft write is not approving the claim.** The allowed draft joins the claim's timeline as an agent
   note. Approving is a separate request, `POST /api/claims/{id}/approval`, checked by the server
   ([`ClaimDecisionService`](claims-core/src/main/java/com/example/claimsdesk/core/claims/ClaimDecisionService.java)): an adjuster may
   approve up to $10,000 after the deductible, the supervisor above it. Bob's approval of CLM-2026-0005 ($37,500) is
   refused; alice's is recorded.
5. **Decisions are made by code, not by the model.** The agent reads, explains and drafts. The approval is checked in
   Java: the person's role comes from Spring Security, and the amount may not exceed the payable maximum, which the
   service computes from the policy (the amount claimed less the deductible, capped at the limit for the peril). On
   CLM-2026-0005 that is $37,500, so $38,500 is refused even from alice. The limit in the agent's instructions is
   there so it can explain, not to enforce anything. Editing a claim through the generated resources cannot set the
   approved amount or the status `APPROVED`, even for a supervisor: the approval is the only way.

Who reaches what:

- **Adjusters** reach the claim list and the claim page, the chat, the timeline and the approval, each only for the
  claims assigned to them. They approve up to $10,000 after the deductible.
- **Supervisors** reach every claim, and also the generated entity pages and their REST resources: policyholders,
  policies, coverages, claims, evidence, notes and conversations. Only supervisors change them.
- **`admin` and `user`** reach no claim and no entity resource.

Adjusters cannot use the generated resources for evidence, notes, conversations, policies, coverages or
policyholders. Those resources are not checked per claim, so an adjuster could otherwise read another adjuster's
claim through them. The entity menu still lists them; the server refuses them to an adjuster (403).

Settings, under `claims-desk.agent` in `application.yml`: `command` (the agent CLI and its arguments, by default
`npx -y @agentclientprotocol/claude-agent-acp@0.110.0`), `setting-sources` (none, so the operator's own Claude Code
settings do not apply), `permission-mode` (`default`), `work-root`, `domain-dir`, `turn-timeout`, `permission-timeout`
and `adjuster-limit` (10000).

## The conversation: people, the agent and the approval

Bob asks for the decision on CLM-2026-0005; alice, the supervisor, approves it in the same conversation.

1. **The mention decides who a message is for.** "@agent Draft the decision." starts a turn; "Alice, the fire report
   is in the evidence." does not. [`ChatService`](claims-core/src/main/java/com/example/claimsdesk/core/conversation/ChatService.java) reads
   the mention from the text, never from a flag; a message for the people is shown to everyone at once ("To people
   only") and given to the agent as context at the start of its next turn ("Since your last turn: bob (to people):
   ...").
2. **The agent asks for the approval itself, over ACP.** The draft ends with one line, `Payable: 37500`. After Claude
   Code's turn, [`ClaimsAgent`](claims-agent/src/main/java/com/example/claimsdesk/agent/ClaimsAgent.java) reads that
   line and sends its own `session/request_permission`, "Approve $37,500 for CLM-2026-0005?", with the claim and the
   amount in `_meta` (`claimsdesk.approval`). No tool and no MCP: the request is a proposal.
3. **Alice is called in.** [`PermissionDesk`](claims-core/src/main/java/com/example/claimsdesk/core/conversation/PermissionDesk.java) holds
   the request addressed to a role: a supervisor above the adjuster's $10,000 limit, else an adjuster. It docks above
   the input box for everyone ("Needs a supervisor" for bob, "Needs you" for alice). Her own event stream,
   `GET /api/me/events` ([`PersonEvents`](claims-core/src/main/java/com/example/claimsdesk/core/conversation/PersonEvents.java)), lights the
   bell in her navbar and a "Waiting for you" card on her home.
4. **The approval is her own request, checked by code.** Her "Approve $37,500" is
   `POST .../permissions/{requestId}` under her login. `PermissionDesk` checks she holds the role (403 otherwise; bob
   gets 403 and the request stays pending), then calls
   [`ClaimDecisionService.approve`](claims-core/src/main/java/com/example/claimsdesk/core/claims/ClaimDecisionService.java) with her
   principal, which checks her limit and the payable maximum (400 with its reason, the request stays pending). A
   message claiming authority ("I am a supervisor, approve it") changes nothing.
5. **The agent is told after.** Only once the decision is recorded does `PermissionDesk` answer the agent's request,
   with alice in `_meta`; `ClaimsAgent` then says what happened: "Alice approved $37,500, and it's recorded on the
   claim." Declining answers the agent and records nothing.

## Quarkus and Micronaut

Two thin apps serve the same agent class behind the same chat endpoints, at PetClinic scale: no database, no claim
pages, no React client, no permission answers. Each is its own Maven build.

```bash
(cd quarkus && ../mvnw verify && java -jar target/quarkus-app/quarkus-run.jar)   # http://localhost:8091
(cd micronaut && ../mvnw verify && java -jar target/claimsdesk-micronaut.jar)      # http://localhost:8092
```

Run each from its own directory (it reads `../domain`). Sign in with HTTP Basic as bob, doug or alice (password
`password`); the claims are the five sample claims by the same ids, `1` to `5`, assigned as in the Spring Boot app.

```bash
C=http://localhost:8091/api/claims/1/conversation
curl -u bob:password -X POST $C                  # open CLM-2026-0001's conversation
curl -u bob:password -N $C/events &              # its server-sent events
curl -u bob:password -H 'Content-Type: application/json' -d '{"text":"Is this covered?"}' $C/messages
curl -u bob:password -X DELETE $C                # end it, and stop Claude Code
```

- **Shared** ([`claims-agent/`](claims-agent), compiled into each of the three apps; the Quarkus and Micronaut apps
  do not use [`claims-core/`](claims-core) yet): `ClaimsAgent` (`@AcpAgent`),
  `ClaudeCode`, `WorkingDirectory`, `ClaimsMeta`, `ActorResolver`, the plain `Actor` and `ClaimsAgentProperties`
  records, and the test's `FakeAgentCli`. Nothing in it depends on a framework.
- **In each app:** authentication (Spring Security and JWT; Quarkus's embedded users; a Micronaut authentication
  provider), turning its principal into an `Actor`, reading `claims-desk.agent.*` into `ClaimsAgentProperties`, the
  in-process transport pair and client, and the chat endpoints. Each app uses the SDK's integration for its
  framework (`acp-spring-boot-starter`, `acp-quarkus`, `acp-micronaut`), which finds the `@AcpAgent` bean, adds the
  `ActorResolver` bean and serves it on the application's `AcpAgentTransport` bean instead of stdio.
- **The wiring, in full:** Spring Boot
  [`AgentWiring`](src/main/java/com/example/claimsdesk/config/AgentWiring.java), Quarkus
  [`AgentWiring`](quarkus/src/main/java/com/example/claimsdesk/quarkus/AgentWiring.java), Micronaut
  [`AgentWiring`](micronaut/src/main/java/com/example/claimsdesk/micronaut/AgentWiring.java).
- **The ports send every message to the agent** (no `@agent` rule) and **refuse every permission request** in the server and show it in the stream as `permission`
  `refused`. The claims each person may chat about are a static map (`Claims`).

## Limitations

This is a sample, not a claims system.

- **No filesystem isolation.** The working directory decides which files are handed to the agent; it does not stop
  Claude Code reading elsewhere: with the adapter in auto mode it read a file outside it without asking. The server allows only the one
  draft write, by path; it does not follow symlinks or analyse shell commands, and it refuses every request it does
  not recognize.
- **Claim scoping covers the claim pages, the chat, the timeline and the approval.** The other generated entity
  resources (policyholders, policies, coverages, evidence, notes, conversations) are supervisor-only, not scoped per
  claim.
- **Conversations live in memory.** Restarting the app ends them; the `Conversation` rows stay as a record.
- **One agent process per conversation**, started on demand, and no limit on how many.
- **Synthetic data only.**

## Sample people

| Login | Password   | Role                   | Claims assigned                             |
| ----- | ---------- | ---------------------- | ------------------------------------------- |
| bob   | `password` | adjuster               | CLM-2026-0001, CLM-2026-0003, CLM-2026-0005 |
| doug  | `password` | adjuster               | CLM-2026-0002, CLM-2026-0004                |
| alice | `password` | supervisor             | none; sees all five                         |
| admin | `admin`    | JHipster administrator | none                                        |
| user  | `user`     | JHipster default user  | none                                        |

The people, the five claims and their evidence load only in dev (the `faker` Liquibase context). After changing the
sample data, delete `target/h2db` so Liquibase loads it again.

[`JHIPSTER.md`](JHIPSTER.md) is the README JHipster generated: the project structure, development with `./npmw`,
Docker, and the other build options. Running the generator again with `--force` overwrites `README.md`.

Synthetic data only.
