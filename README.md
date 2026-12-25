# Ledger Service

A double-entry ledger API for moving money between accounts, built with Java and Spring Boot on PostgreSQL. It is designed to keep balances correct when many transfers hit the same account at once, when a transfer fails halfway, and when a client sends the same payment twice.

- **Atomic transfers.** Every transfer writes a debit and a credit that sum to zero, in one transaction with both balance updates.
- **Safe under concurrency.** Row locks taken in a fixed order prevent lost updates and deadlocks between opposite transfers.
- **Safe to retry.** An `Idempotency-Key` header makes a repeated payment return the original result. In the tests, 50 simultaneous copies of a request move the money once.
- **Measured.** Row locks are [benchmarked against optimistic locking](#benchmark-row-locks-vs-optimistic-locking).

**Stack:** Java 25, Spring Boot 4.2, Spring Data JPA (Hibernate), PostgreSQL 17, Flyway, Testcontainers, JUnit

## Quick start

You need Docker and JDK 25.

```bash
docker compose up -d --wait
./mvnw spring-boot:run
```

In a second terminal, create two accounts and move some money. Amounts are whole paise, so `50000` is ₹500. On a new database, account 1 is the built-in funding account, so these two get ids 2 and 3.

```bash
curl -s localhost:8080/accounts -H 'Content-Type: application/json' -d '{"ownerName":"Asha","currency":"INR"}'
curl -s localhost:8080/accounts -H 'Content-Type: application/json' -d '{"ownerName":"Ravi","currency":"INR"}'

curl -s localhost:8080/accounts/2/deposits -H "Idempotency-Key: $(uuidgen)" \
  -H 'Content-Type: application/json' -d '{"amount":50000}'

KEY=$(uuidgen)
curl -s localhost:8080/transfers -H "Idempotency-Key: $KEY" \
  -H 'Content-Type: application/json' -d '{"fromAccountId":2,"toAccountId":3,"amount":20000}'
```

Run the last `curl` again with the same `KEY`: you get the same transfer back, and the balance of account 2 stays at 30000.

```bash
curl -s localhost:8080/accounts/2
curl -s localhost:8080/accounts/2/entries
```

## API

| Method and path | What it does |
|---|---|
| `POST /accounts` | Create an account |
| `GET /accounts/{id}` | Get an account and its balance |
| `POST /accounts/{id}/deposits` | Add money to an account (needs `Idempotency-Key`) |
| `GET /accounts/{id}/entries?limit=20&before={entryId}` | Account history, newest first |
| `POST /transfers` | Move money between two accounts (needs `Idempotency-Key`) |
| `GET /transfers/{id}` | Get a transfer |

Errors use the `application/problem+json` format (RFC 9457):

| Status | When |
|---|---|
| 400 | Invalid request, or a missing `Idempotency-Key` |
| 404 | The account or transfer doesn't exist |
| 422 | A business rule was broken: insufficient funds, different currencies, or a key reused for a different request |

## How a transfer works

```mermaid
sequenceDiagram
    participant C as Client
    participant A as Ledger API
    participant D as PostgreSQL
    C->>A: POST /transfers with Idempotency-Key
    A->>D: BEGIN
    A->>D: Insert the key, or skip if it exists
    alt New key
        A->>D: Lock both accounts, lower id first
        A->>A: Check funds, currency and account type
        A->>D: Insert the transfer and its two entries
        A->>D: Update both balances, link the key to the transfer
    else Key already used
        A->>D: Load the original transfer
        A->>A: Check that the request is the same
    end
    A->>D: COMMIT
    A-->>C: 201 with the transfer
```

A transfer of 20000 from account 2 to account 3 creates two ledger entries:

| Account | Amount |
|---|---|
| 2 | -20000 |
| 3 | +20000 |

Deposits work the same way, with the money coming from a funding account. Its negative balance shows how much has entered the system, so the whole ledger always sums to zero.

## Design decisions

**Row locks for transfers.** Without a lock, 100 simultaneous transfers from an account with money for 50 all succeeded, because they read the same old balance. Transfers now read both accounts with a row lock, so transfers on the same account wait for each other. Java's `synchronized` would not work with more than one copy of the app.

**A fixed lock order.** If A pays B while B pays A, each transfer can hold one row and wait for the other forever. Always locking the lower account id first makes that impossible. Deposits lock the customer first and the funding account last.

**The key is saved in the same transaction as the money.** A crash can't leave one without the other, and a failed transfer doesn't use up its key. When two copies of a request arrive together, the primary key on the key column makes the second wait until the first commits or rolls back. Keys are deleted by a daily job once they are more than 24 hours old.

**The database enforces the rules too.** `CHECK` constraints stop a customer balance going below zero, and a partial unique index allows only one funding account per currency.

**Whole paise in a `BIGINT`.** Floating-point numbers can't represent amounts like 0.10 exactly.

**Keyset pagination for account history.** Each page starts from the last entry id seen. Deep pages stay fast, and new entries don't shift the pages.

## Benchmark: row locks vs optimistic locking

The optimistic version uses a version column, with up to 3 tries and a short random pause between them. 20 threads send transfers non-stop through a pool of 10 connections.

| Scenario | Strategy | Transfers/s | p99 latency | Gave up |
|---|---|---|---|---|
| 2 accounts (heavy contention) | **Row lock** | about 420 | about 1,000 ms | **0%** |
| 2 accounts (heavy contention) | Version + retry | about 340 | about 93 ms | 41% |
| 1,000 accounts (light contention) | **Row lock** | about 2,200 | about 110 ms | 0% |
| 1,000 accounts (light contention) | Version + retry | about 2,200 | about 93 ms | 0% |

With light contention the two are equally fast. On a busy pair of accounts, optimistic locking answers quickly but gives up on 41% of transfers, while row locks make callers wait and complete all of them. For payments, waiting is better than failing, so the API uses row locks.

Each figure is the median of five 2-second rounds, and two full runs agreed closely. They were measured on a laptop (Ryzen 9 8940HX, WSL2, PostgreSQL in Docker), so compare the strategies rather than reading them as production speeds. The p99 includes transfers that gave up.

To run it yourself (about a minute):

```bash
./mvnw test -Dtest=LockingBenchmark
```

## Tests

```bash
./mvnw test
```

The tests run against a real PostgreSQL started by Testcontainers, so Docker must be running. They cover:

- **Atomicity:** the database rejects the last update of a transfer, and nothing is saved.
- **Concurrency:** 100 simultaneous transfers from one account, 50 transfers each way between two accounts, and 100 simultaneous deposits.
- **Idempotency:** repeated, changed, failed and simultaneous requests with the same key.
- **API:** validation, error responses and pagination.

## Known limits

- There is no authentication, so idempotency keys are shared by all clients. With users, a key would be unique per user.
- All deposits in one currency lock the same funding account, so they run one at a time.
- Only INR has a funding account, so deposits in other currencies are rejected.
