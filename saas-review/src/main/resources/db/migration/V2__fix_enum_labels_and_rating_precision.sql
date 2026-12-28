-- Hibernate writes Java enum names, which are upper case.
ALTER TYPE transaction_status RENAME VALUE 'requested' TO 'REQUESTED';
ALTER TYPE transaction_status RENAME VALUE 'initiated' TO 'INITIATED';
ALTER TYPE transaction_status RENAME VALUE 'completed' TO 'COMPLETED';
ALTER TYPE transaction_status RENAME VALUE 'failed' TO 'FAILED';

ALTER TYPE outbox_status RENAME VALUE 'pending' TO 'PENDING';
ALTER TYPE outbox_status RENAME VALUE 'processing' TO 'PROCESSING';
ALTER TYPE outbox_status RENAME VALUE 'sent' TO 'SENT';
ALTER TYPE outbox_status RENAME VALUE 'failed' TO 'FAILED';

-- Hibernate casts enum values written inside a query to a type named after the Java class.
ALTER TYPE transaction_status RENAME TO transactionstatus;
ALTER TYPE outbox_status RENAME TO outboxstatus;

-- Rating weights grow as e^(0.01 * day), which overflows DECIMAL(12,6) before day 1400.
ALTER TABLE user_business_rating_aggregates
    ALTER COLUMN weighted_sum TYPE DECIMAL(38, 6),
    ALTER COLUMN weight_total TYPE DECIMAL(38, 6);

ALTER TABLE business_rating_aggregates
    ALTER COLUMN weighted_sum TYPE DECIMAL(38, 6),
    ALTER COLUMN weight_total TYPE DECIMAL(38, 6);
