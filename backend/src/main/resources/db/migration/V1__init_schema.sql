CREATE TABLE riders (
    id          VARCHAR(36)     NOT NULL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    email       VARCHAR(255) NOT NULL UNIQUE,
    region      VARCHAR(50)  NOT NULL,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE drivers (
    id          VARCHAR(36)     NOT NULL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    email       VARCHAR(255) NOT NULL UNIQUE,
    region      VARCHAR(50)  NOT NULL,
    tier        VARCHAR(20)  NOT NULL DEFAULT 'STANDARD',
    status      VARCHAR(20)  NOT NULL DEFAULT 'OFFLINE',
    latitude    DOUBLE       NULL,
    longitude   DOUBLE       NULL,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_drivers_region_status (region, status),
    INDEX idx_drivers_location (latitude, longitude)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE rides (
    id              VARCHAR(36)     NOT NULL PRIMARY KEY,
    rider_id        VARCHAR(36)     NOT NULL,
    pickup_lat      DOUBLE       NOT NULL,
    pickup_lng      DOUBLE       NOT NULL,
    dest_lat        DOUBLE       NOT NULL,
    dest_lng        DOUBLE       NOT NULL,
    tier            VARCHAR(20)  NOT NULL DEFAULT 'STANDARD',
    payment_method  VARCHAR(30)  NOT NULL,
    status          VARCHAR(30)  NOT NULL DEFAULT 'REQUESTED',
    surge_multiplier DOUBLE      NOT NULL DEFAULT 1.0,
    assigned_driver_id VARCHAR(36)  NULL,
    region          VARCHAR(50)  NOT NULL,
    scheduled_at    TIMESTAMP    NULL,
    idempotency_key VARCHAR(64)  NULL,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_rides_idempotency (idempotency_key),
    INDEX idx_rides_status (status),
    INDEX idx_rides_rider (rider_id),
    INDEX idx_rides_scheduled (scheduled_at, status),
    CONSTRAINT fk_rides_rider FOREIGN KEY (rider_id) REFERENCES riders(id),
    CONSTRAINT fk_rides_driver FOREIGN KEY (assigned_driver_id) REFERENCES drivers(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE trips (
    id              VARCHAR(36)     NOT NULL PRIMARY KEY,
    ride_id         VARCHAR(36)     NOT NULL UNIQUE,
    driver_id       VARCHAR(36)     NOT NULL,
    status          VARCHAR(30)  NOT NULL DEFAULT 'PENDING',
    started_at      TIMESTAMP    NULL,
    paused_at       TIMESTAMP    NULL,
    ended_at        TIMESTAMP    NULL,
    distance_km     DOUBLE       NULL,
    duration_min    DOUBLE       NULL,
    fare_amount     DECIMAL(10,2) NULL,
    surge_multiplier DOUBLE      NOT NULL DEFAULT 1.0,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_trips_status (status),
    INDEX idx_trips_driver (driver_id),
    CONSTRAINT fk_trips_ride FOREIGN KEY (ride_id) REFERENCES rides(id),
    CONSTRAINT fk_trips_driver FOREIGN KEY (driver_id) REFERENCES drivers(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE payments (
    id              VARCHAR(36)     NOT NULL PRIMARY KEY,
    trip_id         VARCHAR(36)     NOT NULL,
    amount          DECIMAL(10,2) NOT NULL,
    currency        VARCHAR(3)   NOT NULL DEFAULT 'USD',
    payment_method  VARCHAR(30)  NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    psp_reference   VARCHAR(100) NULL,
    idempotency_key VARCHAR(64)  NULL,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_payments_idempotency (idempotency_key),
    INDEX idx_payments_trip (trip_id),
    INDEX idx_payments_status (status),
    CONSTRAINT fk_payments_trip FOREIGN KEY (trip_id) REFERENCES trips(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE idempotency_records (
    id              VARCHAR(36)     NOT NULL PRIMARY KEY,
    idempotency_key VARCHAR(64)  NOT NULL,
    resource_type   VARCHAR(30)  NOT NULL,
    resource_id     VARCHAR(36)     NOT NULL,
    response_body   JSON         NOT NULL,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_idempotency_key (idempotency_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Seed demo data
INSERT INTO riders (id, name, email, region) VALUES
    ('11111111-1111-1111-1111-111111111111', 'Alice Rider', 'alice@quickride.com', 'us-east-1');

INSERT INTO drivers (id, name, email, region, tier, status, latitude, longitude) VALUES
    ('22222222-2222-2222-2222-222222222222', 'Bob Driver', 'bob@quickride.com', 'us-east-1', 'STANDARD', 'AVAILABLE', 40.7128, -74.0060),
    ('33333333-3333-3333-3333-333333333333', 'Carol Driver', 'carol@quickride.com', 'us-east-1', 'PREMIUM', 'AVAILABLE', 40.7200, -74.0100),
    ('44444444-4444-4444-4444-444444444444', 'Dave Driver', 'dave@quickride.com', 'us-east-1', 'STANDARD', 'AVAILABLE', 40.7050, -74.0020);
