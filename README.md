# Kakum Lodge: Cabins API

The layered Spring Boot API (Spring Boot 4.1, JDK 21) that Kakum Lodge uses to manage cabins and
bookings, extended for the **Spring Web Fundamentals** applied lab with a **retry-safe way for guests
to book a cabin**.

**The problem it solves:** a guest's app books over an unreliable connection and retries when it
hears nothing back. Before this work a retry could create a second booking, and a clash with an
existing booking was not reported clearly. Now:

* a repeated request **never** creates a second booking (an `Idempotency-Key` header makes retries safe);
* a stay that overlaps an existing booking is **refused clearly** with `409 Conflict`;
* every change to a booking is kept in an **append-only history**, so a disputed stay can be reconstructed;
* the **front desk's ten existing endpoints keep working as before**;
* pricing sits behind one interface, so the coming **seasonal pricing** is an addition, not a redesign.

The design, its reasoning and the test note are in **[DESIGN.md](DESIGN.md)**.

## Running it

Needs JDK 21 and Maven.

```powershell
mvn spring-boot:run
```

The API starts on `http://localhost:8080`. Swagger UI is at `http://localhost:8080/swagger-ui.html`
and the OpenAPI description at `http://localhost:8080/v3/api-docs`.

```powershell
mvn test
```

Runs all **82 tests**, including the 14 that shipped with the starter (unchanged).

Data is held **in memory** and seeded on start-up, as in the starter:

| Cabin | Id | Sleeps | Nightly rate |
| --- | --- | --- | --- |
| Canopy | 1 | 2 | 650.00 |
| Riverside | 2 | 4 | 900.00 |
| Forest Family | 3 | 6 | 1200.00 |

Two bookings are seeded (ids 1 and 2), so the first new booking gets id 3.

## Endpoints

### Front desk (existing, unchanged)

| Method | Path | What it does | Status codes |
| --- | --- | --- | --- |
| GET | `/api/cabins` | List the cabins | 200 |
| GET | `/api/cabins/{id}` | Fetch one cabin | 200, 400, 404 |
| POST | `/api/cabins` | Add a cabin | 201 + `Location`, 400 |
| PUT | `/api/cabins/{id}` | Change a cabin | 200, 400, 404 |
| DELETE | `/api/cabins/{id}` | Remove a cabin | 204, 400, 404 |
| GET | `/api/bookings` | List bookings (optional `?cabinId=`) | 200, 400 |
| GET | `/api/bookings/{id}` | Fetch one booking | 200, 400, 404 |
| POST | `/api/bookings` | Make a booking | 201 + `Location`, 400, 404 |
| PUT | `/api/bookings/{id}` | Change a booking | 200, 400, 404 |
| DELETE | `/api/bookings/{id}` | Cancel a booking (its history is kept) | 204, 400, 404 |

### Guest booking and history (new)

| Method | Path | What it does | Status codes |
| --- | --- | --- | --- |
| POST | `/api/cabins/{cabinId}/bookings` | A guest books a cabin. Requires `Idempotency-Key`; safe to retry | 201 + `Location`, 400, 404, 409 |
| GET | `/api/cabins/{cabinId}/bookings` | The cabin's bookings, guest and front desk | 200, 400, 404 |
| GET | `/api/bookings/{id}/history` | Every change to a booking, oldest first, kept after cancellation | 200, 400, 404 |
| GET | `/api/cabins/{cabinId}/availability?checkIn=&checkOut=&guests=` | **Improvement:** can this stay be booked, which nights are taken, and the exact price. Books nothing | 200, 400, 404 |

A guest booking lives at the same place as any other booking: its `Location` is
`/api/bookings/{id}`, so the front desk's endpoints work on it straight away.

## Booking a cabin safely (retries)

The app creates **one** `Idempotency-Key` (a UUID) when the guest taps "Book", and sends **the same
key on every retry** of that attempt.

| What arrives | Response | Bookings created |
| --- | --- | --- |
| First request with key `K` | `201`, `Idempotent-Replayed: false` | 1 |
| Same key `K`, same body (a retry) | The **same** `201`, same `id` and `Location`, `Idempotent-Replayed: true` | still 1 |
| Same key `K`, different body | `409`: key already used for a different request | still 1 |
| New key, but the same cabin and dates | `409`: those nights are already booked | still 1 |
| No `Idempotency-Key` header | `400`, with `fields["Idempotency-Key"]` | 0 |

