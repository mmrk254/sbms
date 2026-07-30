-- Commission workflow updates
-- Safe to run multiple times in MySQL 8+.

ALTER TABLE commission_withdrawals
    ADD COLUMN IF NOT EXISTS decision_reason VARCHAR(500) NULL AFTER status,
    ADD COLUMN IF NOT EXISTS reviewed_at TIMESTAMP NULL AFTER decision_reason;

-- Helpful indexes for notification and review queries.
CREATE INDEX IF NOT EXISTS idx_commission_withdrawals_business_status
    ON commission_withdrawals (business_id, status, created_at);

CREATE INDEX IF NOT EXISTS idx_commission_withdrawals_employee_status
    ON commission_withdrawals (employee_id, status, created_at);

