-- 현금영수증: what the member asked for at the order (소득공제 phone or 지출증빙 business number) and when the shop
-- marked it issued (it is issued at 홈택스 by hand). Kept with the order record.
ALTER TABLE shop_orders ADD COLUMN cash_receipt_type VARCHAR(10);
ALTER TABLE shop_orders ADD COLUMN cash_receipt_number VARCHAR(20);
ALTER TABLE shop_orders ADD COLUMN cash_receipt_issued_at TIMESTAMP;
