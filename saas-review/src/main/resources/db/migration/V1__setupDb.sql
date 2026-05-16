-- ============================================================
-- Enable UUID generation
-- ============================================================
CREATE EXTENSION IF NOT EXISTS "pgcrypto";


-- ============================================================
-- ENUMS
-- ============================================================
CREATE TYPE transaction_status AS ENUM (
    'requested',
    'initiated',
    'completed',
    'failed'
);

CREATE TYPE outbox_status AS ENUM (
    'pending',
    'processing',
    'sent',
    'failed'
);


-- ============================================================
-- USERS
-- ============================================================
CREATE TABLE users (
                       id            UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
                       email         VARCHAR(255) NOT NULL UNIQUE,
                       phone         VARCHAR(20)  NOT NULL UNIQUE,
                       password_hash VARCHAR(255) NOT NULL,
                       created_at    TIMESTAMP    NOT NULL DEFAULT now()
);


-- ============================================================
-- BUSINESS TYPES
-- ============================================================
CREATE TABLE business_types (
                                id   UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
                                name VARCHAR(100) NOT NULL UNIQUE
);


-- Seed common types
INSERT INTO business_types (name) VALUES
                                      ('restaurant'),
                                      ('salon'),
                                      ('cafe'),
                                      ('gym'),
                                      ('retail');


