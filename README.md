# Frontline Tickets API — REST Assured Tests

Automated API tests for the Frontline Tickets REST API, written with REST Assured, JUnit 5 and Maven. The tests treat the API as a black box: the API source is never modified.

## Project structure

```text
src/test/java/com/frontline/
  specs/RequestSpecFactory.java              Base URL and JSON request specification
  tests/claims/ClaimTestHelpers.java         Shared fixtures (events, ticket types, claims)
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

Start the Frontline Tickets API on `http://localhost:8080` with its PostgreSQL database, then run:

```bash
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

The GitHub Actions workflow generates an Allure HTML report after each run and publishes it to GitHub Pages. The downloaded report is saved locally under `reports/allure-report/`.

## Known findings

Tests that document differences from the OpenAPI contract or behaviours treated as defects by the test plan are listed in `docs/TEST_RESULTS.md`.

- `ClaimCreationApiTest.ticketClaim` and `ClaimRetrievalApiTest.getTicketClaim` verify the `createdAt` date-time schema mismatch. They assert the expected OpenAPI validation exception while the mismatch exists.
- `ClaimCreationApiTest.blankIdempotencyKey` (TC-API-012) checks the expected `400 Bad Request` response. The current API accepts a blank key, which is documented as a finding.
- The malformed JSON test verifies the `400 Bad Request` response and its returned fields.

## Continuous integration

The workflow needs these repository secrets: `POSTGRES_DB`, `POSTGRES_USER` and `DB_PASSWORD`. They configure the PostgreSQL service and the API's database connection, and are never stored in the repository.

`.github/workflows/maven.yml` runs on pushes to `master`. It checks out the API repository, starts PostgreSQL and the API, runs the test suite, and publishes the Allure report.