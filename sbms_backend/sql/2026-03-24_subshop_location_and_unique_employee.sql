ALTER TABLE subshop_accounts
    ADD COLUMN IF NOT EXISTS shop_location VARCHAR(255) NULL AFTER password_hash;

ALTER TABLE subshop_accounts
    ADD UNIQUE INDEX IF NOT EXISTS uk_subshop_business_employee (business_id, employee_id);
