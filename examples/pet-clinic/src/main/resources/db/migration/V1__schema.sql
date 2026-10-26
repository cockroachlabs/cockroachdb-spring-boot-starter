-- The petclinic database is created multi-region by docker/init-cluster.sh:
--   PRIMARY REGION "us-east1" REGIONS "us-west1", "europe-west1"
--
-- Every table has a UUID primary key. Random UUIDs spread writes across ranges
-- instead of piling them onto the last range the way sequential ids do.
--
-- Locality strategy
--   GLOBAL            read-mostly data every clinic needs: clinics, lookup
--                     tables, and authentication. Consistent, low-latency
--                     reads in every region; writes pay a cross-region cost.
--   REGIONAL BY ROW   data owned by one clinic. Each row is homed in its
--                     clinic's region via crdb_region, so that clinic reads
--                     and writes it locally.

-- ---------------------------------------------------------------------------
-- GLOBAL reference data
-- ---------------------------------------------------------------------------

CREATE TABLE clinics (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code         STRING NOT NULL UNIQUE,         -- nyc | sfo | lon
    name         STRING NOT NULL,
    city         STRING NOT NULL,
    region       crdb_internal_region NOT NULL,  -- where this clinic's rows live
    time_zone    STRING NOT NULL,
    opens_at     TIME NOT NULL,
    closes_at    TIME NOT NULL,
    slot_minutes INT NOT NULL DEFAULT 30
) LOCALITY GLOBAL;

CREATE TABLE specialties (
    id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name STRING NOT NULL UNIQUE
) LOCALITY GLOBAL;

CREATE TABLE pet_types (
    id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name STRING NOT NULL UNIQUE
) LOCALITY GLOBAL;

-- ---------------------------------------------------------------------------
-- GLOBAL authentication. Column names match Spring Security's
-- JdbcUserDetailsManager defaults, which look users up by username.
-- A receptionist in London logs in as fast as one in New York.
-- ---------------------------------------------------------------------------

CREATE TABLE users (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    username    STRING NOT NULL UNIQUE,
    password    STRING NOT NULL,
    enabled     BOOL NOT NULL DEFAULT true,
    home_clinic UUID NOT NULL REFERENCES clinics (id)
) LOCALITY GLOBAL;

CREATE TABLE authorities (
    id        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    username  STRING NOT NULL REFERENCES users (username) ON DELETE CASCADE,
    authority STRING NOT NULL,
    UNIQUE (username, authority)
) LOCALITY GLOBAL;

-- ---------------------------------------------------------------------------
-- REGIONAL BY ROW clinic data
-- ---------------------------------------------------------------------------

CREATE TABLE vets (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    clinic_id   UUID NOT NULL REFERENCES clinics (id),
    first_name  STRING NOT NULL,
    last_name   STRING NOT NULL,
    crdb_region crdb_internal_region NOT NULL,
    INDEX vets_by_clinic (clinic_id)
) LOCALITY REGIONAL BY ROW;

CREATE TABLE vet_specialties (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vet_id       UUID NOT NULL REFERENCES vets (id) ON DELETE CASCADE,
    specialty_id UUID NOT NULL REFERENCES specialties (id),
    crdb_region  crdb_internal_region NOT NULL,
    UNIQUE (crdb_region, vet_id, specialty_id)
) LOCALITY REGIONAL BY ROW;

CREATE TABLE owners (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    clinic_id   UUID NOT NULL REFERENCES clinics (id),
    first_name  STRING NOT NULL,
    last_name   STRING NOT NULL,
    address     STRING NOT NULL,
    city        STRING NOT NULL,
    telephone   STRING NOT NULL,
    crdb_region crdb_internal_region NOT NULL,
    INDEX owners_by_last_name (last_name)
) LOCALITY REGIONAL BY ROW;

CREATE TABLE pets (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id    UUID NOT NULL REFERENCES owners (id) ON DELETE CASCADE,
    name        STRING NOT NULL,
    birth_date  DATE NOT NULL,
    type_id     UUID NOT NULL REFERENCES pet_types (id),
    crdb_region crdb_internal_region NOT NULL,
    INDEX pets_by_owner (owner_id)
) LOCALITY REGIONAL BY ROW;

-- An appointment is homed in the region of the clinic it is booked at.
-- The uniqueness constraint includes crdb_region, so the no-double-booking
-- check runs inside one region instead of fanning out to all three. That is
-- safe because a vet only ever works at one clinic.
CREATE TABLE appointments (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    clinic_id   UUID NOT NULL REFERENCES clinics (id),
    vet_id      UUID NOT NULL REFERENCES vets (id),
    pet_id      UUID NOT NULL REFERENCES pets (id) ON DELETE CASCADE,
    starts_at   TIMESTAMPTZ NOT NULL,
    description STRING NOT NULL,
    booked_by   STRING NOT NULL,
    booked_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    crdb_region crdb_internal_region NOT NULL,
    UNIQUE INDEX one_booking_per_vet_slot (crdb_region, vet_id, starts_at),
    INDEX appointments_by_clinic_time (clinic_id, starts_at),
    INDEX appointments_by_pet (pet_id)
) LOCALITY REGIONAL BY ROW;
