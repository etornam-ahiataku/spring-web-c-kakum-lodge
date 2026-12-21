# Kakum Lodge: Cabins API

Starter repository for the **Spring Web Fundamentals** applied lab. Read the lab
brief alongside this repository; it explains the business, what you must deliver,
and how your work is assessed.

## What this is

The working, layered Spring Boot API (Spring Boot 4.1, JDK 21) that Kakum Lodge's front
desk uses today to list cabins and manage bookings: controller, service and repository
layers, request and response DTOs with validation, and a global error handler. It stores
data in memory.

## Running it

Needs JDK 21 and Maven.

```bash
mvn spring-boot:run      # starts the API on http://localhost:8080
mvn test                 # runs the existing tests
```

The API description is at `http://localhost:8080/swagger-ui.html`.

## The endpoints today

| Method | Path | What it does |
| --- | --- | --- |
| GET | `/api/cabins` | List the cabins |
| GET | `/api/cabins/{id}` | Fetch one cabin |
| POST | `/api/cabins` | Add a cabin |
| PUT | `/api/cabins/{id}` | Change a cabin |
| DELETE | `/api/cabins/{id}` | Remove a cabin |
| GET | `/api/bookings` | List bookings (optional `?cabinId=`) |
| GET | `/api/bookings/{id}` | Fetch one booking |
| POST | `/api/bookings` | Make a booking |
| PUT | `/api/bookings/{id}` | Change a booking |
| DELETE | `/api/bookings/{id}` | Cancel a booking |

## Added: guest booking (retry-safe) and booking history

| Method | Path | What it does |
| --- | --- | --- |
| GET | `/api/cabins/{cabinId}/bookings` | The cabin's bookings (guest and front desk). 200 / 404 |
| POST | `/api/cabins/{cabinId}/bookings` | A guest books a cabin. Requires an `Idempotency-Key` header; a retry with the same key returns the original booking and never creates a second one. 201 / 400 / 404 / 409 |
| GET | `/api/cabins/{cabinId}/availability?checkIn=&checkOut=&guests=` | *(improvement)* Can this stay be booked, which nights are taken, and the exact price, without booking anything |
| GET | `/api/bookings/{id}/history` | Every change to a booking (created, updated, cancelled), kept even after it is cancelled |

The ten endpoints above keep their paths, status codes and success bodies, and the 14 shipped
tests are unchanged and green. **One deliberate difference:** a 400 for unreadable JSON or a
non-numeric id used to return Spring's default error body. It now returns the API's shared
`ApiError` shape (`timestamp, status, error, message, fields`). The status is still 400, and
`ExistingEndpointsCharacterizationTest` pins that. See DESIGN.md §11.

Try a guest booking from PowerShell (send the same command twice with the same key to see the replay):

```powershell
$key = [guid]::NewGuid().ToString()
$body = '{"checkIn":"2027-01-08","checkOut":"2027-01-11","guests":3,"guestName":"Nana Asante","phone":"0277001122"}'
Invoke-WebRequest -Method Post -Uri http://localhost:8080/api/cabins/2/bookings `
  -Headers @{ "Idempotency-Key" = $key } -ContentType "application/json" -Body $body
```

## Documents

| File | What is in it |
| --- | --- |
| [DESIGN.md](DESIGN.md) | API design (resource model, URIs, verbs, status codes, behaviour on a repeated request), design rationale, request trace, and the test note (what is and is not covered) |
| [docs/openapi.json](docs/openapi.json) | Snapshot of the OpenAPI description. The live one is at `/v3/api-docs` and `/swagger-ui.html` |

The front desk depends on these endpoints, and the existing tests describe how they
behave today. Both must still hold when you are done.

## What to hand in

See the lab brief. You will talk through your work in a live review.