-- ============================================================
-- BUSINESSES
-- ============================================================
CREATE TABLE businesses (
                            id                   UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
                            owner_id             UUID         NOT NULL REFERENCES users(id),
                            name                 VARCHAR(255) NOT NULL,
                            description          TEXT,
                            business_type_id     UUID         NOT NULL REFERENCES business_types(id),
                            city                 VARCHAR(100) NOT NULL,
                            location             VARCHAR(500),
                            version              INT          NOT NULL DEFAULT 1,
                            current_version_since TIMESTAMP   NOT NULL DEFAULT now(),
                            last_reset_at        TIMESTAMP,
                            reset_count          INT          NOT NULL DEFAULT 0,
                            created_at           TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE INDEX idx_businesses_owner ON businesses(owner_id);
CREATE INDEX idx_businesses_type_city ON businesses(business_type_id, city);


-- ============================================================
-- BUSINESS ATTRIBUTES
-- ============================================================
CREATE TABLE business_attributes (
                                  id               UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
                                  business_type_id UUID         NOT NULL REFERENCES business_types(id),
                                  attribute_name      VARCHAR(100) NOT NULL,
                                  created_at       TIMESTAMP    NOT NULL DEFAULT now(),
                                  UNIQUE (business_type_id, attribute_name)
);

-- Seed attributes per type
INSERT INTO business_attributes (business_type_id, attribute_name)
SELECT id, unnest(ARRAY['food_quality', 'service', 'ambience', 'value_for_money'])
FROM business_types WHERE name = 'restaurant';

INSERT INTO business_attributes (business_type_id, attribute_name)
SELECT id, unnest(ARRAY['cleanliness', 'staff_behavior', 'service_quality', 'punctuality'])
FROM business_types WHERE name = 'salon';

INSERT INTO business_attributes (business_type_id, attribute_name)
SELECT id, unnest(ARRAY['coffee_quality', 'ambience', 'service', 'value_for_money'])
FROM business_types WHERE name = 'cafe';

INSERT INTO business_attributes (business_type_id, attribute_name)
SELECT id, unnest(ARRAY['equipment', 'cleanliness', 'staff', 'value_for_money'])
FROM business_types WHERE name = 'gym';

INSERT INTO business_attributes (business_type_id, attribute_name)
SELECT id, unnest(ARRAY['product_quality', 'staff_behavior', 'value_for_money'])
FROM business_types WHERE name = 'retail';


-- ============================================================
-- TRANSACTIONS
-- ============================================================
CREATE TABLE transactions (
                              id                      UUID               PRIMARY KEY DEFAULT gen_random_uuid(),
                              business_id             UUID               NOT NULL REFERENCES businesses(id),
                              business_version        INT                NOT NULL,
                              user_id                 UUID               REFERENCES users(id),     -- nullable until customer scans
                              amount                  DECIMAL(10, 2)     NOT NULL,
                              status                  transaction_status NOT NULL DEFAULT 'requested',
                              gateway_order_id        VARCHAR(255),
                              gateway_payment_id      VARCHAR(255),
                              expires_at              TIMESTAMP          NOT NULL,                  -- requested + 15 min
                              completed_at            TIMESTAMP,                                    -- set on webhook confirmation
                              review_unlock_expires_at TIMESTAMP,                                   -- completed_at + 30 days
                              created_at              TIMESTAMP          NOT NULL DEFAULT now()
);

CREATE INDEX idx_transactions_business ON transactions(business_id);
CREATE INDEX idx_transactions_user ON transactions(user_id);
CREATE INDEX idx_transactions_status_expires ON transactions(status, expires_at);


-- ============================================================
-- REVIEWS
-- ============================================================
CREATE TABLE reviews (
                         id               UUID      PRIMARY KEY DEFAULT gen_random_uuid(),
                         transaction_id   UUID      NOT NULL UNIQUE REFERENCES transactions(id),
                         user_id          UUID      NOT NULL REFERENCES users(id),
                         business_id      UUID      NOT NULL REFERENCES businesses(id),
                         business_version INT       NOT NULL,
                         rating           SMALLINT  NOT NULL CHECK (rating BETWEEN 1 AND 5),
                         comment          TEXT,
                         created_at       TIMESTAMP NOT NULL DEFAULT now(),
                         updated_at       TIMESTAMP
);

CREATE INDEX idx_reviews_business_version ON reviews(business_id, business_version);
CREATE INDEX idx_reviews_business_version_date ON reviews(business_id, business_version, created_at);
CREATE INDEX idx_reviews_user ON reviews(user_id);
CREATE INDEX idx_reviews_created_at ON reviews(created_at);    -- archival job


-- ============================================================
-- REVIEW ATTRIBUTE RATINGS
-- ============================================================
CREATE TABLE review_attribute_ratings (
                                       id        UUID     PRIMARY KEY DEFAULT gen_random_uuid(),
                                       review_id UUID     NOT NULL REFERENCES reviews(id) ON DELETE CASCADE,
                                       attribute_id UUID     NOT NULL REFERENCES business_attributes(id),
                                       rating    SMALLINT NOT NULL CHECK (rating BETWEEN 1 AND 5),
                                       UNIQUE (review_id, attribute_id)
);

CREATE INDEX idx_review_attribute_ratings_review ON review_attribute_ratings(review_id);


-- ============================================================
-- RATING AGGREGATES — USER LEVEL
-- Stores per-user per-business weighted sum and weight total.
-- Used to cap a single user's influence on the overall rating.
-- Protected by SELECT FOR UPDATE on write.
-- ============================================================
CREATE TABLE user_business_rating_aggregates (
                                                 id               UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
                                                 user_id          UUID          NOT NULL REFERENCES users(id),
                                                 business_id      UUID          NOT NULL REFERENCES businesses(id),
                                                 business_version INT           NOT NULL,
                                                 weighted_sum     DECIMAL(12,6) NOT NULL DEFAULT 0,
                                                 weight_total     DECIMAL(12,6) NOT NULL DEFAULT 0,
                                                 review_count     INT           NOT NULL DEFAULT 0,
                                                 last_updated_at  TIMESTAMP     NOT NULL DEFAULT now(),
                                                 UNIQUE (user_id, business_id, business_version)
);

CREATE INDEX idx_ubra_business_version ON user_business_rating_aggregates(business_id, business_version);


-- ============================================================
-- RATING AGGREGATES — BUSINESS LEVEL
-- Derived from per-user aggregates. Recomputed inside the same
-- @Transactional block as the user-level update.
-- Protected by SELECT FOR UPDATE on write.
-- ============================================================
CREATE TABLE business_rating_aggregates (
                                            id               UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
                                            business_id      UUID          NOT NULL REFERENCES businesses(id),
                                            business_version INT           NOT NULL,
                                            weighted_sum     DECIMAL(12,6) NOT NULL DEFAULT 0,
                                            weight_total     DECIMAL(12,6) NOT NULL DEFAULT 0,
                                            review_count     INT           NOT NULL DEFAULT 0,
                                            last_updated_at  TIMESTAMP     NOT NULL DEFAULT now(),
                                            UNIQUE (business_id, business_version)
);


-- ============================================================
-- OUTBOX
-- At-least-once delivery for Firebase push notifications.
-- Processed by Spring @Scheduled every 30 seconds.
-- ============================================================
CREATE TABLE outbox (
                        id                UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
                        transaction_id    UUID         NOT NULL REFERENCES transactions(id),
                        event_type        VARCHAR(50)  NOT NULL,          -- e.g. PAYMENT_COMPLETED
                        payload           JSONB        NOT NULL,           -- contains user_id, transaction_id etc.
                        status            outbox_status NOT NULL DEFAULT 'pending',
                        retry_count       INT          NOT NULL DEFAULT 0,
                        last_attempted_at TIMESTAMP,
                        created_at        TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE INDEX idx_outbox_status_created ON outbox(status, created_at);


-- ============================================================
-- ENVERS REVISION TABLE
-- ============================================================
CREATE SEQUENCE revinfo_seq
    START WITH 1
    INCREMENT BY 50;

CREATE TABLE revinfo (
                         rev INT PRIMARY KEY DEFAULT nextval('revinfo_seq'),
                         revtstmp BIGINT NOT NULL,
                         user_id UUID
);


CREATE TABLE users_aud (
                           id UUID NOT NULL,
                           email VARCHAR(255),
                           phone VARCHAR(20),
                           password_hash VARCHAR(255),
                           created_at TIMESTAMP,
                           rev INT NOT NULL,
                           revtype SMALLINT,
                           PRIMARY KEY (id, rev),
                           CONSTRAINT fk_users_aud_rev FOREIGN KEY (rev) REFERENCES revinfo(rev)
);


CREATE TABLE businesses_aud (
                                id UUID NOT NULL,
                                owner_id UUID,
                                name VARCHAR(255),
                                description TEXT,
                                business_type_id UUID,
                                city VARCHAR(100),
                                location VARCHAR(500),
                                version INT,
                                current_version_since TIMESTAMP,
                                last_reset_at TIMESTAMP,
                                reset_count INT,
                                created_at TIMESTAMP,
                                rev INT NOT NULL,
                                revtype SMALLINT,
                                PRIMARY KEY (id, rev),
                                CONSTRAINT fk_businesses_aud_rev FOREIGN KEY (rev) REFERENCES revinfo(rev)
);


CREATE TABLE reviews_aud (
                             id UUID NOT NULL,
                             transaction_id UUID,
                             user_id UUID,
                             business_id UUID,
                             business_version INT,
                             rating SMALLINT,
                             comment TEXT,
                             created_at TIMESTAMP,
                             updated_at TIMESTAMP,
                             rev INT NOT NULL,
                             revtype SMALLINT,
                             PRIMARY KEY (id, rev),
                             CONSTRAINT fk_reviews_aud_rev FOREIGN KEY (rev) REFERENCES revinfo(rev)
);


CREATE INDEX idx_users_aud_rev ON users_aud(rev);
CREATE INDEX idx_businesses_aud_rev ON businesses_aud(rev);
CREATE INDEX idx_reviews_aud_rev ON reviews_aud(rev);