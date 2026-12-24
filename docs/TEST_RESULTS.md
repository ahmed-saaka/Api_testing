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
- **Test:** `ClaimCreationApiTest.blankIdempotencyKey`. Status against the current API to be confirmed by running the suite.

## 3. Undocumented `404` responses

- **Endpoints:** `GET /api/events/{eventId}/claims/{claimId}`, `GET /api/events/{eventId}/ticket-types/{ticketTypeId}/availability`
- **Behaviour:** unknown events, ticket types and claims return `404 Not Found` with an `ApiError` body.
- **Contract:** the OpenAPI specification documents only `200`.
- **Tests:** `ClaimRetrievalApiTest` and `TicketAvailabilityApiTest` unknown-resource tests.

## 4. Malformed JSON response body (TC-API-028)

- **Behaviour:** malformed JSON returns `400`. The response body has not been checked against `ApiError`, because the exception handler does not explicitly handle this case. The status-only check is in `ClaimCreationApiTest.malformedJson`. Record the body shape here once confirmed by running the suite.
