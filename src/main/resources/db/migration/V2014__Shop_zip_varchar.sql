-- 우편번호 칸을 다른 글자 칸과 같은 VARCHAR로. PostgreSQL의 CHAR(5)는 엔티티와 형식이 달라 서버가 켜지지 않았습니다.
ALTER TABLE shop_extra_shipping ALTER COLUMN zip_from SET DATA TYPE VARCHAR(5);
ALTER TABLE shop_extra_shipping ALTER COLUMN zip_to SET DATA TYPE VARCHAR(5);
