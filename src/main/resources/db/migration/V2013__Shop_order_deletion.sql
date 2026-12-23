-- 끝난 지 7년이 지난 주문은 지웁니다. 회원이 쓴 후기는 남기고 주문 상품과의 연결만 끊습니다.
ALTER TABLE shop_reviews ALTER COLUMN order_item_id DROP NOT NULL;
