# Design: Project Brief and Documentation Set

## Intent
Create a practical documentation set for the personal Restaurant Management System project. The documents will support Project 3 implementation now and a direct path to a graduation thesis later, while keeping current code, planned scope, optional research, and unverified assumptions distinct.

## Why
The existing repository has a useful Spring Boot + React foundation and a long Project 3 report, but lacks a compact project brief and focused documents for business workflows, domain/state design, role permissions, architecture, roadmap, and the optional kitchen scheduling research direction.

## Goals
- Provide one central brief that explains the project in a few minutes.
- Describe the restaurant workflow from reservation through payment.
- Define actors, use cases, roles, domain entities, and valid state transitions.
- Record the intended technology direction: Spring Boot, ReactJS, Keycloak, Redis, and Kafka/RabbitMQ.
- Separate Project 3 scope, thesis extensions, optional algorithm research, and items requiring field validation.
- Keep the material usable for implementation, report writing, and defense preparation.

## Non-goals
- Do not implement features or alter application code.
- Do not claim Keycloak, Redis, Kafka/RabbitMQ, Kitchen UI, or algorithm scheduling already exist.
- Do not commit to delivery, route optimization, multi-branch, or microservices scope.
- Do not replace the existing long report; link to it and identify where it may need later alignment.

## Constraints
- This is a solo project.
- Existing implementation is a layered Spring Boot REST backend and React/Vite frontend.
- Current persistence defaults to H2, with MySQL configuration available.
- The documentation must remain honest about what is current versus proposed.
- Real restaurant workflows still need field validation.

## Approaches considered
1. Full academic document tree: comprehensive but too much premature structure for a solo project.
2. Practical staged set (chosen): one central brief plus focused documents for requirements, workflows, domain, states, architecture, access, roadmap, and algorithm research. This balances depth and maintainability.
3. One large brief: easy to start but difficult to update and reuse in reports/design work.

## Chosen document set
- `docs/PROJECT_BRIEF.md`
- `docs/REQUIREMENTS.md`
- `docs/BUSINESS_WORKFLOWS.md`
- `docs/DOMAIN_MODEL.md`
- `docs/STATE_MACHINES.md`
- `docs/ARCHITECTURE.md`
- `docs/ROLE_AND_ACCESS_MATRIX.md`
- `docs/ROADMAP.md`
- `docs/RESEARCH_ALGORITHM.md`

## Documentation conventions
Each document labels content as one of:
- **Current:** visible in the repository today.
- **Project 3:** intended near-term scope.
- **Thesis extension:** later scope.
- **Optional research:** candidate research direction, not a commitment.
- **To validate:** requires restaurant survey, supervisor confirmation, or implementation proof.

Mermaid diagrams may be used where they clarify workflows or relationships. The documents should use the current entity names and status values where describing current code, while explicitly marking proposed changes.

## Builder decisions
- Use Vietnamese as the primary language because the project and supervisor discussion are Vietnamese.
- Keep technical names in English where they match code, APIs, or technology names.
- Preserve `docs/BAO_CAO_PROJECT_3.md`; add the new set alongside it rather than rewriting the report in this task.
- Treat Kitchen Display and strict state-transition validation as Project 3 targets/proposed work unless the current code proves otherwise.
- Treat Keycloak, Redis, Kafka/RabbitMQ, load testing, and kitchen scheduling as staged work rather than present capabilities.

## Remaining builder work
Create the nine documents, cross-link them, align claims with the inspected repository, and avoid inventing field-survey facts. No application code changes are required.
