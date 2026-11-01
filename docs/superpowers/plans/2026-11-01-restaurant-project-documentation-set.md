# Restaurant Project Documentation Set Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Create a practical Vietnamese documentation set that defines the personal restaurant-management project, its Project 3 scope, and its future thesis path without committing prematurely to RabbitMQ, Kafka, or Redis.

**Architecture:** Keep the existing report and application code unchanged. Add one central brief plus eight focused Markdown documents, cross-linked from the brief. Each document distinguishes current implementation, Project 3 target, thesis extension, optional research, and items requiring real-world validation.

**Tech Stack:** Markdown, Mermaid diagrams where useful; current project context is Spring Boot 3 + React/Vite + H2/MySQL configuration, with Keycloak, Redis, RabbitMQ/Kafka recorded only as future investigation options.

**Spec:** `docs/superpowers/specs/2026-11-01-restaurant-project-documentation-design.md`

## Global Constraints

- This is a solo project.
- Use Vietnamese as the primary documentation language and retain English technical identifiers.
- Preserve `docs/BAO_CAO_PROJECT_3.md`; do not rewrite it in this task.
- Do not claim Keycloak, Redis, Kafka/RabbitMQ, Kitchen UI, strict RBAC, or kitchen scheduling already exist unless the repository proves it.
- Treat RabbitMQ/Kafka/Redis as research/conditional extension topics, not mandatory Project 3 scope.
- Mark unverified restaurant practices and conflicting legacy-report claims as `To validate`.
- Do not modify application code or add dependencies.

## Review Focus

- Current status versus proposed scope: every document must avoid presenting planned infrastructure as implemented; verify against README, build.gradle, entities, services, and SecurityConfig.
- Reservation-to-payment workflow: describe the business flow and exceptions without inventing field-survey facts; pin uncertain rules as `To validate` in `BUSINESS_WORKFLOWS.md`.
- State consistency: current enum values must match entity code, while proposed states/transitions must be explicitly separated in `STATE_MACHINES.md`.
- Authorization claims: document current JWT/security behavior accurately and flag the broad `/api/**` permit rule in `ROLE_AND_ACCESS_MATRIX.md`.
- Payment wording: describe VietQR as current UI/payment-method selection only unless verified gateway confirmation exists; pin this in `REQUIREMENTS.md` and `ARCHITECTURE.md`.

---

### Task 1: Create the central project brief

**Files:**
- Create: `docs/PROJECT_BRIEF.md`
- Modify: `README.md` only if a short documentation index link is necessary; otherwise leave unchanged.

**Interfaces:**
- Consumes: project scope memory, current README/report, repository architecture, clarified broker/cache decision.
- Produces: a concise entry point linking all eight supporting documents and the legacy report.

- [ ] **Step 1: Write `PROJECT_BRIEF.md`**
  Include intent, problem, target users, central workflow, current capabilities, Project 3 objectives, thesis direction, non-goals, technology status, document map, and success criteria. State explicitly that messaging/cache technologies are deferred investigation.
- [ ] **Step 2: Check links and claims**
  Confirm every linked document path is one of the planned files and that current/proposed labels are used consistently.
- [ ] **Step 3: Verify Markdown structure**
  Run a repository-relative link/path check or inspect all links manually; expected result is no missing planned target.

### Task 2: Define requirements, actors, and use cases

**Files:**
- Create: `docs/REQUIREMENTS.md`

**Interfaces:**
- Consumes: `PROJECT_BRIEF.md`, current controllers/services/pages, existing report.
- Produces: functional/non-functional requirements, actor list, use-case catalog, scope labels, and acceptance-oriented outcomes.

- [ ] **Step 1: Write the actor and use-case catalog**
  Cover Customer, Staff/Waiter, Kitchen Staff, Cashier, and Admin/Manager; distinguish current, Project 3, thesis, optional, and validation-needed items.
- [ ] **Step 2: Write functional and non-functional requirements**
  Include reservation, table reception, ordering, kitchen display target, checkout, menu, reporting, security, performance, reliability, and audit needs without asserting unsupported measurements.
- [ ] **Step 3: Record explicit non-goals**
  Exclude delivery/routing, multi-branch, microservices, and mandatory broker/cache integration from the current scope.

### Task 3: Document business workflows

**Files:**
- Create: `docs/BUSINESS_WORKFLOWS.md`

**Interfaces:**
- Consumes: requirements and current Order/Reservation/Table behavior.
- Produces: main flows, exceptions, actor responsibilities, and validation questions for a real restaurant survey.

- [ ] **Step 1: Document the reservation-to-payment happy path**
  Use Mermaid sequence/flow diagrams where useful: reservation → confirmation/table assignment → arrival/receive table → order → kitchen → serve → payment → table release.
- [ ] **Step 2: Document exception flows**
  Cover duplicate/overlapping reservations, late/no-show customer, unavailable menu item, adding/cancelling items, payment failure, and invalid status changes as proposed rules or validation questions.
- [ ] **Step 3: Add survey checklist**
  List concrete questions to ask a restaurant instead of fabricating answers.

### Task 4: Document the domain model and database

**Files:**
- Create: `docs/DOMAIN_MODEL.md`

