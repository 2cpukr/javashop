-- javashop 쇼핑몰 설정. javaboard의 site_settings와 따로 둡니다(쇼핑몰 설정·개인정보는 코어와 분리).
-- javashop 마이그레이션은 V2000__부터(코어는 V1~, 사이트 저장소는 V1000~). 그 뒤에 들어오는 작은 번호도 받도록
-- spring.flyway.out-of-order를 켭니다(ShopDatabaseDefaults).
CREATE TABLE shop_settings (
    setting_key VARCHAR(100) PRIMARY KEY,
    setting_value TEXT NOT NULL,
    updated_at TIMESTAMP NOT NULL
);
