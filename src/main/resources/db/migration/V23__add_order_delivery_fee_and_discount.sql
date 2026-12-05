ALTER TABLE orders
    ADD COLUMN delivery_fee NUMERIC(12, 2) NOT NULL DEFAULT 0.00 CHECK (delivery_fee >= 0),
    ADD COLUMN discount     NUMERIC(12, 2) NOT NULL DEFAULT 0.00 CHECK (discount >= 0);
