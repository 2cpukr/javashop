-- 카드·간편결제(토스페이먼츠). 주문마다 한 줄: 토스에 보내는 주문 번호(pg_order_id)와 승인된 결제(payment_key,
-- 결제 수단·카드사·승인 번호·영수증 주소), 취소한 금액. 카드 번호 같은 결제 정보는 토스에만 있고 여기에 두지 않습니다.
CREATE TABLE shop_payments (
    order_id BIGINT PRIMARY KEY REFERENCES shop_orders (id),
    provider VARCHAR(20) NOT NULL,
    pg_order_id VARCHAR(64) NOT NULL,
    amount BIGINT NOT NULL,
    payment_key VARCHAR(200),
    method VARCHAR(30),
    card_company VARCHAR(30),
    approval_number VARCHAR(30),
    receipt_url VARCHAR(500),
    approved_at TIMESTAMP,
    canceled_amount BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_shop_payments_pg_order UNIQUE (pg_order_id)
);
