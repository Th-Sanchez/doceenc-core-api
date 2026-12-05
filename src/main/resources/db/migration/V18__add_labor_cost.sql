ALTER TABLE settings
    ADD COLUMN hourly_labor_rate NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    ADD CONSTRAINT ck_settings_hourly_labor_rate_non_negative CHECK (hourly_labor_rate >= 0);

ALTER TABLE product
    ADD COLUMN labor_minutes INTEGER,
    ADD CONSTRAINT ck_product_labor_minutes_positive CHECK (labor_minutes IS NULL OR labor_minutes > 0);
