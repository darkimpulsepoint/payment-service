# payment-service

Payments of orders. Stores them in MongoDB and tells order-service the result through Kafka.

## Endpoints

All endpoints require `Authorization: Bearer <access token>` issued by auth-service.

| Method | Path                                   | Who                | Description                                                    |
|--------|----------------------------------------|--------------------|----------------------------------------------------------------|
| POST   | `/api/payments`                        | USER, ADMIN        | create payment `{orderId, paymentAmount}`, `202` and `PENDING` |
| GET    | `/api/payments/{id}`                   | owner, ADMIN       | one payment                                                    |
| GET    | `/api/payments`                        | USER (own), ADMIN  | page; filters `orderId`, `status`, `userId` (only for ADMIN)   |
| GET    | `/api/payments/users/{userId}/summary` | owner, ADMIN       | sum of successful payments, `from` and `to`                    |
| GET    | `/api/payments/summary`                | ADMIN              | the same for all users                                         |

`from` (inclusive) and `to` (exclusive) are ISO instants: `?from=2026-12-01T00:00:00Z&to=2027-01-01T00:00:00Z`.

The user id of a payment is always taken from the token. The technical admin of auth-service has no user id,
so it gets `403` on creation. An order has at most one pending or successful payment, a second one gets `409`;
after a failed payment the user can try again.

## How a payment is processed

1. `POST` saves the payment as `PENDING` and answers at once.
2. In the background the service asks the random number API: an even number means `SUCCESS`, an odd one `FAILED`.
3. The event `CREATE_PAYMENT` with the status goes to the topic `create-payment`, the key is the order id.
4. `event_sent` of the document becomes `true`.

If the API or Kafka is unavailable or the service restarts, the payment stays unfinished and `PaymentRecoveryJob`
processes it again every 30 seconds. The event can therefore be delivered twice, the consumer must handle that.

## Database

The collection `payments`: `_id`, `order_id`, `user_id`, `status`, `timestamp`, `payment_amount`, `event_sent`.
Liquibase (`liquibase-mongodb`) creates it with a schema validator and indexes on startup.

## Security

OAuth2 Resource Server. Tokens are verified locally with the public key from the JWKS endpoint of auth-service
(`JWT_JWK_SET_URI`), the key is cached.

## Health probes

`/actuator/health/liveness` and `/actuator/health/readiness` (Spring Boot Actuator) are public, no token is needed. Readiness also checks MongoDB (`mongo`). Kubernetes uses them as liveness and readiness probes, the manifests are in the `k8s` repository.

## Run

```bash
docker compose up --build   # the service, MongoDB and Kafka
```

The whole system starts from the compose file of `api-gateway`. For a local run start only `mongo` and `kafka`
from compose, copy `.env.example` to `.env` and run `./mvnw spring-boot:run`.

## Tests

`./mvnw verify`, Docker is required: integration tests use Testcontainers (MongoDB, Kafka) and WireMock
(random number API, JWKS).
