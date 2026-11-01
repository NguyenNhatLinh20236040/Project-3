-- V2__order_item_snapshots_and_constraints.sql
-- Add item name and unit price snapshots, quantity checks, and status index to order_items

ALTER TABLE order_items ADD COLUMN item_name_snapshot VARCHAR(150);
ALTER TABLE order_items ADD COLUMN unit_price DECIMAL(12, 2);

-- Backfill legacy records if any exist
UPDATE order_items
SET unit_price = price
WHERE unit_price IS NULL;

UPDATE order_items
SET item_name_snapshot = (
    SELECT name FROM menu_items WHERE menu_items.id = order_items.menu_item_id
)
WHERE item_name_snapshot IS NULL;

-- Business constraints
ALTER TABLE order_items ADD CONSTRAINT chk_order_items_quantity CHECK (quantity > 0);
ALTER TABLE order_items ADD CONSTRAINT chk_order_items_price CHECK (price >= 0);

-- Composite index for order queries by status
CREATE INDEX idx_order_items_order_status ON order_items (order_id, status);

