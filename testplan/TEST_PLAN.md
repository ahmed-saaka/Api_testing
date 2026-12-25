# Frontline Tickets API — Test Plan

## 1. Introduction

This test plan defines the approach for testing the Frontline Tickets REST API developed in the previous Spring Web Fundamentals lab. The focus is on verifying that ticket claims are created correctly, that repeated requests do not create duplicate claims, and that the API protects ticket inventory when availability is limited or exhausted.

Testing is performed against the existing Spring Boot application backed by PostgreSQL. The application is treated as the system under test; its implementation is not modified to accommodate test results.

The tests combine manual API exploration using Postman with automated integration tests written using Java, JUnit 5 and REST Assured. Allure is used to generate test execution reports.

## 2. Test objectives

The objectives are to:

- Verify that clients can create and retrieve ticket claims.
- Confirm that ticket availability is reported correctly.
- Verify request validation and appropriate error responses.
- Confirm that repeated requests with the same idempotency key do not create additional claims.
- Verify that reusing an idempotency key with a different request body, or for a different event, is rejected.
- Verify that concurrent retries with the same key result in only one claim.
- Confirm that the API rejects claims when insufficient tickets are available.
- Validate response status codes, headers and contract-defined response fields.
- Identify differences between the documented OpenAPI contract and the behaviour of the running application.

## 3. Scope

### 3.1 Endpoints under test

The test scope focuses on the ticket-claiming functionality and its associated availability endpoint.

| HTTP method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/events/{eventId}/claims` | Create a ticket claim |
| GET | `/api/events/{eventId}/claims/{claimId}` | Retrieve an existing claim |
| GET | `/api/events/{eventId}/ticket-types/{ticketTypeId}/availability` | Retrieve ticket availability |

The tests cover successful operations, invalid requests, missing resources, inventory conflicts and idempotency behaviour.

The event and ticket-type management endpoints are used only to provision isolated test data. They are not the primary subjects of the automated test suite.

### 3.2 HTTP method clarification

The assignment brief refers to GET, POST, PUT and DELETE operations. However, the claim-related API exposes POST for creating claims and GET for retrieving claims. It does not expose PUT or DELETE operations for claims.

The current test scope is based on the claim-related endpoints developed for the Frontline Tickets API. No unsupported claim endpoints are invented to satisfy the HTTP method requirement.

The event and ticket-type management endpoints provide the test data required by the claim tests. Their use for test setup does not change the primary scope of this test plan.

## 4. Test environment and tools

Testing uses the original Frontline Tickets Spring Boot application and its PostgreSQL database.

| Component | Tool or configuration |
|---|---|
| Application | Frontline Tickets Spring Boot API |
| Base URL | `http://localhost:8080` |
| Database | PostgreSQL |
| API exploration | Postman |
| Test framework | JUnit 5 |
| API testing library | REST Assured |
| Build tool | Apache Maven |
| Contract validation | OpenAPI validator for REST Assured |
| Test reporting | Allure |
| CI/CD | GitHub Actions |
| Containerisation | Docker |

The API must be running and connected to PostgreSQL before local integration tests are executed.

The OpenAPI specification is used as the reference for endpoint paths, request fields, response fields, status codes and headers.

## 5. API contract and validation requirements

### 5.1 Create a ticket claim

**Method:** POST

**Endpoint:** `/api/events/{eventId}/claims`

**Required header:**

- `Idempotency-Key`: identifies a logical claim request and prevents duplicate processing during retries.

**Request body:**

| Field | Type | Validation |
|---|---|---|
| `ticketTypeId` | Integer | Required |
| `buyerId` | String | Required |
| `quantity` | Integer | Minimum 1, maximum 10. Not listed as required in the OpenAPI specification; behaviour when omitted is not asserted as a contract requirement |

**Expected successful response:**

- Status: `201 Created`
- Content-Type: `application/json`
- `Location`: URI of the created claim.
- Response body: `TicketClaimResponse`.

