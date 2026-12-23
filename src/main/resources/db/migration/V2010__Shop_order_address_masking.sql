-- 받는 분 정보 보관: 주문이 끝난 때(closed_at: 완료·취소)와 받는 분 정보를 가린 때(masked_at).
-- 쇼핑몰 설정 shop.address_keep_days(기본 90일)가 지나면 이름(받는 분·입금자)은 가운데를 *로, 휴대폰·주소·설치 요청·현금영수증 번호는 지웁니다.
ALTER TABLE shop_orders ADD COLUMN closed_at TIMESTAMP;
ALTER TABLE shop_orders ADD COLUMN masked_at TIMESTAMP;
UPDATE shop_orders SET closed_at = updated_at WHERE status IN ('DONE', 'CANCELED');
CREATE INDEX idx_shop_orders_closed ON shop_orders (closed_at);
