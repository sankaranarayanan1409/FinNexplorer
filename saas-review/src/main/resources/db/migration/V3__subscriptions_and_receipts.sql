-- The first release reviews subscription plans. Each plan is a row in businesses,
-- and services only groups the plans of one brand.
CREATE TABLE services (
    id   UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(100) NOT NULL UNIQUE
);

ALTER TABLE businesses ADD COLUMN service_id UUID REFERENCES services(id);
ALTER TABLE businesses ALTER COLUMN owner_id DROP NOT NULL;
ALTER TABLE businesses ALTER COLUMN city DROP NOT NULL;
ALTER TABLE businesses ADD CONSTRAINT uq_businesses_service_name UNIQUE (service_id, name);
ALTER TABLE businesses_aud ADD COLUMN service_id UUID;

-- The receipt file is never stored, only what was read from it and two hashes.
CREATE TABLE receipts (
    id             UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id        UUID        NOT NULL REFERENCES users(id),
    business_id    UUID        NOT NULL REFERENCES businesses(id),
    paid_from      DATE        NOT NULL,
    paid_until     DATE        NOT NULL,
    file_hash      VARCHAR(64) NOT NULL UNIQUE,
    reference_hash VARCHAR(64) NOT NULL UNIQUE,
    created_at     TIMESTAMP   NOT NULL DEFAULT now()
);

CREATE INDEX idx_receipts_user ON receipts(user_id);

-- A review is unlocked by a receipt now, or by a paid transaction later.
ALTER TABLE reviews ADD COLUMN receipt_id UUID UNIQUE REFERENCES receipts(id);
ALTER TABLE reviews ALTER COLUMN transaction_id DROP NOT NULL;
ALTER TABLE reviews ADD CONSTRAINT chk_reviews_proof
    CHECK (transaction_id IS NOT NULL OR receipt_id IS NOT NULL);
ALTER TABLE reviews_aud ADD COLUMN receipt_id UUID;

INSERT INTO business_types (name) VALUES ('video_streaming'), ('shopping_membership');

INSERT INTO business_attributes (business_type_id, attribute_name)
SELECT id, unnest(ARRAY['content', 'value_for_money', 'ads', 'app_quality', 'ease_of_cancelling'])
FROM business_types WHERE name = 'video_streaming';

INSERT INTO business_attributes (business_type_id, attribute_name)
SELECT id, unnest(ARRAY['delivery', 'video', 'app_quality', 'value_for_money', 'ease_of_cancelling'])
FROM business_types WHERE name = 'shopping_membership';

INSERT INTO services (name) VALUES ('Netflix'), ('JioHotstar'), ('Amazon Prime');

-- Plan names must match what the receipt parsers return.
INSERT INTO businesses (service_id, name, business_type_id)
SELECT s.id, plan.name, t.id
FROM (VALUES
        ('Netflix', 'Mobile', 'video_streaming'),
        ('Netflix', 'Basic', 'video_streaming'),
        ('Netflix', 'Standard', 'video_streaming'),
        ('Netflix', 'Premium', 'video_streaming'),
        ('JioHotstar', 'Premium 1 Year', 'video_streaming'),
        ('Amazon Prime', 'Monthly', 'shopping_membership'),
        ('Amazon Prime', 'Quarterly', 'shopping_membership'),
        ('Amazon Prime', 'Yearly', 'shopping_membership')
     ) AS plan(service, name, type)
JOIN services s ON s.name = plan.service
JOIN business_types t ON t.name = plan.type;
