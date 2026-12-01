# ACP claims desk

A small insurance claims application, the PetClinic for the [ACP Java SDK](https://github.com/agentclientprotocol/java-sdk):
an adjuster's desk where chat with an agent is central. The same app runs on Spring Boot, Quarkus and Micronaut.

Built on **ACP Java SDK 0.83.0** ·
[SDK documentation](https://lab.pollack.ai/docs/acp-java-sdk) ·
[Tutorial](https://lab.pollack.ai/docs/acp-java-sdk/tutorial) ·
[ACP inside your application (in-process)](https://lab.pollack.ai/docs/acp-java-sdk/tutorial/42-in-process)

![Alice, the supervisor, is asked to approve $37,500 on claim CLM-2026-0005, in the conversation beside the claim](docs/images/clm-2026-0005-approval.png)

*CLM-2026-0005, signed in as alice. Bob asked the agent to draft the decision; the agent asked, over ACP, for a
supervisor to approve $37,500. Her answer goes to the claims service, which checks her role and the amount. Sample
data only.*

## What you'll see

- **A claim with a conversation beside it.** Sign in as bob, an adjuster, open a claim and ask "@agent Is this
  covered?". Claude Code reads the policy wording and the claim's evidence, and its answer streams into the panel,
  citing the clauses.
- **People and the agent in one conversation.** On CLM-2026-0005, bob asks "@agent Draft the decision.", allows the
  one file write the draft needs, and the agent asks for a supervisor's approval. Alice, signed in elsewhere, sees her
  bell light up, joins the same conversation and approves or declines.
- **Code decides, not the model.** Alice's approval is her own request, checked by Java against her role and the
  amount the code computes; the agent is told only once the decision is recorded. The walk-through is
  [below](#the-conversation-people-the-agent-and-the-approval).

How it is put together:

- **ACP stays inside the application.** The browser talks to ordinary REST endpoints; behind them, an in-process ACP
  client talks to one `@AcpAgent` class, which drives an agent CLI (Claude Code) over stdio.
- **AI collaborates, code decides.** The agent reads, explains and drafts; an approval is an ordinary service call in
  Java, checked against the person's role and the amount the code computes.
- **Same code, three frameworks.** The domain, the rules, the conversation and the agent are plain Java, shared by all
  three apps; each framework adds only its adapters.

The domain is in [`domain/`](domain/README.md): the policy wording, the sample claims and their evidence. The app
started from a JHipster 9.4.0 generation; what is left is sign-in, home, the claims list, the claim page and its
conversation, the bell and the approval.

## Run it

You need:

- **JDK 21.** The Maven wrapper (`./mvnw`) fetches Maven; the Spring Boot build installs its own Node 24 for the
  React client.
- **Docker**, running: `compose.yaml` starts PostgreSQL on `127.0.0.1:5432` (stop any local PostgreSQL on that port
  first), and the tests start their own PostgreSQL with Testcontainers.
- **For the chat: [Claude Code](https://code.claude.com/docs/en/setup), installed and logged in** (run `claude` once),
  and Node.js 22 or later on the `PATH` for its ACP adapter, which the app starts with `npx`; the build's own Node 24
  will do. Everything but the chat works without them. Start the app from an ordinary shell, not from inside a Claude
  Code session (it starts Claude Code itself).

Build the Spring Boot app first: it builds the React client, which the Quarkus and Micronaut builds package from
`target/classes/static`.

```bash
docker compose up -d                       # PostgreSQL first: one server, a database per app
./mvnw verify                              # the Spring Boot app, its tests and the React client
(cd quarkus && ../mvnw verify)             # the Quarkus app and its tests
(cd micronaut && ../mvnw verify)           # the Micronaut app and its tests
./npmw test                                # the React client's tests
export PATH=$PWD/target/node:$PATH         # Node for Claude Code's ACP adapter
```

Then start one app (or all three: they use their own databases and ports):

| App | Start | Open |
|---|---|---|
| Spring Boot | `java -jar target/claimsdesk-0.0.1-SNAPSHOT.jar` (or `./mvnw`) | http://localhost:8089 |
| Quarkus | `cd quarkus && java -jar target/quarkus-app/quarkus-run.jar` | http://localhost:8091 |
| Micronaut | `cd micronaut && java -jar target/claimsdesk-micronaut.jar` | http://localhost:8092 |

Open the app and sign in as **bob**, password `password` (all the sample people are [below](#sample-people)). Open
CLM-2026-0001 and ask "@agent Is this covered?". For the approval, follow
[the conversation](#the-conversation-people-the-agent-and-the-approval) on CLM-2026-0005, with bob in one browser and
alice in another (or in a private window).

Each app loads the same sample data into its own database (`claimsdesk_spring`, `claimsdesk_quarkus`,
`claimsdesk_micronaut`) as it starts. To start again from the sample data, stop the app, then drop and recreate its
database: `docker exec claimsdesk-postgres psql -U claimsdesk -d claimsdesk -c 'DROP DATABASE claimsdesk_spring WITH (FORCE)' -c 'CREATE DATABASE claimsdesk_spring'`.
The tests start PostgreSQL in a container of their own, and a fake agent CLI stands in for Claude Code.

## Same code, three frameworks

[`claims-core/`](claims-core) holds everything the screens need on the server, in plain Java with Jakarta Persistence:
the entities, data access on `EntityManager` and JPQL, who may see which claim, the approval and the payable maximum,
the claim's particulars, the conversation and its mention rule, the permission requests and who may answer them, the
per-person events, and who may sign in. [`claims-agent/`](claims-agent) is the agent class and its Claude Code driver.
[`ClaimsDeskCore`](claims-core/src/main/java/com/example/claimsdesk/core/ClaimsDeskCore.java) wires it all once; an
app makes one from its `EntityManager`, a BCrypt check and the agent's ACP client.

Each app adds only adapters, in about 800 lines each: its wiring, its own `@Transactional` on the endpoints, JWT
sign-in and turning the signed-in person into an `Actor`, HTTP endpoints that translate and delegate, server-sent
event delivery, serving the client, and the database settings. The React client in `src/main/webapp` is built once
and served unchanged by all three; the Liquibase changelog in `src/main/resources/config/liquibase` is the same for
all three.

| | Spring Boot (`src/main/java`) | Quarkus (`quarkus/`) | Micronaut (`micronaut/`) |
|---|---|---|---|
| Core | [`CoreWiring`](src/main/java/com/example/claimsdesk/config/CoreWiring.java) | [`CoreWiring`](quarkus/src/main/java/com/example/claimsdesk/quarkus/CoreWiring.java) | [`CoreWiring`](micronaut/src/main/java/com/example/claimsdesk/micronaut/CoreWiring.java) |
| Conversation | [`ConversationResource`](src/main/java/com/example/claimsdesk/web/rest/ConversationResource.java) | [`ConversationResource`](quarkus/src/main/java/com/example/claimsdesk/quarkus/ConversationResource.java) | [`ConversationController`](micronaut/src/main/java/com/example/claimsdesk/micronaut/ConversationController.java) |
| Data | Spring's shared `EntityManager` | Hibernate ORM's `EntityManager` | micronaut-hibernate-jpa's `EntityManager` |
| Transactions | Spring's `@Transactional` | Jakarta `@Transactional` (Narayana) | Micronaut's `@Transactional` |
| JWT | Spring Security resource server | SmallRye JWT | Micronaut Security JWT |

### The agent's wiring, in full

The agent class, [`ClaimsAgent`](claims-agent/src/main/java/com/example/claimsdesk/agent/ClaimsAgent.java), carries
only `@AcpAgent` and takes its settings in its constructor. The SDK's framework integration finds it, serves it in
process, builds the application's `AcpSyncClient` on the other side and initializes it, and stops and closes the agent
with the application. Each app writes this much for it:

| | Spring Boot | Quarkus | Micronaut |
|---|---|---|---|
| Dependency | `acp-spring-boot-starter` | `acp-quarkus` | `acp-micronaut`, and `acp-micronaut-processor` on the annotation processor path |
| In process | `spring.acp.agent.transport.type: in-process` | `quarkus.acp.agent.transport.type=in-process` | `acp.agent.transport.type: in-process` |
| Finding the agent | the `@SpringBootApplication`'s packages are scanned | the extension finds it | `@Import(packages = "com.example.claimsdesk.agent")` on [`Application`](micronaut/src/main/java/com/example/claimsdesk/micronaut/Application.java) |

The Micronaut line is there because the shared code is compiled without annotation processors, so Micronaut writes
the agent's bean definition into its own package instead of the agent's.

The app runs ACP in process, but the same agent class can be served over stdio or WebSocket by changing
`transport.type`, as the [tutorial](https://lab.pollack.ai/docs/acp-java-sdk/tutorial) shows.

The same three beans in each app's `CoreWiring`, all from the shared code (Spring Boot's `@Bean`; Quarkus's
`@Produces @Singleton`; Micronaut's `@Singleton` in a `@Factory`):

```java
@Bean
ClaimsAgentProperties claimsAgentProperties(AgentConfig config) { return config.toProperties(); } // claims-desk.agent.*

@Bean
AcpSessionAccess acpSessionAccess() { return ClaimsDeskCore.sessionAccess(); } // everyone on the claim shares its session

@Bean
AgentHandlers agentHandlers(ClaimsDeskCore core) { return new AgentHandlers(core); } // updates and permission requests
```

[`AgentHandlers`](claims-core/src/main/java/com/example/claimsdesk/core/conversation/AgentHandlers.java) is the
client's `AcpSessionUpdateHandler` and `AcpPermissionHandler`: the agent's updates go to the conversation's event
streams and its permission requests to the people. The SDK's session check admits only a session's creator by
default; the claims desk shares one conversation among everyone who may see the claim and checks that itself before
every call to the agent, so `sessionAccess()` admits anyone the application lets through. With each framework's
security on the classpath (Spring Security, Quarkus security, micronaut-security), the SDK carries the signed-in
person of each request to the agent's handlers, in process.

Two settings, under `spring.` and `quarkus.` in those two apps: `acp.agent.user-response-timeout`, how long the agent
waits for a person to answer a permission request (the desk itself shows the request expired after
`claims-desk.agent.permission-timeout` and answers "cancelled"), and `acp.client.request-timeout`, since opening a
conversation starts Claude Code, which can take more than the SDK's default minute. Both are set to
`claims-desk.agent.turn-timeout`. Quarkus also runs the agent's handlers on virtual threads
(`quarkus.acp.handler-executor=virtual`), so that a turn started by a request does not run in that request's
transaction.

**Transactions are each framework's own.** Every database read and write the core does happens inside a call an
endpoint makes, under that endpoint's `@Transactional`. Nothing touches the database while it waits: the agent's
turns and its permission requests (which can wait ten minutes for a person) run on their own threads with no
transaction, and an allowed draft is recorded when the person allows it, by that person's own request. When someone
answers a request, the core hands back what to tell everyone, and the endpoint runs it once its transaction has
committed, with its framework's after-commit hook: so nobody, the agent included, hears of a decision before it is
stored.

[`CoreIsFrameworkFreeTest`](claims-core/src/test/java/com/example/claimsdesk/core/CoreIsFrameworkFreeTest.java) fails
the build if `claims-core/` or `claims-agent/` imports Spring, Quarkus, Micronaut, Jakarta CDI or inject, JTA,
servlets or JAX-RS, or carries a dependency-injection or framework annotation. It and the core's and agent's other
tests are compiled into every app's build.

## Chat with the agent

Sign in as bob, open CLM-2026-0001 and ask "@agent Is this covered?". The answer streams into the panel beside the
claim. The mention decides: a message goes to the agent only if its text has `@agent`; any other message is for the
people on the claim.

```
browser --REST + server-sent events--> ConversationResource --> ChatService
  --in-process ACP (the SDK's, from configuration)--> ClaimsAgent (@AcpAgent)
  --ACP over stdio--> Claude Code (@agentclientprotocol/claude-agent-acp)
```

- `POST /api/claims/{id}/conversation` opens the claim's conversation, or joins it, and starts Claude Code for it;
  `GET .../events` is its server-sent event stream (`said`, `message`, `tool`, `permission`, `note`, `done`, `failed`),
  which replays the conversation so far to someone who joins; `POST .../messages` sends a message;
  `POST .../cancel` stops the agent's running turn; `POST .../permissions/{requestId}` answers a permission request;
  `DELETE ...` ends the conversation and stops Claude Code. The browser reads the stream with `fetch`, so it carries the same `Authorization: Bearer` header as every other
  call; the token never goes in a URL.
- **Stop.** While the agent answers, anyone on the claim can press Stop: the app sends ACP's `session/cancel`, which
  the agent passes on to Claude Code, a permission request still waiting is cancelled, and the turn ends as stopped
  (`done` with stop reason `cancelled`). Messages already waiting behind it still go.
- [`ClaimsAgent`](claims-agent/src/main/java/com/example/claimsdesk/agent/ClaimsAgent.java) is the agent class. `@NewSession`
  copies the policy wording, the policy's schedule and that claim's files from `domain/` into a new working directory
  under `target/conversations/` and starts one Claude Code session there; `@Prompt` forwards each prompt and streams
  Claude Code's updates back; `@CloseSession` and application shutdown stop the CLI. Its `@Prompt` returns a
  `PromptResponse` rather than the plain `String` an echo agent can return, because it passes on Claude Code's stop
  reason, `cancelled` included.
- Claude Code is the agent CLI this version runs; choosing another ACP CLI by configuration is in progress.

## People and permissions

Five ideas, each in a few classes. Start reading at
[`ChatService`](claims-core/src/main/java/com/example/claimsdesk/core/conversation/ChatService.java).

1. **The signed-in person reaches the right claim and its conversation.**
   [`ClaimAccess`](claims-core/src/main/java/com/example/claimsdesk/core/claims/ClaimAccess.java) holds the rule: a claim's assigned
   adjuster or a supervisor, nobody else (the sample `user` sees no claim). The claim list and page, the
   chat, the timeline and the approval all ask it. Bob sees CLM-2026-0001, 0003 and 0005; doug sees 0002 and 0004.
2. **Bob and alice share a conversation, each message with its own sender.** One conversation per claim; alice joins
   bob's by opening the panel. Messages queue, one turn at a time, in the SDK's `AcpTurnQueue`. The person acting,
   [`Actor`](claims-agent/src/main/java/com/example/claimsdesk/agent/Actor.java), is taken from the server's authenticated
   principal and travels with every prompt as the SDK's `AcpCaller` (the login, and the roles as an attribute). In the
   agent class, the prompt handler takes an `AcpCaller` parameter, the sender of the prompt it is handling, and the
   session handler an `AcpIdentity`, the signed-in person the SDK carries from the framework's security.
3. **A permission request reaches the UI.** Claude Code asks over ACP; the agent class passes the request up with the
   SDK's `AcpForwarder`, which adds the turn's sender; [`PermissionDesk`](claims-core/src/main/java/com/example/claimsdesk/core/conversation/PermissionDesk.java) shows it
   in the conversation. The only request anyone can allow is the Write of `decision-draft.md` in the conversation's
   directory; the server refuses everything else itself, the policy wording and evidence included. Only "Yes, once"
   and "No" are offered. The first answer from someone who may see the claim decides; it is the SDK's `AcpReply`,
   completed in that person's own request, so it goes back to Claude Code with its own sender. A second answer, or one
   for another conversation, is refused.
4. **Accepting a draft write is not approving the claim.** The allowed draft joins the claim's timeline as an agent
   note, recorded by the allowing person's own request. Approving is a separate request, `POST /api/claims/{id}/approval`, checked by the server
   ([`ClaimDecisionService`](claims-core/src/main/java/com/example/claimsdesk/core/claims/ClaimDecisionService.java)): an adjuster may
   approve up to $10,000 after the deductible, the supervisor above it. Bob's approval of CLM-2026-0005 ($37,500) is
   refused; alice's is recorded.
5. **Decisions are made by code, not by the model.** The agent reads, explains and drafts. The approval is checked in
   Java: the person's role comes from the framework's authenticated principal, and the amount may not exceed the
   payable maximum, which the service computes from the policy (the amount claimed less the deductible, capped at the
   limit for the peril). On CLM-2026-0005 that is $37,500, so $38,500 is refused even from alice. The agent is told
   that maximum, so its draft proposes it unless the evidence gives a reason to pay less; the limit and the maximum in
   its instructions are there so it can explain, not to enforce anything. Nothing but the approval writes the approved
   amount or the status `APPROVED`.

Who reaches what: **adjusters** reach the claims list and the claim page, the conversation, the timeline and the
approval, each only for the claims assigned to them, and approve up to $10,000 after the deductible; **supervisors**
reach every claim; anyone else signed in (the sample `user`) reaches no claim.

Settings, under `claims-desk.agent` in each app's configuration (the same in all three): `command` (the agent CLI and its arguments, by default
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
   in alice's request, so the answer names her as its caller; `ClaimsAgent` then says what happened: "Alice approved $37,500, and it's recorded on the
   claim." Declining answers the agent and records nothing.

## Limitations

This is a sample, not a claims system.

- **No filesystem isolation.** The working directory decides which files are handed to the agent; it does not stop
  Claude Code reading elsewhere: with the adapter in auto mode it read a file outside it without asking. The server allows only the one
  draft write, by path; it does not follow symlinks or analyse shell commands, and it refuses every request it does
  not recognize.
- **Conversations live in memory.** Restarting the app ends them; the `Conversation` rows stay as a record.
- **One agent process per conversation**, started on demand, and no limit on how many.
- **Synthetic data only.**

## Sample people

| Login | Password   | Role                   | Claims assigned                             |
| ----- | ---------- | ---------------------- | ------------------------------------------- |
| bob   | `password` | adjuster               | CLM-2026-0001, CLM-2026-0003, CLM-2026-0005 |
| doug  | `password` | adjuster               | CLM-2026-0002, CLM-2026-0004                |
| alice | `password` | supervisor             | none; sees all five                         |
| user  | `user`     | signed in, no role     | none                                        |

The people, the five claims and their evidence are sample data (the `faker` Liquibase context). After changing them,
drop and recreate the app's database so Liquibase loads them again.

Synthetic data only.

## License

Apache License 2.0. See [LICENSE](LICENSE).
