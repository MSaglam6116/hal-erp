# HAL ERP Development Rules

## Product

HAL ERP is a commercial ERP platform for Turkish wholesale fruit and vegetable market businesses.

The system will support:
- multi-company and multi-branch operations
- producers / müstahsil
- customers
- goods receiving
- lot-based inventory
- sales
- current accounts
- producer settlements
- cash and finance
- HKS integration
- e-Invoice
- e-Archive
- e-Producer Receipt
- e-Dispatch
- reporting
- audit logs

## Technology

Backend:
- Java 21
- Spring Boot 4.1.1
- Maven
- PostgreSQL
- Neon
- Spring Data JPA
- Flyway
- Spring Security

Architecture:
- Modular monolith
- REST API
- Package root: com.halerp.backend

## Core Domain Rules

- Use UUID primary keys.
- Database changes must always use Flyway.
- Hibernate ddl-auto must remain validate.
- Never depend on Hibernate schema generation.
- Business data must not be physically deleted unless explicitly justified.
- Prefer status, cancellation and reversal flows.
- Monetary values must use BigDecimal.
- Quantities must use BigDecimal.
- Every tenant-owned business record must be properly scoped.

## Organization Structure

The hierarchy is:

Organization
-> Company
-> Branch

- An organization may contain multiple companies.
- A company may contain multiple branches.
- Users may later have access to one or more branches.
- Never hard-code customer names, cities or branches.

## Inventory Rules

Inventory must be ledger-based.

Do not use a mutable stock quantity as the only source of truth.

Future inventory movements include:
- GOODS_RECEIPT
- SALE
- SALE_RETURN
- ADJUSTMENT_IN
- ADJUSTMENT_OUT
- WASTE
- TRANSFER

Goods received from producers must be traceable by lot.

## Financial Rules

Financial and operational records should be reversed or cancelled rather than deleted.

A future sale cancellation must be able to reverse:
- inventory movement
- current account movement
- HKS operation
- e-document operation

Never use floating-point types for money.

## Integrations

Core business logic must not depend directly on:
- HKS implementation
- QNB
- NES
- other e-document providers

External integrations must use adapters/interfaces.

HKS and e-document network calls must not run inside critical database transactions.

Future integration jobs may use:
- PENDING
- PROCESSING
- SUCCESS
- FAILED
- RETRY_WAIT

## Audit

Critical changes must be auditable.

Examples:
- sale cancellation
- price changes
- quantity changes
- producer settlement changes
- financial adjustments
- integration retries

## Development Rules

Before modifying code:
1. Inspect existing implementation.
2. Preserve architecture and naming conventions.
3. Do not modify unrelated files.
4. Do not add unnecessary dependencies.
5. Prefer simple solutions over premature infrastructure.
6. Do not introduce microservices, Kafka, RabbitMQ, Redis or similar infrastructure unless explicitly requested.
7. Do not commit or push automatically.
8. Do not read or expose secrets or environment-variable values.
9. Do not perform destructive operations outside the repository.
10. At the end of each task report:
- changed files
- migrations added
- architectural decisions
- commands executed
- unresolved concerns