# Test findings

Findings are differences between the Frontline Tickets API and its OpenAPI contract, or behaviours that the test plan treats as defects. The API source was not modified.

## 1. `createdAt` is not a valid `date-time`

- **Endpoint:** `POST /api/events/{eventId}/claims`, `GET /api/events/{eventId}/claims/{claimId}`
- **Contract:** `createdAt` is `format: date-time`, which requires an RFC 3339 timestamp with a timezone offset.
- **Behaviour:** the API serialises a `LocalDateTime` with no offset, for example `2026-12-22T15:33:00`.
- **Tests:** `ClaimCreationApiTest.ticketClaim`, `ClaimRetrievalApiTest.getTicketClaim`. Both assert that OpenAPI validation fails with `validation.response.body.schema.format.date-time`.

## 2. Blank Idempotency-Key is accepted (TC-API-012)

- **Endpoint:** `POST /api/events/{eventId}/claims`
- **Expected:** `400 Bad Request`. Accepting a blank key lets unrelated requests share a key.
- **Contract:** the OpenAPI specification permits an empty string, so this is a business requirement rather than a contract requirement.
- **Test:** `ClaimCreationApiTest.blankIdempotencyKey`. The test confirms that the current API accepts the blank key instead of returning the expected `400 Bad Request`.

## 3. Undocumented `404` responses

- **Endpoints:** `GET /api/events/{eventId}/claims/{claimId}`, `GET /api/events/{eventId}/ticket-types/{ticketTypeId}/availability`
- **Behaviour:** unknown events, ticket types and claims return `404 Not Found` with an `ApiError` body.
- **Contract:** the OpenAPI specification documents only `200`.
- **Tests:** `ClaimRetrievalApiTest` and `TicketAvailabilityApiTest` unknown-resource tests.

## 4. Malformed JSON response body (TC-API-028)

- **Endpoint:** `POST /api/events/{eventId}/claims`
- **Behaviour:** malformed JSON returns `400 Bad Request`.
- **Response body:** contains `timestamp`, `status`, `error` and `path`, rather than the standard `ApiError` structure.
- **Test:** `ClaimCreationApiTest.malformedJson` verifies the status and response fields.

## 5. Test execution results

- **Local execution:** 30 tests, 0 failures, 0 errors and 0 skipped.
- **GitHub Actions:** Workflow completed successfully.
- **Allure report:** Generated report downloaded from the successful workflow and saved under `reports/allure-report/`.
- **API source:** No changes were made to the API under test.