# AGENTS.md — javashop 작업 규칙

javaboard 위에 얹는 쇼핑몰 모듈입니다. 코어는 옆 폴더의 javaboard(`../javaboard` 또는 `JAVABOARD_DIR`)이고, 함께 빌드합니다.

## 0. 어디서 고치나
- **javaboard(코어)는 고치지 않습니다.** 쇼핑몰 코드·화면·설정은 모두 이 저장소에 둡니다.
- 쇼핑몰에 필요한 확장 지점이 코어에 없으면 이 저장소에서 우회하지 말고 멈추고 알립니다(모든 사이트에 쓸모 있는 확장 지점을 javaboard에 따로 제안).
- 한 사이트만을 위한 것(2cpu 화면 등)은 그 사이트 저장소에 둡니다.

## 1. 무엇을 어디에
- 코드: `src/main/java/com/javaboard/shop/`(엔티티 `shop/domain`, 리포지토리 `shop/repository`, 서비스 `shop/service`, 컨트롤러 `shop/controller`).
- DB: `src/main/resources/db/migration/`에 `V2000__`부터. 표 이름은 `shop_`로 시작. 적용된 마이그레이션은 고치지 않습니다. 마이그레이션을 더하면 `ShopMigrationTest`가 엔티티와 맞는지 봅니다.
- 화면: `src/main/resources/templates/shop/`(javaboard 화면과 겹치지 않는 이름만), 정적 파일 `src/main/resources/static/shop/`.
- 관리자: 쇼핑몰 관리자 메뉴 키는 `shop-`로 시작. 감사 로그 작업 종류는 `SHOP_`로 시작하고 `AuditActionSource` 빈으로 더합니다.

## 2. 지킬 규칙
- 화면 모양을 바꾸거나 새 화면을 만들 때는 먼저 시안(캡처)을 보여 주고 승인을 받습니다.
- 쇼핑몰 설정·개인정보는 코어와 분리합니다(공유는 로그인 계정만). 배송지·연락처·환불 계좌는 `shop_` 표에만, 필요한 만큼만 모으고 보관 기간을 정합니다. 개인정보 열람은 감사 로그에 남깁니다.
- javaboard `AGENTS.md`의 코드 규칙을 그대로 지킵니다: 시각은 `Instant.now()`·`LocalDate.now(zone)`, `@GeneratedValue(IDENTITY)`와 방언 종속 문법 금지, 목록 쿼리는 쓰는 칸만, 한 클래스에 한 책임, 관리자 변경은 감사 로그와 같은 트랜잭션, 화면 CSP 규칙, 비밀값은 코드·문서·로그에 쓰지 않음.
- 확인: `./gradlew build`(javaboard와 함께 컴파일하고 테스트까지). 테스트는 `src/test/java`(메모리 H2 DB, javaboard testFixtures). `.env`를 불러온 셸에서 테스트를 돌리지 않습니다.
- 버전: `build.gradle`의 `version`은 `0.0.NN-beta`, PR을 머지할 때마다 끝 두 자리를 하나 올립니다.
- PR의 모든 검사가 통과해야 머지합니다.
