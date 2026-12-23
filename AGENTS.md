# AGENTS.md — javashop 작업 규칙

javaboard 위에 얹는 쇼핑몰 모듈입니다. 코어는 옆 폴더의 javaboard(`../javaboard` 또는 `JAVABOARD_DIR`)이고, 함께 빌드합니다.

**기본 규칙은 javaboard의 문서를 따릅니다**: `../javaboard/AGENTS.md`(원칙·코드 규칙·보안·화면·테스트·문서), 거기서 가리키는 `docs/`(기능·공통 코드·테스트·문서 안내)와 `DEVELOPMENT.md`. 여기에는 javashop에서 다른 점만 둡니다.

## javashop에서 다른 점
- **javaboard(코어)는 고치지 않습니다.** 필요한 확장 지점이 코어에 없으면 이 저장소에서 우회하지 말고 멈추고 알립니다(모든 사이트에 쓸모 있는 확장 지점을 javaboard에 따로 제안). 한 사이트만을 위한 것은 그 사이트 저장소에.
- 코드는 `src/main/java/com/javaboard/shop/` 아래(`domain`, `repository`, `service`, `controller`). javaboard의 다른 기능은 공개된 서비스 메서드로만 씁니다.
- DB: 마이그레이션은 `V2000__`부터, 표 이름은 `shop_`로 시작. 마이그레이션을 더하면 `ShopMigrationTest`가 엔티티와 맞는지 봅니다.
- 화면은 `templates/shop/`(쇼핑몰 전용 틀 `shop/fragments`, 커뮤니티 메뉴 없음), 정적 파일은 `static/site-ui/shop/`(주소 `/site-ui/shop/...`). 방문자에게 여는 주소는 `ShopPublicPages`에. 관리자 메뉴 키는 `shop-`(쇼핑몰 입구 `/shop-admin`에서만 열림(`ShopAdminEntrance`), 코드의 첫 화면 주소는 그대로 `/admin/<메뉴 키>`, 화면 `templates/admin/shop/`, 스크립트 `static/admin/shop-ui/`, API `/api/admin/shop/...`), 로그 작업 종류는 `ShopAuditAction`에 `SHOP_`로 시작하는 이름과 종류(일반·보안·상거래)로. 쇼핑몰 운영이 아닌 시스템 기록은 `system`(최고 관리자만 봄).
- **로그는 javaboard와 섞지 않습니다.** 쇼핑몰의 기록은 `ShopAudit`(업무와 같은 트랜잭션), 관리자에게 바로 알릴 것은 `ShopAlerts`로 `shop_audit_logs`에만 남깁니다. javaboard의 `AuditRecorder`·`AdminAlerts`·`EmergencyAlerts.send`는 쓰지 않습니다. 새 주소 앞부분을 더하면 `ShopModuleLogs`에도 더합니다.
- 쇼핑몰 설정·개인정보는 코어와 분리합니다(공유는 로그인 계정만). 배송지·연락처·환불 계좌는 `shop_` 표에만, 보관 기간을 정하고 열람은 쇼핑몰 로그에 남깁니다.
- 확인은 `./gradlew build`(javaboard와 함께 컴파일·테스트). 버전은 `0.0.NN-beta`, PR을 머지할 때마다 끝 두 자리를 하나 올립니다.
