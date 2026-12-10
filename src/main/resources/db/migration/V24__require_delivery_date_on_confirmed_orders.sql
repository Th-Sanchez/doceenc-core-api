ALTER TABLE orders DROP CONSTRAINT ck_orders_snapshot;

ALTER TABLE orders ADD CONSTRAINT ck_orders_snapshot CHECK (
    (status = 'PENDING' AND total_amount IS NULL AND price_channel IS NULL AND confirmed_at IS NULL)
    OR status = 'CANCELLED'
    OR (status IN ('CONFIRMED', 'DELIVERED')
        AND total_amount IS NOT NULL
        AND price_channel IS NOT NULL
        AND confirmed_at IS NOT NULL
        AND delivery_date IS NOT NULL)
);
