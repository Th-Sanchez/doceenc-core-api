CREATE INDEX ix_orders_status_delivered_at
    ON orders (status, delivered_at)
    WHERE delivered_at IS NOT NULL;

CREATE INDEX ix_order_payment_order_active
    ON order_payment (order_id)
    WHERE voided_at IS NULL;

CREATE INDEX ix_ingredient_active ON ingredient (active);
CREATE INDEX ix_customer_active ON customer (active);
CREATE INDEX ix_product_active ON product (active);
CREATE INDEX ix_recipe_active ON recipe (active);
