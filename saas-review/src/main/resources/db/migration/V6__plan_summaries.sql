CREATE TABLE plan_summaries (
    business_id      UUID         PRIMARY KEY REFERENCES businesses(id),
    business_version INT          NOT NULL,
    themes           JSONB        NOT NULL,
    review_count     INT          NOT NULL,
    model            VARCHAR(100) NOT NULL,
    generated_at     TIMESTAMP    NOT NULL DEFAULT now()
);

-- The outbox was for payment events. A plan review has no transaction.
ALTER TABLE outbox ALTER COLUMN transaction_id DROP NOT NULL;
ALTER TABLE outbox ADD COLUMN business_id UUID REFERENCES businesses(id);

CREATE INDEX idx_outbox_business_status ON outbox(business_id, status);