The response body contains:

- `claimId`
- `eventId`
- `ticketTypeId`
- `buyerId`
- `quantity`
- `unitPrice`
- `totalPrice`
- `createdAt`

The tests verify the relevant response fields rather than comparing the entire response payload. This allows additional response fields without unnecessarily breaking existing tests.

The price calculation is also checked:

`totalPrice = unitPrice × quantity`

**`createdAt` format:** the OpenAPI specification declares `createdAt` as `format: date-time`. RFC 3339 defines that format with a timezone offset (for example `2026-12-22T15:33:00Z`). The implementation serialises a Java `LocalDateTime`, which has no offset (for example `2026-12-22T15:33:00`). This is a contract mismatch. The response is checked against the specification, and the difference is recorded as a finding.

### 5.2 Retrieve a ticket claim

**Method:** GET

**Endpoint:** `/api/events/{eventId}/claims/{claimId}`

**Expected successful response:**

- Status: `200 OK`
- Content-Type: `application/json`
- Response body: `TicketClaimResponse`.

The returned claim must correspond to the requested event and claim identifiers.

The current OpenAPI specification documents the successful `200` response but does not document a `404` response for this operation. Unknown claims and claims requested under the wrong event return `404 Not Found` with an `ApiError` body, as implemented by the application. These behaviours are tested and the missing documentation is recorded in Section 12.

### 5.3 Check ticket availability

**Method:** GET

**Endpoint:** `/api/events/{eventId}/ticket-types/{ticketTypeId}/availability`

**Expected successful response:**

- Status: `200 OK`
- Content-Type: `application/json`
- Response body: `TicketAvailabilityResponse`.

The response contains:

- `ticketTypeId`
- `name`
- `capacity`
- `claimedCount`
- `availableCount`
- `maxPerRequest`

The following relationship must hold:

`availableCount = capacity − claimedCount`

The current OpenAPI specification documents the successful `200` response but does not document a `404` response for this endpoint. Unknown events and ticket types return `404 Not Found` with an `ApiError` body, as implemented by the application. These behaviours are tested and the missing documentation is recorded in Section 12.

### 5.4 Error response contract

The API uses an `ApiError` response body containing:

| Field | Description |
|---|---|
| `timestamp` | Time the error occurred |
| `status` | HTTP status code |
| `error` | HTTP reason phrase |
| `message` | Description of the error |
| `fields` | Field-level validation errors, where applicable |

The expected error categories are:

| Status | Meaning | Example |
|---|---|---|
| 400 | Bad Request | Invalid request body or missing required header |
| 404 | Not Found | Event or ticket type does not exist |
| 409 | Conflict | Insufficient availability or idempotency conflict |

For 400 responses caused by request-body validation, `fields` contains an entry for each invalid field, keyed by field name (for example `quantity` or `buyerId`). For 400 responses caused by a missing required header, the test checks the error response. Blank-header rejection is treated separately as a business requirement in TC-API-012.

The response body is checked for the documented error fields and relevant messages. Exact error messages are asserted only where the API contract or verified implementation makes them predictable.

## 6. Test approach

Testing is carried out in three stages.

### 6.1 Manual API exploration

Postman is used to send requests to the running API and inspect actual responses.

The Postman collection covers claim creation, claim retrieval and availability endpoints, including relevant successful and error scenarios.

The collection is exported into the submission repository. Any difference between the OpenAPI specification and the observed API response is recorded as a test finding.

### 6.2 Automated API testing

REST Assured is used with JUnit 5 to automate the scenarios in this plan.

Tests follow the Given-When-Then structure:

- **Given:** establish the required request data and preconditions.
- **When:** send the HTTP request.
- **Then:** validate the response status, headers and body.

The OpenAPI validator checks response contract compliance where supported. Additional assertions verify important business rules, including price calculations, inventory updates and idempotency.

CSV-backed parameterized tests are used for suitable sets of input and test-data scenarios.

### 6.3 Test independence

