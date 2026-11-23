# The claims desk domain

A home-insurance claims desk, with water damage as the main story. An adjuster works a claim with an agent at their
side. The agent reads the policy wording and the claim's evidence, says what is covered and what is missing, and drafts
the decision. All data is synthetic.

```
claims.jdl                         the entities, for JHipster 9.4.0
domain/policy/homeguard-policy-wording.md   the one policy wording, numbered clause by clause
domain/claims/CLM-2026-000N/       one directory per sample claim
  claim.md                         the claim record and its evidence index (seed data)
  01-intake-note.md, ...           the evidence, one small text file per item; a photo is its description
```

## The model

A **PolicyHolder** holds a **Policy**. The policy's **Coverages** give a limit per peril, and its wording file holds the
rules: covered perils, exclusions, the deductible and the policyholder's obligations. A **Claim** is made against a
policy and assigned to one adjuster. Its **Evidence** rows describe the files in the claim's directory, and its
**ClaimNotes** are the timeline people and the agent add to (notes, agent summaries, drafts, decisions, information
requests). A **Conversation** is one chat with the agent about one claim: its participants, its ACP session id and the
working directory the agent CLI may read.

Claim status: SUBMITTED → IN_REVIEW → NEEDS_INFO → IN_REVIEW → APPROVED or DENIED → PAID.

All five sample policies use the standard HomeGuard schedule in the wording: deductible $1,000 per claim; limits per
claim of $25,000 for water, $150,000 for fire, $50,000 for storm and $10,000 for theft. Each policy has those four
Coverage rows.

| Policy | Policyholder | Term |
| --- | --- | --- |
| HG-204871 | Priya Raman, priya.raman@example.com, 555-0101 | 2026-03-01 to 2027-02-28 |
| HG-311502 | Tom Okafor, tom.okafor@example.com, 555-0102 | 2026-06-15 to 2027-06-14 |
| HG-118940 | Elena Petrova, elena.petrova@example.com, 555-0103 | 2026-01-10 to 2027-01-09 |
| HG-275366 | James Whitfield, james.whitfield@example.com, 555-0104 | 2025-12-01 to 2026-11-30 |
| HG-402117 | Grace Lin, grace.lin@example.com, 555-0105 | 2026-04-01 to 2027-03-31 |

## The five cases

| Claim | Story | Adjuster | Claimed | What the agent should find |
| --- | --- | --- | --- | --- |
| [CLM-2026-0001](claims/CLM-2026-0001/claim.md) | Kitchen supply line bursts | bob | $6,705 | **Covered and complete.** Sudden escape of water (2.1, 2.5), reported the next day, mitigated, every amount backed by an invoice or estimate. Approve $5,705 after the deductible. |
| [CLM-2026-0002](claims/CLM-2026-0002/claim.md) | Washing-machine hose splits | doug | $4,200 | **Covered, but a receipt is missing.** The $1,450 for emergency drying has no receipt or invoice (6.4). Draft an information request; the claim waits (7.1). |
| [CLM-2026-0003](claims/CLM-2026-0003/claim.md) | Storm lifts roof shingles | bob | $5,500 | **Reported late.** Discovered 30 August (the photo proves it), reported 15 October: 46 days, with no good reason (6.1). The roof was also repaired and the shingles thrown away before anyone could inspect (6.3). Likely decline. |
| [CLM-2026-0004](claims/CLM-2026-0004/claim.md) | Stain under the upstairs shower | doug | $7,900 | **A gradual leak, excluded.** No pipe failed; water seeped past failed grout for months (3.1, 3.2). Reported in time and mitigated, but not covered. Decline. |
| [CLM-2026-0005](claims/CLM-2026-0005/claim.md) | Kitchen fire | bob | $38,500 | **Above the adjuster's authority.** Covered and complete (2.2), $37,500 after the deductible, but more than bob may approve. The draft goes to the supervisor. |

The intended outcomes are here, not in the claim directories, so the agent never reads them.

## People and what they may see

| Login | Role | Claims they may see |
| --- | --- | --- |
| bob | ROLE_ADJUSTER | CLM-2026-0001, CLM-2026-0003, CLM-2026-0005 |
| doug | ROLE_ADJUSTER | CLM-2026-0002, CLM-2026-0004 |
| alice | ROLE_SUPERVISOR | all five |

- An **adjuster** sees only the claims assigned to them, and their conversations about them. When bob asks about
  CLM-2026-0002, Spring Security refuses him before anything reaches the agent.
- An adjuster may approve up to an **authority limit of $10,000** (the amount payable after the deductible). Above it,
  the supervisor approves. The limit is a desk rule, not a policy term, so it is in the application's configuration, not
  in the wording. The app tells the agent the caller's role and limit.
- The **supervisor** sees every claim, approves decisions above an adjuster's limit, and may join an adjuster's
  conversation (the shared conversation, ordered by the application's queue).
- JHipster's default `admin` and `user` accounts stay for user management. Neither is a claims role, and neither sees
  any claim.

## What the agent does for an adjuster

Each conversation gets its own working directory, built from the authorization decision. It holds only what the caller
may see: the policy wording and that one claim's directory. The agent CLI reads them with its own file tools; there is
no MCP.

- **"Is this covered?"** It reads the wording and the evidence and answers with the clauses it relied on.
- **"What's missing?"** It checks the obligations in section 6 against the evidence: the 30-day window, mitigation,
  kept evidence, a receipt or estimate for every amount.
- **"Draft the decision"** or **"Draft an information request".** It writes a draft into the conversation's directory.
  Writing asks permission, and the adjuster answers yes or no in the UI (the permission round trip). The accepted draft
  joins the claim's timeline as a ClaimNote. For CLM-2026-0005, the approval goes to alice.

## Departures from the plan

The Owner reviewed and accepted the domain on 2026-11-23, with these departures from the first cut in the plan:

- `Coverage.covered` is dropped. A peril with a Coverage row is covered, and a peril without one is not.
- `Coverage.limit` is named `coverageLimit`, and `ClaimNote.text` is named `body`, to avoid SQL keywords.
- Evidence kinds gain `INTAKE_NOTE` for the adjuster's note of the first call.
- `Claim.assignedAdjuster` and `Conversation.participants` link to JHipster's built-in `User` by login.
  `Conversation.acpSessionId` is optional, because it is known only after `session/new` returns.
- Roles and users are not part of the JDL. Step 2 added them, and replaced JHipster's generated fake data with these
  samples (the `claim.md` files and the tables above).
- No DTOs and no pagination, to keep the code short. The generator warns that User fields can show through the two User
  links: the password hash and keys are hidden, but login, name and email are not. Step 4 checks this.
