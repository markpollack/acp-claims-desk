# ACP claims desk

A small insurance claims application, the PetClinic for the [ACP Java SDK](https://github.com/agentclientprotocol/java-sdk):
an adjuster's desk where chat with an agent is central.

- **ACP stays inside the application.** The browser talks to ordinary REST endpoints; behind them, an in-process ACP
  client talks to one `@AcpAgent` class, which drives an agent CLI (Claude Code) over stdio.
- **Security carries through to the conversation.** Spring Security decides who may see which claim, and that decision
  shapes the agent's session and the files it can read.
- **Updates reach the UI without a new protocol.** Server-sent events into a React front end.

It starts as a Spring Boot app generated with JHipster, then ports to Quarkus and Micronaut.

Status: step 2 of 4. The domain is in [`domain/`](domain/README.md) and [`claims.jdl`](claims.jdl); the application
in `src/` is what JHipster 9.4.0 generated from it, with the sample claims and people loaded as dev data. There is no
agent yet. The gaps the app explores are in [`GAPS.md`](GAPS.md) as they are found.

## Run it

Java 21 is required; the build installs its own Node.

```bash
./mvnw            # dev profile, H2 on disk under target/h2db, http://localhost:8080
./mvnw verify     # the backend tests
./npmw test       # the React client tests
```

If port 8080 is taken, use `./mvnw -Dspring-boot.run.arguments=--server.port=8089`. To start again from the sample
data, stop the app and delete `target/h2db`.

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