Automated tests must not depend on execution order or on inventory consumed by previous tests.

Automated tests provision their own events and ticket types using the available management endpoints. Each test uses isolated test data and does not depend on records created by another test.

Test-created events and ticket types are retained where claims prevent their deletion. Claims have no delete operation, and the claim-to-event foreign key uses `ON DELETE RESTRICT`. Each test uses uniquely named records, so retained data does not affect other scenarios.

Concurrent retry tests issue actual parallel HTTP requests rather than simulate concurrency through sequential calls.

## 7. Test scenarios

The following scenarios define the expected API behaviour. Expected results are based on the OpenAPI contract or, where the contract is silent, on the verified application behaviour. A scenario that fails is recorded as a finding; the expected result is not weakened to match the implementation.

The **Actual result** and **Pass/Fail** columns are updated based on automated execution.

### 7.1 Claim creation and validation

| ID | Endpoint | Test scenario | Type | Expected result | Actual result | Pass/Fail |
|---|---|---|---|---|---|---|
| TC-API-001 | POST claims | Create a valid claim | Positive | `201 Created`, correct claim response fields | Claim created successfully; response fields validated | Pass |
| TC-API-002 | POST claims | Submit without the Idempotency-Key header | Negative | `400 Bad Request` with an ApiError response | Request rejected as expected | Pass |
| TC-API-003 | POST claims | Submit an invalid body with required fields missing | Negative | `400 Bad Request`; relevant validation fields returned | Missing `buyerId` and `ticketTypeId` rejected | Pass |
| TC-API-004 | POST claims | Submit a claim for an unknown event | Negative | `404 Not Found` | Request returned expected status | Pass |
| TC-API-005 | POST claims | Submit a claim for an unknown ticket type | Negative | `404 Not Found` | Request returned expected status | Pass |
| TC-API-006 | POST claims | Submit quantity 0 or greater than 10 | Negative | `400 Bad Request`; quantity validation error | Invalid quantities rejected | Pass |
| TC-API-007 | POST claims | Request more tickets than are available | Negative | `409 Conflict`; inventory unchanged | Insufficient inventory rejected | Pass |
| TC-API-008 | POST claims | Retry the same request using the same idempotency key | Positive | Both requests return `201 Created`, same claim ID and Location | Replay returned the original claim; inventory deducted once | Pass |
| TC-API-009 | POST claims | Reuse an idempotency key with a different request body | Negative | `409 Conflict`; no additional claim | Request rejected and inventory remained unchanged | Pass |
| TC-API-010 | POST claims | Send 10 identical requests concurrently using the same idempotency key | Edge | All requests return `201 Created` with the same claim ID and Location; inventory deducted once | Concurrent requests returned the same claim; inventory deducted once | Pass |
| TC-API-011 | POST claims | Use a ticket type belonging to a different event | Negative | `404 Not Found`; no claim created | Request returned expected status | Pass |
| TC-API-012 | POST claims | Submit a blank Idempotency-Key header | Negative | `400 Bad Request`; no claim created | Blank key rejected | Pass |
| TC-API-013 | POST claims | Submit a valid claim for quantity 1 | Positive | `201 Created` | Valid boundary quantity accepted | Pass |
| TC-API-014 | POST claims | Submit a valid claim for quantity 10 | Edge | `201 Created` | Valid boundary quantity accepted | Pass |
| TC-API-028 | POST claims | Submit malformed JSON | Negative | `400 Bad Request`; inspect response against ApiError structure | Malformed request returned expected status; response fields checked by test | Pass |
| TC-API-029 | POST claims | Reuse an idempotency key with the same body for a different event | Negative | `409 Conflict`; no additional claim | Request rejected as expected | Pass |

### 7.2 Claim retrieval

