# Frontline Tickets API — REST Assured Tests

Automated API tests for the Frontline Tickets REST API, written with REST Assured, JUnit 5 and Maven. The tests treat the API as a black box: the API source is never modified.

## Project structure

```text
src/test/java/com/frontline/
  specs/RequestSpecFactory.java              Base URL and JSON request specification
  tests/support/ClaimTestHelpers.java        Shared fixtures and contract assertions
  tests/claims/ClaimCreationApiTest.java     Claim creation and validation
  tests/claims/ClaimIdempotencyApiTest.java  Idempotency and concurrent retries
  tests/claims/ClaimRetrievalApiTest.java    Claim retrieval
  tests/claims/TicketAvailabilityApiTest.java Availability and sell-out
  tests/events/EventApiTest.java             Event endpoints
  tests/tickettypes/TicketTypeApiTest.java   Ticket type creation
src/test/resources/
  config/dev.properties                      Base URL (overridable with -Dbase.url)
  testdata/                                  CSV data for parameterised tests
docs/TEST_RESULTS.md                         Findings from contract validation
testplan/TEST_PLAN.md                        Test plan and scenario definitions
postman/                                     Postman collection and globals
reports/allure-report/                       Downloaded Allure HTML report
```

## Scenario coverage

| Plan scenario | Test |
|---|---|
| TC-API-001 valid claim | `ClaimCreationApiTest.ticketClaim` |
| TC-API-002 missing Idempotency-Key | `ClaimCreationApiTest.missingIdempotencyKey` |
| TC-API-003 invalid body | `ClaimCreationApiTest.missingBuyerId`, `missingTicketTypeId` |
| TC-API-004 unknown event | `ClaimCreationApiTest.unknownEvent` |
| TC-API-005 unknown ticket type | `ClaimCreationApiTest.unknownTicketType` |
| TC-API-006 quantity bounds | `ClaimCreationApiTest.invalidClaimQuantity` |
| TC-API-007 more than available | `TicketAvailabilityApiTest.soldOutEventTest` |
| TC-API-008 idempotent replay | `ClaimIdempotencyApiTest.idempotencyReplay` |
| TC-API-009 key, different body | `ClaimIdempotencyApiTest.idempotencyKeyWithDifferentBody` |
| TC-API-010 concurrent retries | `ClaimIdempotencyApiTest.concurrentIdempotencyRequests` |
| TC-API-011 ticket type of another event | `ClaimCreationApiTest.ticketTypeBelongsToAnotherEvent` |
| TC-API-012 blank Idempotency-Key | `ClaimCreationApiTest.blankIdempotencyKey` |
| TC-API-013, 014 quantity 1 and 10 | `ClaimCreationApiTest.claimQuantityBoundary` |
| TC-API-015 retrieve claim | `ClaimRetrievalApiTest.getTicketClaim` |
| TC-API-016 unknown event for claim | `ClaimRetrievalApiTest.getClaimWithUnknownEvent` |
| TC-API-017 unknown claim | `ClaimRetrievalApiTest.getUnknownClaim` |
| TC-API-018 claim under wrong event | `ClaimRetrievalApiTest.getClaimUsingWrongEvent` |
| TC-API-019 availability | `TicketAvailabilityApiTest.getTicketAvailability` |
| TC-API-020 unknown event for availability | `TicketAvailabilityApiTest.getAvailabilityWithUnknownEvent` |
| TC-API-021 unknown ticket type for availability | `TicketAvailabilityApiTest.getAvailabilityWithUnknownTicketType` |
| TC-API-022 availability after claim | `TicketAvailabilityApiTest.availabilityAfterClaim` |
| TC-API-023 inventory after retry | `ClaimIdempotencyApiTest.idempotencyReplay` |
| TC-API-024 zero availability | `TicketAvailabilityApiTest.soldOutEventTest` |
| TC-API-025 partial sell-out | `TicketAvailabilityApiTest.partialSellOut` |
| TC-API-026 full sell-out | `TicketAvailabilityApiTest.soldOutEventTest` |
| TC-API-027 total price | `ClaimCreationApiTest.ticketClaim` and claim helper |
| TC-API-028 malformed JSON | `ClaimCreationApiTest.malformedJson` |
| TC-API-029 key, different event | `ClaimIdempotencyApiTest.idempotencyKeyReusedForDifferentEvent` |

## Running the tests locally

The test suite does not start the API or PostgreSQL automatically. Start PostgreSQL first. For a local Docker-based database, run:

```powershell
docker run --name frontline-postgres -e POSTGRES_DB=frontline_tickets -e POSTGRES_USER=postgres -e "POSTGRES_PASSWORD=<your-local-postgres-password>" -p 5432:5432 -d postgres:18
```

If the container already exists, start it with `docker start frontline-postgres` instead.

From the `spring_web_foundamentals` API repository, configure the database connection in PowerShell and start the API:

```powershell
$env:DB_URL = "jdbc:postgresql://localhost:5432/frontline_tickets"
$env:DB_USERNAME = "postgres"
$env:DB_PASSWORD = "<your-local-postgres-password>"
mvn spring-boot:run
```

Keep that terminal running. In a second terminal, open this REST Assured project and run:

```powershell
mvn clean test
```

To point at another API, pass:

```bash
mvn test -Dbase.url=http://your-api-host:8080
```

## Running with Docker

Start the Frontline Tickets API on the host machine, then run:

```bash
docker build -t frontline-tests .
docker run --rm -e BASE_URL=http://host.docker.internal:8080 frontline-tests
```

`host.docker.internal` allows the container to reach the API running on the host machine.

## Reports

Surefire writes test results to `target/surefire-reports/`. Allure results are written to `target/allure-results/`.

The GitHub Actions workflow generates an Allure HTML report after each run and publishes it to GitHub Pages. A report under `reports/allure-report/`, when present, is a local snapshot and is not required to run the tests; the CI-generated report is the published source of truth.

## Known findings

Tests that document differences from the OpenAPI contract or behaviours treated as defects by the test plan are listed in `docs/TEST_RESULTS.md`.

- `ClaimCreationApiTest.ticketClaim` and `ClaimRetrievalApiTest.getTicketClaim` verify the `createdAt` date-time schema mismatch. They assert the expected OpenAPI validation exception while the mismatch exists. The API should return an RFC 3339 timestamp including a UTC offset (for example, by serializing an offset-aware date-time) or the API team should explicitly revise the OpenAPI contract if its intended representation differs. Keep this as an API defect/follow-up; this test project does not modify the API.
- `ClaimCreationApiTest.blankIdempotencyKey` (TC-API-012) checks the expected `400 Bad Request` response. The current API accepts a blank key, which is documented as a finding.
- The malformed JSON test verifies the `400 Bad Request` response and its returned fields.

## Continuous integration

The workflow requires these repository secrets: `POSTGRES_DB`, `POSTGRES_USER` and `DB_PASSWORD`. The workflow constructs `DB_URL` from `POSTGRES_DB` and supplies `DB_USERNAME` from `POSTGRES_USER`; `DB_PASSWORD` is used for the PostgreSQL service and API connection. These values must be configured under the repository's Settings → Secrets and variables → Actions and must never be committed. The committed `src/test/resources/config/dev.properties` contains only the non-secret local base URL; do not put passwords, tokens or other credentials in it.

`.github/workflows/maven.yml` runs on pushes to `master`. It checks out the API repository, starts PostgreSQL and the API, runs the test suite, and publishes the Allure report.