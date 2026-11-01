-- V3__add_dining_sessions_and_table_assignments.sql
-- Add dining sessions, table assignments, and link to orders

CREATE TABLE dining_sessions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    session_code VARCHAR(50) NOT NULL,
    reservation_id BIGINT NULL,
    guest_count INT NOT NULL DEFAULT 1,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    started_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    closed_at TIMESTAMP NULL,
    opened_by VARCHAR(50) NULL,
    closed_by VARCHAR(50) NULL,
    note VARCHAR(500) NULL,
    CONSTRAINT pk_dining_sessions PRIMARY KEY (id),
    CONSTRAINT uk_dining_sessions_session_code UNIQUE (session_code),
    CONSTRAINT fk_dining_sessions_reservation FOREIGN KEY (reservation_id) REFERENCES reservations (id)
);

CREATE TABLE table_assignments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    dining_session_id BIGINT NOT NULL,
    table_id BIGINT NOT NULL,
    assigned_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    released_at TIMESTAMP NULL,
    assigned_by VARCHAR(50) NULL,
    release_reason VARCHAR(255) NULL,
    CONSTRAINT pk_table_assignments PRIMARY KEY (id),
    CONSTRAINT fk_table_assignments_session FOREIGN KEY (dining_session_id) REFERENCES dining_sessions (id),
    CONSTRAINT fk_table_assignments_table FOREIGN KEY (table_id) REFERENCES restaurant_tables (id)
);

-- Expand orders: add nullable dining_session_id
ALTER TABLE orders ADD COLUMN dining_session_id BIGINT NULL;
ALTER TABLE orders ADD CONSTRAINT fk_orders_dining_session FOREIGN KEY (dining_session_id) REFERENCES dining_sessions (id);

-- Backfill dining_sessions and table_assignments for legacy orders
INSERT INTO dining_sessions (session_code, guest_count, status, started_at, closed_at, opened_by, note)
SELECT
    CONCAT('SES-LEGACY-', id),
    2,
    CASE WHEN status IN ('PAID', 'CANCELLED') THEN 'CLOSED' ELSE 'OPEN' END,
    created_at,
    CASE WHEN status = 'PAID' THEN payment_time ELSE NULL END,
    server_name,
    'Backfilled legacy dining session'
FROM orders
WHERE table_id IS NOT NULL AND dining_session_id IS NULL;

UPDATE orders
SET dining_session_id = (
    SELECT ds.id FROM dining_sessions ds WHERE ds.session_code = CONCAT('SES-LEGACY-', orders.id)
)
WHERE table_id IS NOT NULL AND dining_session_id IS NULL;

INSERT INTO table_assignments (dining_session_id, table_id, assigned_at, released_at, assigned_by)
SELECT
    o.dining_session_id,
    o.table_id,
    o.created_at,
    CASE WHEN o.status IN ('PAID', 'CANCELLED') THEN o.payment_time ELSE NULL END,
    o.server_name
FROM orders o
WHERE o.table_id IS NOT NULL AND o.dining_session_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM table_assignments ta WHERE ta.dining_session_id = o.dining_session_id AND ta.table_id = o.table_id
  );

-- Indexes for performance
CREATE INDEX idx_table_assignments_table_released ON table_assignments (table_id, released_at);
CREATE INDEX idx_table_assignments_session ON table_assignments (dining_session_id);
CREATE INDEX idx_orders_dining_session ON orders (dining_session_id, status);
CREATE INDEX idx_dining_sessions_status ON dining_sessions (status);

