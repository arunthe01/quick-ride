ALTER TABLE drivers
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE rides
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN offer_expires_at TIMESTAMP NULL,
    ADD COLUMN match_attempts INT NOT NULL DEFAULT 0,
    ADD INDEX idx_rides_assigned_offer (status, offer_expires_at);
