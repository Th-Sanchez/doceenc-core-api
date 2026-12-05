ALTER TABLE product
    DROP COLUMN labor_minutes,
    DROP COLUMN labor_scope,
    ADD COLUMN recipe_quantity_mode VARCHAR(16) NOT NULL DEFAULT 'YIELD_UNIT',
    ADD CONSTRAINT ck_product_recipe_quantity_mode CHECK (recipe_quantity_mode IN ('YIELD_UNIT', 'BATCH'));