| ID | Endpoint | Test scenario | Type | Expected result | Actual result | Pass/Fail |
|---|---|---|---|---|---|---|
| TC-API-015 | GET claim | Retrieve an existing claim | Positive | `200 OK` with correct claim details | Claim retrieved and response fields validated | Pass |
| TC-API-016 | GET claim | Retrieve a claim using an unknown event ID | Negative | `404 Not Found` with an ApiError response | Expected error response returned | Pass |
| TC-API-017 | GET claim | Retrieve an unknown claim ID | Negative | `404 Not Found` with an ApiError response | Expected error response returned | Pass |
| TC-API-018 | GET claim | Retrieve an existing claim using the wrong event ID | Negative | `404 Not Found` | Expected status and error response returned | Pass |

### 7.3 Ticket availability and inventory protection

| ID | Endpoint | Test scenario | Type | Expected result | Actual result | Pass/Fail |
|---|---|---|---|---|---|---|
| TC-API-019 | GET availability | Retrieve availability for an existing ticket type | Positive | `200 OK` with correct availability fields | Response fields validated | Pass |
| TC-API-020 | GET availability | Retrieve availability for an unknown event | Negative | `404 Not Found` with an ApiError response | Expected error response returned | Pass |
| TC-API-021 | GET availability | Retrieve availability for an unknown ticket type | Negative | `404 Not Found` with an ApiError response | Expected error response returned | Pass |
| TC-API-022 | GET availability | Verify availability after a successful claim | Edge | Claimed count increases and available count decreases | Inventory values verified after claim | Pass |
| TC-API-023 | POST claims and GET availability | Verify availability after an idempotent retry | Edge | Inventory is deducted only once | Same claim ID and Location returned; inventory deducted once | Pass |
| TC-API-024 | POST claims and GET availability | Attempt to claim tickets when availability is zero | Negative | `409 Conflict`; available count remains zero | Sold-out request rejected; inventory remained unchanged | Pass |
| TC-API-025 | POST claims and GET availability | Partially sell out a ticket type: initial claim of 6, then claim 3, then request 2 | Edge | First additional claim succeeds; second returns `409 Conflict`; one ticket remains | Final inventory was 9 claimed and 1 available | Pass |
| TC-API-026 | GET availability | Verify availability after full sell-out | Edge | Available count is zero and claimed count equals capacity | Full sell-out and inventory values verified | Pass |
| TC-API-027 | POST claims | Verify the total claim price | Positive | `totalPrice` equals `unitPrice × quantity` | Total price assertion passed | Pass |

**Execution summary:** 30 automated test executions completed successfully, with 0 failures, 0 errors and 0 skipped tests.

## 8. Critical business scenarios

### 8.1 Retry safety and idempotency

This is one of the most important behaviours of the claiming API.

A client may send a claim request successfully but fail to receive the response because of a network interruption. If the client retries the same request, the API must not issue another claim.

The test sends the same request twice using the same `Idempotency-Key`.

The expected behaviour is:

- The first request creates a claim and returns `201 Created`.
- The second request returns the original claim rather than creating another one.
- Both responses contain the same claim ID and claim details.
- Both responses contain the same `Location` header.
- Ticket availability is reduced only once.

The current controller returns `201 Created` for the replay as well as the original request. The test explicitly expects `201` for both responses rather than assuming that a replay returns `200 OK`.

A separate test (TC-API-009) reuses the same key with a different request body. This returns `409 Conflict` and does not create another claim. A further test (TC-API-029) reuses the same key and body for a different event, with the same expected result.

A concurrency test (TC-API-010) releases 10 identical requests from a shared start signal, using an executor so that the requests are sent in parallel. The pass criteria are:

- Every response is `201 Created`.
- Every response carries the same `claimId` and Location.
- Inventory is deducted by the claimed quantity only once.

The automated tests passed these retry and concurrency scenarios.

### 8.2 Sold-out protection

The API must not allow ticket claims to exceed available inventory.

The tests use ticket types with controlled capacities and create claims until availability reaches zero.

The final claim attempt must return `409 Conflict`.

The tests then retrieve ticket availability and verify:

