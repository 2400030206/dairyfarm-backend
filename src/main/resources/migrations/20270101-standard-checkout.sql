-- MySQL 8+ after 20261230-checkout.sql. Pause writers and take a backup first.
-- Each guarded ALTER is atomic on InnoDB. Re-running resumes an interrupted upgrade.
-- Renaming preserves primary keys, uniqueness, and the payment_screenshots foreign key.
CREATE TABLE IF NOT EXISTS delivery_rates (
    id INT PRIMARY KEY,
    charge DECIMAL(12,2) NOT NULL CHECK (charge >= 0)
);
INSERT INTO delivery_rates (id, charge)
SELECT 1, 0.00 WHERE NOT EXISTS (SELECT 1 FROM delivery_rates WHERE id=1);

SET @change_orders = IF(EXISTS(
    SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE()
    AND table_name='orders' AND column_name='delivery_charge'),
    'SELECT 1',
    'ALTER TABLE orders
        ADD COLUMN delivery_charge DECIMAL(21,2) NOT NULL DEFAULT 0.00,
        MODIFY payment_method ENUM(''CASH_ON_DELIVERY'',''CREDIT_CARD'',''DEBIT_CARD'',''NET_BANKING'',''UPI'',''RAZORPAY_ME'',''RAZORPAY_LINK'',''RAZORPAY'') NOT NULL,
        MODIFY payment_status ENUM(''FAILED'',''PENDING'',''REFUNDED'',''REFUND_PENDING'',''SUCCESS'',''PENDING_VERIFICATION'',''UNDER_VERIFICATION'',''PAID'',''REJECTED'',''PROCESSING'',''COD_PENDING'') NOT NULL');
PREPARE upgrade_orders FROM @change_orders;
EXECUTE upgrade_orders;
DEALLOCATE PREPARE upgrade_orders;

SET @change_payments = IF(EXISTS(
    SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE()
    AND table_name='payments' AND column_name='payment_id'),
    'ALTER TABLE payments
        RENAME COLUMN payment_id TO id,
        RENAME COLUMN gateway_order_id TO razorpay_order_id,
        CHANGE COLUMN status payment_status ENUM(''FAILED'',''PENDING'',''REFUNDED'',''REFUND_PENDING'',''SUCCESS'',''PENDING_VERIFICATION'',''UNDER_VERIFICATION'',''PAID'',''REJECTED'',''PROCESSING'',''COD_PENDING'') NOT NULL,
        ADD COLUMN razorpay_payment_id VARCHAR(84) UNIQUE,
        ADD COLUMN currency VARCHAR(3) NOT NULL DEFAULT ''INR'',
        ADD COLUMN payment_method VARCHAR(32) NOT NULL DEFAULT ''LEGACY'',
        ADD COLUMN updated_at DATETIME(6)',
    'SELECT 1');
PREPARE upgrade_payments FROM @change_payments;
EXECUTE upgrade_payments;
DEALLOCATE PREPARE upgrade_payments;

-- Keep transaction_id for existing references, including non-Razorpay cash receipts.
UPDATE payments p JOIN orders o ON o.order_id=p.order_id
SET p.payment_method=o.payment_method,
    p.razorpay_payment_id=CASE WHEN LEFT(p.transaction_id,4)='pay_' AND LENGTH(p.transaction_id)<=84
                               THEN p.transaction_id ELSE NULL END,
    p.updated_at=COALESCE(p.reviewed_at,p.paid_at,p.submitted_at,p.created_at)
WHERE p.payment_method='LEGACY';
