-- Optional in-database safety copy of only the columns affected by the upgrade.
-- Keep customer details and private images in their original tables.
CREATE TABLE IF NOT EXISTS order_states_before_20270101 AS
    SELECT order_id, payment_method, payment_status FROM orders;

SET @take_copy = IF(EXISTS(
    SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE()
    AND table_name='payments' AND column_name='payment_id'),
    'CREATE TABLE IF NOT EXISTS payment_states_before_20270101 AS
        SELECT payment_id, order_id, status, gateway_order_id FROM payments',
    'SELECT 1');
PREPARE snapshot_payments FROM @take_copy;
EXECUTE snapshot_payments;
DEALLOCATE PREPARE snapshot_payments;
