-- Backfill: ensure completed cash orders are marked as PAID.
-- This only updates orders that are clearly completed/received.

UPDATE customer_order
SET payment_status = 'PAID'
WHERE (payment_status IS NULL OR UPPER(payment_status) <> 'PAID')
  AND (
        UPPER(COALESCE(payment_method, '')) = 'CASH'
        OR UPPER(COALESCE(payment_method, '')) = 'PAY ON DELIVERY'
      )
  AND (
        UPPER(COALESCE(order_status, '')) = 'COMPLETED'
        OR COALESCE(customer_confirmed_received, false) = true
      );

