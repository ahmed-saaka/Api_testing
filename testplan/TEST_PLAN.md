# Frontline Tickets API — Test Plan

## 1. Introduction

This test plan defines the approach for testing the Frontline Tickets REST API developed in the previous Spring Web Fundamentals lab. The focus is on verifying that ticket claims are created correctly, that repeated requests do not create duplicate claims, and that the API protects ticket inventory when availability is limited or exhausted.

Testing will be performed against the existing Spring Boot application backed by PostgreSQL. The application will be treated as the system under test; its implementation will not be modified to accommodate the test results.

The tests will combine manual API exploration using Postman with automated integration tests written using Java, JUnit 5 and REST Assured. Allure will be used to generate test execution reports.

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

The primary scope is the ticket-claiming functionality and its associated availability endpoint.

| HTTP method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/events/{eventId}/claims` | Create a ticket claim |
| GET | `/api/events/{eventId}/claims/{claimId}` | Retrieve an existing claim |
| GET | `/api/events/{eventId}/ticket-types/{ticketTypeId}/availability` | Retrieve ticket availability |

The tests will cover successful operations, invalid requests, missing resources, inventory conflicts and idempotency behaviour.

### 3.2 Scope clarification: GET, POST, PUT and DELETE

The assignment brief refers to GET, POST, PUT and DELETE operations. However, the claim-related API exposed by the current OpenAPI specification provides POST for creating claims and GET for retrieving claims. It does not expose PUT or DELETE operations for claims.

The application also has event and ticket-type management endpoints that expose additional HTTP methods, including PUT and DELETE. These operations are separate from the claim functionality.

The primary test scope in this document remains the three claim-related endpoints listed in Section 3.1. The requirement to cover GET, POST, PUT and DELETE across the wider API requires clarification from the instructor. No unsupported claim endpoints will be invented to satisfy the requirement.

## 4. Test environment and tools

Testing will use the original Frontline Tickets Spring Boot application and its PostgreSQL database.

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

The OpenAPI specification will be used as the reference for endpoint paths, request fields, response fields, status codes and headers.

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
- `Location`: URI of the newly created claim.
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

The tests will verify the fields defined by the contract rather than compare the entire response payload. This allows additional response fields, such as future ticket-tier information, without unnecessarily breaking existing tests.

The price calculation will also be checked:

`totalPrice = unitPrice × quantity`

**`createdAt` format:** the OpenAPI specification declares `createdAt` as `format: date-time`. RFC 3339 defines that format with a timezone offset (for example `2026-12-22T15:33:00Z`). The implementation serialises a Java `LocalDateTime`, which has no offset (for example `2026-12-22T15:33:00`). This is a likely contract mismatch. The response is compared with the specification, and the local format is not treated as compliant. Any difference is recorded as a finding.

### 5.2 Retrieve a ticket claim

**Method:** GET

**Endpoint:** `/api/events/{eventId}/claims/{claimId}`

**Expected successful response:**

- Status: `200 OK`
- Content-Type: `application/json`
- Response body: `TicketClaimResponse`.

The returned claim must correspond to the requested event and claim identifiers.

The current OpenAPI specification documents the successful `200` response but does not document a `404` response for this operation. Unknown claims and claims requested under the wrong event are expected to return `404 Not Found` with an `ApiError` body, as the implementation does. Each such test asserts that behaviour and the missing documentation is recorded in Section 12.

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

The current OpenAPI specification documents the successful `200` response but does not document a `404` response for this endpoint. Unknown events and ticket types are expected to return `404 Not Found` with an `ApiError` body, as the implementation does. Each such test asserts that behaviour and the missing documentation is recorded in Section 12.

### 5.4 Error response contract

For documented error responses, the API uses an `ApiError` response body containing:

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

For 400 responses caused by request-body validation, `fields` contains an entry for each invalid field, keyed by field name (for example `quantity` or `buyerId`). For 400 responses caused by a missing required header, the test asserts that the `ApiError` fields are present; `fields` may be empty. Blank-header rejection is treated separately as a business requirement in TC-API-012.

The response body will be checked for the documented error fields and relevant messages. Exact error messages will only be asserted where the API contract or verified implementation makes them predictable.

## 6. Test approach

Testing will be carried out in three stages.

### 6.1 Manual API exploration

Postman will be used to send requests to the running API and inspect actual responses.

The Postman collection will cover the claim creation, claim retrieval and availability endpoints, including their relevant successful and error scenarios.

The collection will be exported into the submission repository. Any difference between the OpenAPI specification and the observed API response will be recorded as a test finding.

### 6.2 Automated API testing

REST Assured will be used with JUnit 5 to automate the scenarios in this plan.

Tests will follow the Given-When-Then structure:

- **Given:** establish the required request data and preconditions.
- **When:** send the HTTP request.
- **Then:** validate the response status, headers and body.

The OpenAPI validator will be used to check response contract compliance where supported. Additional assertions will verify important business rules, including price calculations, inventory updates and idempotency.

CSV-backed parameterized tests will be used for suitable sets of input-validation scenarios.

### 6.3 Test independence

Automated tests must not depend on execution order or on inventory consumed by previous tests.

Automated tests will provision their own events and ticket types using the available management endpoints. Each test will use isolated test data and will not depend on records created by another test.

Test-created events and ticket types are deleted after execution where they have no claims. Records that have claims cannot be deleted through the API, because claims have no delete operation and the claim-to-event foreign key uses `ON DELETE RESTRICT`. Those records are retained. Each test uses uniquely named records, so retained data does not affect other scenarios. Concurrent retry tests must issue actual parallel HTTP requests rather than simulate concurrency through sequential calls.

## 7. Test scenarios

The following scenarios define the expected API behaviour. Expected results are fixed by the OpenAPI contract, or by the implementation where the contract is silent (noted in the scenario). A scenario that fails is recorded as a finding; the expected result is not weakened to match the implementation. Actual results and execution status will be recorded during testing.

### 7.1 Claim creation and validation

| ID | Endpoint | Scenario | Expected result |
|---|---|---|---|
| TC-API-001 | POST claims | Create a valid claim | `201 Created`, `Location` header matching the created claim, and correct claim response fields |
| TC-API-002 | POST claims | Submit a request without the Idempotency-Key header | `400 Bad Request` with an ApiError response |
| TC-API-003 | POST claims | Submit an invalid request body (for example missing `buyerId`, or `ticketTypeId` absent) | `400 Bad Request` with an ApiError response; `fields` contains an entry for each invalid field |
| TC-API-004 | POST claims | Submit a claim for an unknown event | `404 Not Found` with an ApiError response |
| TC-API-005 | POST claims | Submit a claim for an unknown ticket type | `404 Not Found` with an ApiError response |
| TC-API-006 | POST claims | Submit quantity 0 or greater than 10 | `400 Bad Request` with an ApiError response; `fields` contains `quantity` |
| TC-API-007 | POST claims | Request more tickets than are available | `409 Conflict`; inventory remains unchanged |
| TC-API-008 | POST claims | Retry the same request using the same idempotency key | Both requests return `201 Created`; the second response identifies the original claim and returns the same claim details and Location |
| TC-API-009 | POST claims | Reuse an idempotency key with a different request body | `409 Conflict`; no additional claim is created |
| TC-API-010 | POST claims | Send 10 identical requests concurrently using the same idempotency key, released together from a shared start signal | Every response is `201 Created` with the same `claimId` and Location; `availableCount` decreases by the claimed quantity exactly once. A direct database check for a single claim row is an optional additional check |
| TC-API-011 | POST claims | Use a ticket type that belongs to a different event | `404 Not Found`; no claim is created |
| TC-API-012 | POST claims | Submit a blank Idempotency-Key header (for example whitespace only) | `400 Bad Request` is expected because accepting a blank idempotency key could allow unrelated requests to share the same key and interfere with claim processing. The OpenAPI specification permits an empty string, so this is a business requirement rather than a documented contract requirement. If the application accepts a blank key, the test fails and the difference is recorded as a finding. No claim is created in the expected case. |
| TC-API-013 | POST claims | Submit a valid claim for quantity 1 | `201 Created` |
| TC-API-014 | POST claims | Submit a valid claim for quantity 10 | `201 Created` |
| TC-API-028 | POST claims | Submit a malformed request body (unparseable JSON) | `400 Bad Request`. The current exception handler does not explicitly handle malformed JSON. The response body will be inspected and compared with the documented `ApiError` structure. Any difference will be recorded as a finding |
| TC-API-029 | POST claims | Reuse an idempotency key with the same request body but for a different event | `409 Conflict`; no additional claim is created. The idempotency key is globally unique and the service compares `eventId` on replay, so the 409 follows from the code; confirm by running the test |

### 7.2 Claim retrieval

| ID | Endpoint | Scenario | Expected result |
|---|---|---|---|
| TC-API-015 | GET claims/{claimId} | Retrieve an existing claim | `200 OK` with the correct claim details |
| TC-API-016 | GET claims/{claimId} | Retrieve a claim using an unknown event ID | `404 Not Found` with an ApiError response. The OpenAPI specification does not document this response; the gap is recorded in Section 12 |
| TC-API-017 | GET claims/{claimId} | Retrieve an unknown claim ID | `404 Not Found` with an ApiError response. The OpenAPI specification does not document this response; the gap is recorded in Section 12 |
| TC-API-018 | GET claims/{claimId} | Retrieve an existing claim using the wrong event ID | `404 Not Found`; a claim must not be returned under another event |

### 7.3 Ticket availability and inventory protection

| ID | Endpoint | Scenario | Expected result |
|---|---|---|---|
| TC-API-019 | GET availability | Retrieve availability for an existing ticket type | `200 OK` with correct capacity and availability fields |
| TC-API-020 | GET availability | Retrieve availability for an unknown event | `404 Not Found` with an ApiError response. The OpenAPI specification does not document this response; the gap is recorded in Section 12 |
| TC-API-021 | GET availability | Retrieve availability for an unknown ticket type | `404 Not Found` with an ApiError response. The OpenAPI specification does not document this response; the gap is recorded in Section 12 |
| TC-API-022 | GET availability | Verify availability after a successful claim | `claimedCount` increases by the claimed quantity and `availableCount` decreases accordingly |
| TC-API-023 | GET availability | Verify availability after an idempotent retry | Inventory is deducted only once |
| TC-API-024 | POST claims and GET availability | Attempt to claim tickets when availability is zero | `409 Conflict`; `availableCount` remains zero |
| TC-API-025 | POST claims and GET availability | Partially sell out a ticket type with four tickets remaining: claim three, then request two | First claim returns `201 Created`; second returns `409 Conflict`; one ticket remains |
| TC-API-026 | GET availability | Verify availability after full sell-out | `availableCount` is zero and `claimedCount` equals capacity |
| TC-API-027 | POST claims | Verify the total claim price | `totalPrice` equals `unitPrice × quantity` |

## 8. Critical business scenarios

### 8.1 Retry safety and idempotency

This is one of the most important behaviours of the claiming API.

A client may send a claim request successfully but fail to receive the response because of a network interruption. If the client retries the same request, the API must not issue another claim.

The test will send the same request twice using the same `Idempotency-Key`.

The expected behaviour is:

- The first request creates a claim and returns `201 Created`.
- The second request returns the original claim rather than creating another one.
- Both responses contain the same claim ID and claim details.
- Both responses contain the same `Location` header.
- Ticket availability is reduced only once.

The current controller returns `201 Created` for the replay as well as the original request. The test will explicitly expect `201` for both responses rather than assume that a replay returns `200 OK`.

A separate test (TC-API-009) will reuse the same key with a different request body. This must return `409 Conflict` and must not create another claim. A further test (TC-API-029) will reuse the same key and body for a different event, with the same expectation.

A concurrency test (TC-API-010) will release 10 identical requests from a shared start signal, using an executor so that the requests are sent in parallel. The pass criteria are:

- Every response is `201 Created`.
- Every response carries the same `claimId` and Location.
- A single reservation is established by the inventory check. A direct database check for one claim row is optional and runs only where the test environment permits it.
- `availableCount` has decreased by the claimed quantity once, not once per request.

### 8.2 Sold-out protection

The API must not allow ticket claims to exceed the available inventory.

The test will use a ticket type with a controlled capacity and create claims until the available count reaches zero.

The final claim attempt must return `409 Conflict`.

The test will then retrieve the ticket availability and verify:

- `availableCount` is zero.
- `claimedCount` equals the ticket capacity.
- No additional claim has been created.
- The inventory count has not changed after the rejected request.

A partial sell-out scenario will also be tested. With four tickets remaining, a request for three tickets should succeed. A subsequent request for two tickets should fail with `409 Conflict`, leaving one ticket available.

## 9. Test data management

Dedicated events and ticket types will be provisioned through the management endpoints `POST /api/events` and `POST /api/events/{eventId}/ticket-types`. This avoids relying on existing demonstration records or consuming their shared inventory. Tests will use unique buyer identifiers and idempotency keys and will not depend on a particular execution order.

Tests involving limited inventory, retries and concurrent requests will use isolated test records so that one test does not affect another.


## 10. CI/CD and reporting

The automated test project will be containerised using Docker. The test container will execute the Maven test suite against the running API. The application and PostgreSQL database will be started separately within the CI environment.

A GitHub Actions workflow will:

1. Check out the test repository and the application source needed to run the API.
2. Start the PostgreSQL database.
3. Start the Frontline Tickets API with the appropriate database configuration.
4. Wait for the API to become ready.
5. Execute the Maven test suite.
6. Generate the Allure report.
7. Upload the test results and generated report as workflow artifacts.

The API and the automated test suite are maintained in separate repositories. The CI workflow must therefore obtain both, start the application against a PostgreSQL service, and run the tests against that running application. GitHub Actions cannot reach an application running on a developer's machine.

The workflow must fail when automated tests fail. This ensures that unsuccessful test execution is visible in the pipeline.

Allure reports will provide an overview of passed and failed tests, execution details and failure information. A sample report will be included in the submission repository.

## 11. Test deliverables

The final submission will contain:

- This API test plan.
- A Maven-based REST Assured project.
- Automated JUnit 5 test cases.
- CSV test data for parameterized tests where appropriate.
- A Postman collection covering the relevant API endpoints.
- OpenAPI response validation.
- Dockerfile for running the test suite.
- GitHub Actions workflow.
- Allure test results and a sample report.
- README explaining the project structure, test coverage, execution instructions and reporting approach.
- A record of any differences found between the OpenAPI specification and the running application.

## 12. Known contract and scope limitations

The current OpenAPI specification documents `200 OK` for claim retrieval and ticket availability but does not explicitly document their possible `404 Not Found` responses (TC-API-016, 017, 020, 021). These behaviours are asserted by the tests and recorded as documentation gaps.

The claim API exposes POST and GET operations but does not expose PUT or DELETE operations for claims. This differs from the assignment brief's reference to GET, POST, PUT and DELETE. Clarification is required on whether the instructor expects the additional event and ticket-type management endpoints to be included.

The current exception handler does not explicitly handle malformed JSON (TC-API-028). The response will be verified against the running application, and any difference from the documented ApiError structure will be recorded.

The tests will not invent endpoints or change the original application to make it conform to assumptions that are absent from the supplied contract.

## 13. Conclusion

This test plan focuses on the correctness, reliability and contract compliance of the Frontline Tickets claiming API. Particular attention is given to idempotency, concurrent retries and ticket availability because failures in these areas could result in duplicate claims or overselling.

Combining manual Postman exploration, automated REST Assured tests, OpenAPI validation, Docker and GitHub Actions will provide repeatable evidence that the API behaves as expected and that regressions can be detected during future changes.