# PetClinic Global — a multi-region Spring PetClinic on CockroachDB

Spring's classic [PetClinic](https://github.com/spring-projects/spring-petclinic), rebuilt on Spring Boot 4.1
(Java 17+) and the [CockroachDB Spring Boot Starter](https://github.com/cockroachlabs/cockroachdb-spring-boot-starter)
as a **global** app: three clinics on three continents sharing one CockroachDB cluster.

| Clinic | City | CockroachDB region | App instance |
|---|---|---|---|
| PetClinic Manhattan | New York | `us-east1` | http://localhost:8081 |
| PetClinic Mission | San Francisco | `us-west1` | http://localhost:8082 |
| PetClinic Shoreditch | London | `europe-west1` | http://localhost:8083 |

## The multi-region design

| Data | Locality | Why |
|---|---|---|
| `clinics`, `pet_types`, `specialties` | `GLOBAL` | Read everywhere, almost never written. |
| `users`, `authorities` (login) | `GLOBAL` | A receptionist in London authenticates with a local, consistent read. |
| `owners`, `pets`, `vets`, `appointments` | `REGIONAL BY ROW` | Each row lives in its clinic's region (`crdb_region`), so the clinic reads and writes it locally. |

Every table uses a UUID primary key: random keys spread writes across ranges instead of hammering the last one.

**Checking available hours is a follower read.** `AvailabilityService` is annotated with the starter's
`@FollowerRead`, which runs it `AS OF SYSTEM TIME follower_read_timestamp()` (about 4.8s in the past).
Every region holds a replica of every clinic's appointments, so browsing San Francisco's calendar from
London is answered by a London replica. The page shows how stale the data is.

**Booking an appointment MUST talk to the leaseholder.** `BookingService.book` is annotated with
`@CockroachDB`: a fresh `SERIALIZABLE` read-write transaction (no `AS OF SYSTEM TIME`) that locks and
re-checks the slot, then inserts. That work is served by the leaseholder in the clinic's home region, and
40001 serialization conflicts are retried automatically. A unique index on
`(crdb_region, vet_id, starts_at)` makes double booking impossible. Including `crdb_region` keeps the
uniqueness check inside one region. After booking, the owner page shows where the leaseholder
that decided it lives.

**Owner search is a follower read too.** Searching by last name spans every clinic, so a current-time read
would reach the leaseholders in all three regions; `OwnerService.findByLastName` uses `@FollowerRead` so local
replicas answer. The owner page itself stays a current-time read, so a booking or edit shows up immediately.

**Moving an owner between clinics** updates `crdb_region` on the owner and their pets, which physically
re-homes those rows to the new region.

You can see the difference from a London node:

```sql
-- follower read: only the local region is touched
EXPLAIN ANALYZE SELECT * FROM appointments AS OF SYSTEM TIME follower_read_timestamp()
  WHERE crdb_region = 'us-west1' AND clinic_id = 'd0000000-0000-4000-8000-000000000002';
--   regions: europe-west1

-- current-time read: goes to the us-west1 leaseholder
EXPLAIN ANALYZE SELECT * FROM appointments
  WHERE crdb_region = 'us-west1' AND clinic_id = 'd0000000-0000-4000-8000-000000000002';
--   regions: europe-west1, us-west1
```

## Running it

Requirements: Java 17 or newer (CI tests 17, 21 and 25), and Docker or Podman. With Podman, give the VM at least 6 GiB of memory
(`podman machine set --memory 8192`); nine nodes do not fit in the 2 GiB default.

```bash
./cluster.sh up
```

This starts nine CockroachDB nodes (three per region, one per zone), an HAProxy load balancer, and
creates the multi-region `petclinic` database. `cluster.sh` uses `docker compose` or `podman compose`
when available and falls back to plain `podman`/`docker run` otherwise, so no compose provider is needed.

Then start one app instance per region, each in its own terminal:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=nyc
```

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=sfo
```

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=lon
```

Each profile connects straight to a gateway node in its own region. Sign in as `nyc`, `sfo` or `lon`
(password `petclinic`).

| Endpoint | URL |
|---|---|
| DB Console | http://localhost:8091 |
| HAProxy (all nodes) | `postgresql://root@localhost:26256/petclinic?sslmode=disable` |
| HAProxy stats | http://localhost:8404/stats |
| Region gateways | NYC `:26257`, SF `:26260`, London `:26263` |

Other cluster commands: `./cluster.sh status`, `./cluster.sh sql lon`, `./cluster.sh logs roach-sfo-2`,
`./cluster.sh down` (keeps data), `./cluster.sh destroy` (deletes data).

The local cluster has no simulated WAN latency, so cross-region hops cost microseconds rather than the
70–150 ms they would in production. `EXPLAIN ANALYZE` (above) still shows which regions each read touches.

## A demo script

1. Sign in to the **London** instance (:8083) as `lon`.
2. Find owner *Coleman* (a San Francisco client) and choose **Book appointment** for Max.
3. The availability grid is a follower read: served from `europe-west1`, a few seconds stale.
4. Book a slot. The receipt shows the row homed in `us-west1` and the `us-west1` leaseholder that
   decided it, even though your gateway is in London.
5. Open the same pet's booking page on the **New York** instance (:8081) and try the same slot within
   a few seconds. The follower read may still show it free, but the leaseholder rejects the booking.

## Tests

```bash
./mvnw test
```

The integration tests run against the local cluster as the London instance and skip themselves when the
cluster is down. They cover follower-read staleness, eight receptionists racing for one slot (exactly one
wins), and a booked slot disappearing from availability once the follower-read window passes.

Code is formatted with [spring-javaformat](https://github.com/spring-io/spring-javaformat), the same as
spring-petclinic. The build fails on unformatted code; fix it with `./mvnw spring-javaformat:apply`.

## Notes and workarounds

- **Flyway on CockroachDB v26.** Flyway reads `crdb_internal` to detect the server version, and v26
  restricts that by default. Only Flyway's connection sets `allow_unsafe_internals`; see `application.yaml`.
- **40001 retries under JPA.** Hibernate reports serialization failures as `JpaSystemException`, which
  the starter's retry loop does not recognize. `SqlStateTranslationConfig` translates by SQLSTATE so
  they become retryable `TransientDataAccessException`s.
- **Don't set a starter region.** The starter's region support issues `SET crdb_region = ...`, which
  CockroachDB rejects (`crdb_region` is a column, not a session variable). This app sets each row's
  `crdb_region` explicitly from its clinic and never sets `cockroachdb.region.default`, `RegionContext`,
  or the `X-CockroachDB-Region` header.
- **Never call a `@FollowerRead` method inside another transaction.** In starter 0.1.2 it joins the
  caller's transaction and issues `SET TRANSACTION AS OF SYSTEM TIME` there, which silently makes the
  caller's transaction historical and read-only (its next write fails with
  `cannot execute UPDATE in a read-only transaction`). Here every follower read is called straight from a
  controller, outside any transaction.
- `@GlobalTable` is a documentation-only marker today; the `LOCALITY` clauses in the Flyway scripts do
  the real work.