**Interfaces:**
- Consumes: current entity classes and existing ERD only as a reference.
- Produces: entity catalog, relationships, current fields/statuses, proposed additions, invariants, and a future ERD.

- [ ] **Step 1: Build the current entity catalog**
  Align names and fields with `User`, `Category`, `MenuItem`, `RestaurantTable`, `Reservation`, `Order`, and `OrderItem` source code.
- [ ] **Step 2: Separate proposed domain additions**
  Mark kitchen task/event/audit concepts as thesis or Project 3 proposals, not current entities.
- [ ] **Step 3: Add data invariants and ERD**
  Cover order-item ownership, price snapshot, table/order relationship, reservation assignment, and payment consistency; mark unverified rules.

### Task 5: Document state machines

**Files:**
- Create: `docs/STATE_MACHINES.md`

**Interfaces:**
- Consumes: enum values from current entities and workflows.
- Produces: current states, proposed valid transitions, invalid transitions, and implementation implications.

- [ ] **Step 1: Record current enum states**
  Include exact current values for `ReservationStatus`, `TableStatus`, `OrderStatus`, and `ItemStatus`.
- [ ] **Step 2: Define proposed transition tables**
  Explicitly distinguish current permissive behavior from target validated transitions.
- [ ] **Step 3: List transition edge cases**
  Include cancellation, payment, item replacement, reopening, and concurrent actions as validation/implementation concerns.

### Task 6: Document architecture and technology staging

**Files:**
- Create: `docs/ARCHITECTURE.md`

**Interfaces:**
- Consumes: current layered architecture and clarified “research later” decision.
- Produces: current architecture, target modular-monolith architecture, staged technology choices, and trade-offs.

- [ ] **Step 1: Describe current architecture**
  Document React/Vite → REST → Spring Boot Controller/Service/Repository → JPA → H2/MySQL.
- [ ] **Step 2: Describe Project 3 target architecture**
  Focus on Spring Boot mastery, clear modules, database, Keycloak investigation/integration only if selected in scope, and Kitchen UI target.
- [ ] **Step 3: Record deferred infrastructure options**
  Explain Redis and RabbitMQ/Kafka as technologies to learn and introduce only if a demonstrated requirement justifies them; do not select both or promise implementation.
- [ ] **Step 4: Add risks and observability/scale evaluation plan**
  State that “thousands of users” is a hypothesis to benchmark, not a current guarantee.

### Task 7: Document role and access matrix

**Files:**
- Create: `docs/ROLE_AND_ACCESS_MATRIX.md`

**Interfaces:**
- Consumes: requirements, controllers, `SecurityConfig`, and intended Keycloak direction.
- Produces: role-to-use-case matrix, current security behavior, target authorization model, and security gaps.

- [ ] **Step 1: Create the role matrix**
  Map Customer, Staff, Kitchen Staff, Cashier, and Admin/Manager to read/write/approve/operate actions.
- [ ] **Step 2: Record current implementation honestly**
  Note JWT/password handling and the broad `/api/**` permit rule; do not claim effective backend RBAC.
- [ ] **Step 3: Define target Keycloak mapping**
  Describe realm/client/role mapping conceptually as future design, without adding setup instructions or dependencies in this documentation task.

### Task 8: Create roadmap and research direction

**Files:**
- Create: `docs/ROADMAP.md`
- Create: `docs/RESEARCH_ALGORITHM.md`

**Interfaces:**
- Consumes: all prior documents and solo-project constraints.
- Produces: staged Project 3 → thesis roadmap and optional kitchen-scheduling research brief.

- [ ] **Step 1: Write the staged roadmap**
  Sequence domain validation, database/state hardening, core roles/workflows, kitchen target, security, testing, deployment, and optional infrastructure investigation.
- [ ] **Step 2: Define go/no-go criteria for Redis and broker adoption**
  Use observable requirements such as cache hit need, asynchronous decoupling need, retry/reliability need, or benchmark evidence; no technology is mandatory by default.
- [ ] **Step 3: Write the algorithm research brief**
  Define the kitchen scheduling problem, baseline FIFO, round-robin/weighted candidates, inputs, constraints, metrics, simulation plan, and the fact that the algorithm is optional.
- [ ] **Step 4: Keep delivery/routing as a distant alternative**
  Mention it only as a future alternative, not a parallel workstream.

### Task 9: Cross-document consistency and verification

**Files:**
- Modify: all nine new documents as needed.
- Test: documentation link/status consistency check via repository search/manual review.

**Interfaces:**
- Consumes: all created docs.
- Produces: internally consistent documentation set with no unsupported current-state claims.

- [ ] **Step 1: Search for premature mandatory wording**
  Check `Kafka`, `RabbitMQ`, `Redis`, `Keycloak`, `Kitchen`, and `algorithm` references; revise any statement that makes deferred work mandatory or current.
- [ ] **Step 2: Cross-check statuses and entity names**
  Compare all current-state claims to source entities/services and correct mismatches.
- [ ] **Step 3: Check links and headings**
  Verify all nine documents link to existing files and the legacy report remains referenced.
- [ ] **Step 4: Report completion accurately**
  State which files were created, what checks ran, and any remaining unverified field-survey items.

No application-code commit is required for this documentation-only plan.
