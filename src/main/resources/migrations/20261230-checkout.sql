-- Existing MySQL 8 installations already on the 20261228 migration.
-- Append to native enums, preserving every old value. No updates to existing rows.
ALTER TABLE orders
    MODIFY payment_method ENUM('CASH_ON_DELIVERY','CREDIT_CARD','DEBIT_CARD','NET_BANKING','UPI','RAZORPAY_ME','RAZORPAY_LINK') NOT NULL,
    MODIFY payment_status ENUM('FAILED','PENDING','REFUNDED','REFUND_PENDING','SUCCESS','PENDING_VERIFICATION','UNDER_VERIFICATION','PAID','REJECTED') NOT NULL;

ALTER TABLE payments
    MODIFY status ENUM('FAILED','PENDING','REFUNDED','REFUND_PENDING','SUCCESS','PENDING_VERIFICATION','UNDER_VERIFICATION','PAID','REJECTED') NOT NULL;

CREATE TABLE IF NOT EXISTS payment_screenshots (
    payment_id BIGINT NOT NULL PRIMARY KEY,
    content_type VARCHAR(20) NOT NULL,
    image MEDIUMBLOB NOT NULL,
    CONSTRAINT fk_receipt_payment FOREIGN KEY (payment_id) REFERENCES payments(payment_id)
);
