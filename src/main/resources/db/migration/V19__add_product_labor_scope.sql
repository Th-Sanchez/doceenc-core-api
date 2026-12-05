ALTER TABLE product
    ADD COLUMN labor_scope VARCHAR(16) NOT NULL DEFAULT 'PER_BATCH',
    ADD CONSTRAINT ck_product_labor_scope CHECK (labor_scope IN ('PER_BATCH', 'PER_UNIT'));
