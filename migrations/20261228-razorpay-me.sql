-- MySQL 8. Run against the existing DairyConnect schema before deploying the API.
-- Extend the native enums without changing the ordinals of existing values.
ALTER TABLE orders
    MODIFY payment_method ENUM('CASH_ON_DELIVERY','CREDIT_CARD','DEBIT_CARD','NET_BANKING','UPI','RAZORPAY_ME') NOT NULL,
    MODIFY payment_status ENUM('FAILED','PENDING','REFUNDED','REFUND_PENDING','SUCCESS','PENDING_VERIFICATION') NOT NULL;

-- A single atomic ALTER adds the new columns and uniqueness constraints together.
SET @payment_ddl = IF(
    EXISTS(SELECT 1 FROM information_schema.columns
           WHERE table_schema = DATABASE() AND table_name = 'payments' AND column_name = 'submitted_reference'),
    'SELECT 1',
    'ALTER TABLE payments
        MODIFY status ENUM(''FAILED'',''PENDING'',''REFUNDED'',''REFUND_PENDING'',''SUCCESS'',''PENDING_VERIFICATION'') NOT NULL,
        ADD COLUMN submitted_reference VARCHAR(84) NULL,
        ADD COLUMN razorpay_id_key VARCHAR(84) NULL,
        ADD COLUMN submitted_at DATETIME(6) NULL,
        ADD COLUMN reviewed_by BIGINT NULL,
        ADD COLUMN reviewed_at DATETIME(6) NULL,
        ADD COLUMN rejection_reason VARCHAR(250) NULL,
        ADD UNIQUE INDEX uk_payment_reference (submitted_reference),
        ADD UNIQUE INDEX uk_razorpay_id (razorpay_id_key)'
);
PREPARE payment_migration FROM @payment_ddl;
EXECUTE payment_migration;
DEALLOCATE PREPARE payment_migration;
