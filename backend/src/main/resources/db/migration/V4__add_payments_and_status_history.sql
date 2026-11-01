-- V4__add_payments_and_status_history.sql
-- Add payments, payment transactions, order status history and order item status history

CREATE TABLE payments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    amount DECIMAL(12, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'VND',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    method VARCHAR(30) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP NULL,
    created_by VARCHAR(50) NULL,
    note VARCHAR(255) NULL,
    CONSTRAINT pk_payments PRIMARY KEY (id),
    CONSTRAINT fk_payments_order FOREIGN KEY (order_id) REFERENCES orders (id)
);

CREATE TABLE payment_transactions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    payment_id BIGINT NOT NULL,
    provider VARCHAR(50) NULL,
    provider_transaction_id VARCHAR(100) NULL,
    idempotency_key VARCHAR(100) NULL,
    amount DECIMAL(12, 2) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'SUCCESS',
    metadata VARCHAR(500) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NULL,
    CONSTRAINT pk_payment_transactions PRIMARY KEY (id),
    CONSTRAINT uk_payment_transactions_idempotency UNIQUE (idempotency_key),
    CONSTRAINT fk_payment_transactions_payment FOREIGN KEY (payment_id) REFERENCES payments (id)
);

CREATE TABLE order_status_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    from_status VARCHAR(20) NULL,
    to_status VARCHAR(20) NOT NULL,
    actor VARCHAR(50) NULL,
    occurred_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reason VARCHAR(255) NULL,
    CONSTRAINT pk_order_status_history PRIMARY KEY (id),
    CONSTRAINT fk_order_status_history_order FOREIGN KEY (order_id) REFERENCES orders (id)
);

CREATE TABLE order_item_status_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_item_id BIGINT NOT NULL,
    from_status VARCHAR(20) NULL,
    to_status VARCHAR(20) NOT NULL,
    actor VARCHAR(50) NULL,
    occurred_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reason VARCHAR(255) NULL,
    CONSTRAINT pk_order_item_status_history PRIMARY KEY (id),
    CONSTRAINT fk_order_item_status_history_item FOREIGN KEY (order_item_id) REFERENCES order_items (id)
);

-- Backfill payments for existing PAID orders in legacy database
INSERT INTO payments (order_id, amount, currency, status, method, created_at, completed_at, created_by, note)
SELECT
    id,
    final_amount,
    'VND',
    'SUCCEEDED',
    COALESCE(payment_method, 'CASH'),
    created_at,
    COALESCE(payment_time, created_at),
    server_name,
    'Backfilled payment from legacy order'
FROM orders
WHERE status = 'PAID';

-- Backfill initial payment transactions for backfilled payments
INSERT INTO payment_transactions (payment_id, provider, idempotency_key, amount, status, created_at)
SELECT
    id,
    'INTERNAL',
    CONCAT('TX-LEGACY-', id),
    amount,
    'SUCCESS',
    COALESCE(completed_at, created_at)
FROM payments;

-- Performance indexes
CREATE INDEX idx_payments_order_status ON payments (order_id, status);
CREATE INDEX idx_payment_transactions_payment ON payment_transactions (payment_id);
CREATE INDEX idx_order_status_history_order_time ON order_status_history (order_id, occurred_at);
CREATE INDEX idx_order_item_status_history_item_time ON order_item_status_history (order_item_id, occurred_at);