Dates are a half-open range: a guest stays the nights from `checkIn` up to, but not including,
`checkOut`. A stay ending on the 11th and another starting on the 11th do not clash.

Try it from PowerShell. Run the last two lines twice: the second call returns the same booking with
`Idempotent-Replayed: true`.

```powershell
$key  = [guid]::NewGuid().ToString()
$body = '{"checkIn":"2027-01-08","checkOut":"2027-01-11","guests":3,"guestName":"Nana Asante","phone":"0277001122"}'
$r = Invoke-WebRequest -UseBasicParsing -Method Post -Uri http://localhost:8080/api/cabins/2/bookings `
       -Headers @{ "Idempotency-Key" = $key } -ContentType "application/json" -Body $body
"$($r.StatusCode) replayed=$($r.Headers['Idempotent-Replayed'])"; $r.Content
```

Check availability and the price first, without booking anything:

```powershell
Invoke-RestMethod "http://localhost:8080/api/cabins/2/availability?checkIn=2027-01-08&checkOut=2027-01-11&guests=3"
```

## Errors

Every error, old and new, uses one shape:

```json
{ "timestamp": "2026-12-17T12:00:00Z", "status": 400, "error": "Bad Request",
  "message": "Invalid request",
  "fields": { "checkOut": "must be after checkIn", "guests": "must be greater than or equal to 1" } }
```

| Status | Meaning |
| --- | --- |
| **400** | The request itself is wrong: invalid or unreadable body, missing or malformed `Idempotency-Key`, more guests than the cabin sleeps. `fields` names the problem |
| **404** | The cabin or booking in the URI does not exist |
| **409** | The request is valid but clashes with current state: the nights are already booked, or the key was used for a different request |

## What changed for the existing endpoints

Their paths, verbs, status codes and success responses are unchanged, and the 14 shipped tests are
unchanged and pass. **One deliberate difference:** a `400` for unreadable JSON or a non-numeric id
used to return Spring's default error body. It now returns the shared error shape above, so clients
parse one format everywhere. The status is still `400`, pinned by
`ExistingEndpointsCharacterizationTest`. Front-desk changes to bookings are now also recorded in the
booking history, without any change to their responses. See DESIGN.md §11.

## Project structure

`src/main/java/com/kakum/lodge/`

| Package | Role |
| --- | --- |
| `controller` | HTTP only: read the request, call a service, shape the response |
| `service` | All business rules: retry safety, capacity, overlap detection, pricing, history |
| `repository` | In-memory stores: cabins, bookings, booking history (append-only), idempotency records |
| `pricing` | `PricingPolicy` and today's `FlatRatePricing`; seasonal pricing plugs in here |
| `dto` | Request and response objects with Bean Validation. Entities never leave the service layer |
| `model` | Domain objects: `Cabin`, `Booking`, `BookingEvent`, `IdempotencyRecord` |
| `validation` | `@ValidStayDates`: check-out must be after check-in, reported on the `checkOut` field |
| `web` | The single global error handler and the `ApiError` shape |
| `exception` | `BadRequestException` (400), `NotFoundException` (404), `ConflictException` (409) |
| `config` | The injectable `Clock` and the OpenAPI description |

## Tests

`mvn test` runs 82 tests: the shipped contract tests; characterization tests for the existing
endpoints; the guest booking happy path, every error path and **retry safety** (a repeated request
returns the same booking and creates no duplicate, including 16 simultaneous retries); history;
availability; an OpenAPI contract test that keeps the description honest; and a test showing that
seasonal pricing needs only a new `PricingPolicy`. The full table, and an honest list of what is
**not** covered, are in DESIGN.md under "Tests and what they do not cover".

## Known limitations

* **In-memory storage:** a restart loses bookings, history and idempotency keys. In production the
  keys must be stored in the same database transaction as the booking.
* **One server:** concurrent requests are serialised with one lock. Several instances would need a
  unique constraint on the key and a transactional overlap check in the database.
* **Idempotency keys never expire** (production would keep them for a set period).
* **No authentication:** booking lists and history include guests' phone numbers.
* The front desk endpoints are unchanged by design, so they still allow overlapping bookings.

## Documents

| File | What is in it |
| --- | --- |
| [DESIGN.md](DESIGN.md) | The API design (resource model, URIs, verbs, status codes, behaviour on a repeated request), design rationale (retry safety, status codes, seasonal pricing, rename impact), request trace for the live review, the improvement, and the test note |
| [docs/openapi.json](docs/openapi.json) | Snapshot of the OpenAPI description, matching the live spec at `/v3/api-docs` |