- `availableCount` is zero.
- `claimedCount` equals ticket capacity.
- The rejected request does not change inventory.

A partial sell-out scenario is also tested. The current CSV data starts with a capacity of 10 and an initial claim of 6. A subsequent claim for 3 succeeds. A request for another 2 is rejected with `409 Conflict`, leaving one ticket available.

## 9. Test data management

Dedicated events and ticket types are provisioned through the management endpoints `POST /api/events` and `POST /api/events/{eventId}/ticket-types`.

This avoids relying on existing demonstration records or consuming their shared inventory. Tests use unique buyer identifiers and idempotency keys and do not depend on a particular execution order.

CSV files provide reusable input data for parameterized tests. Test data is stored separately from the test implementation to reduce hardcoded values in the test methods.

## 10. CI/CD and reporting

The automated test project is containerised using Docker. The test container executes the Maven test suite against the running API. The application and PostgreSQL database are started separately within the CI environment.

The GitHub Actions workflow:

1. Checks out the test repository and the application source needed to run the API.
2. Starts the PostgreSQL database.
3. Starts the Frontline Tickets API with the appropriate database configuration.
4. Waits for the API to become ready.
5. Executes the Maven test suite.
6. Generates the Allure report.
7. Uploads test results and the generated report as workflow artifacts.
8. Publishes the Allure report through GitHub Pages.

The API and automated test suite are maintained in separate repositories. The CI workflow obtains both, starts the application against a PostgreSQL service, and runs the tests against that running application.

The workflow is configured to fail when automated tests fail. This ensures unsuccessful test execution is visible in the pipeline.

The latest GitHub Actions workflow completed successfully, and the published Allure report was opened and verified to display the test results.

Allure provides an overview of passed and failed tests, execution details and failure information. The generated report is also available through the configured GitHub Pages deployment.

## 11. Test deliverables

The submission contains:

- This API test plan.
- A Maven-based REST Assured project.
- Automated JUnit 5 test cases.
- CSV test data for parameterized tests.
- A Postman collection covering the relevant API endpoints.
- OpenAPI response validation.
- Dockerfile for running the test suite.
- GitHub Actions workflow.
- Allure reporting and GitHub Pages publication.
- README explaining the project structure, test coverage, execution instructions and reporting approach.
- A record of differences found between the OpenAPI specification and the running application.

## 12. Known contract and scope limitations

The current OpenAPI specification documents `200 OK` for claim retrieval and ticket availability but does not explicitly document their possible `404 Not Found` responses (TC-API-016, 017, 020 and 021). These behaviours are asserted by the tests and recorded as documentation gaps.

The claim API exposes POST and GET operations but does not expose PUT or DELETE operations for claims. The test scope therefore focuses on the claim-related endpoints developed for the application. Event and ticket-type management endpoints are used to provision test data rather than treated as the primary test scope.

The OpenAPI specification declares `createdAt` as a date-time value, while the application serialises a `LocalDateTime` without a timezone offset. This is a contract mismatch identified during response validation.

The malformed JSON scenario (TC-API-028) returns `400 Bad Request`. The response is inspected against the expected `ApiError` structure because the current exception handler does not explicitly handle malformed JSON.

The partial sell-out test data uses an initial capacity of 10, an initial claim of 6, a subsequent claim of 3 and a rejected request for 2. This leaves one ticket available, matching the automated test data.

The tests do not invent endpoints or change the original application to make it conform to assumptions that are absent from the supplied contract.

## 13. Conclusion

This test plan focuses on the correctness, reliability and contract compliance of the Frontline Tickets claiming API. Particular attention is given to idempotency, concurrent retries and ticket availability because failures in these areas could result in duplicate claims or overselling.

The automated suite contains 30 successful test executions covering claim creation, validation, retrieval, idempotency, concurrency and inventory protection.

Combining manual Postman exploration, automated REST Assured tests, OpenAPI validation, Docker and GitHub Actions provides repeatable evidence that the API behaves as expected and that regressions can be detected during future changes.