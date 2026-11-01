-- V5__add_kitchen_ticket_schema.sql
-- Add kitchen tickets and kitchen ticket items for kitchen display workflow

CREATE TABLE kitchen_tickets (
    id BIGINT NOT NULL AUTO_INCREMENT,
    ticket_number VARCHAR(50) NOT NULL,
    order_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMP NULL,
    completed_at TIMESTAMP NULL,
    note VARCHAR(255) NULL,
    CONSTRAINT pk_kitchen_tickets PRIMARY KEY (id),
    CONSTRAINT uk_kitchen_tickets_number UNIQUE (ticket_number),
    CONSTRAINT fk_kitchen_tickets_order FOREIGN KEY (order_id) REFERENCES orders (id)
);

CREATE TABLE kitchen_ticket_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    kitchen_ticket_id BIGINT NOT NULL,
    order_item_id BIGINT NOT NULL,
    station_id BIGINT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'QUEUED',
    queued_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMP NULL,
    ready_at TIMESTAMP NULL,
    priority_score INT NULL,
    scheduler_version VARCHAR(50) NULL,
    CONSTRAINT pk_kitchen_ticket_items PRIMARY KEY (id),
    CONSTRAINT uk_kitchen_ticket_items_order_item UNIQUE (order_item_id),
    CONSTRAINT fk_kitchen_ticket_items_ticket FOREIGN KEY (kitchen_ticket_id) REFERENCES kitchen_tickets (id),
    CONSTRAINT fk_kitchen_ticket_items_order_item FOREIGN KEY (order_item_id) REFERENCES order_items (id)
);

-- Backfill kitchen tickets for existing active orders
INSERT INTO kitchen_tickets (ticket_number, order_id, status, created_at, started_at, completed_at, note)
SELECT
    CONCAT('KT-LEGACY-', id),
    id,
    CASE 
        WHEN status = 'SERVED' OR status = 'PAID' THEN 'COMPLETED'
        WHEN status = 'PREPARING' THEN 'IN_PROGRESS'
        WHEN status = 'CANCELLED' THEN 'CANCELLED'
        ELSE 'OPEN'
    END,
    created_at,
    CASE WHEN status IN ('PREPARING', 'SERVED', 'PAID') THEN created_at ELSE NULL END,
    CASE WHEN status IN ('SERVED', 'PAID') THEN payment_time ELSE NULL END,
    'Backfilled kitchen ticket from legacy order'
FROM orders;

-- Backfill kitchen ticket items
INSERT INTO kitchen_ticket_items (kitchen_ticket_id, order_item_id, status, queued_at, started_at, ready_at)
SELECT
    kt.id,
    oi.id,
    CASE 
        WHEN oi.status = 'SERVED' THEN 'READY'
        WHEN oi.status = 'COOKING' THEN 'COOKING'
        ELSE 'QUEUED'
    END,
    o.created_at,
    CASE WHEN oi.status IN ('COOKING', 'SERVED') THEN o.created_at ELSE NULL END,
    CASE WHEN oi.status = 'SERVED' THEN o.created_at ELSE NULL END
FROM order_items oi
JOIN orders o ON oi.order_id = o.id
JOIN kitchen_tickets kt ON kt.order_id = o.id;

-- Performance indexes for kitchen queue
CREATE INDEX idx_kitchen_tickets_order ON kitchen_tickets (order_id);
CREATE INDEX idx_kitchen_tickets_status ON kitchen_tickets (status);
CREATE INDEX idx_kitchen_ticket_items_queue ON kitchen_ticket_items (status, queued_at);
CREATE INDEX idx_kitchen_ticket_items_ticket ON kitchen_ticket_items (kitchen_ticket_id);

