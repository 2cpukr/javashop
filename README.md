# javashop

[javaboard](https://github.com/2cpukr/javaboard) 위에 얹는 쇼핑몰 모듈입니다(그누보드와 영카트 같은 관계). 쇼핑몰이 필요한 사이트만 넣고, 필요 없는 사이트는 넣지 않습니다. javaboard(코어)는 고치지 않습니다.

## 지금 상태

있는 것: 쇼핑몰 설정 표(`shop_settings`), 분류·상품(`shop_categories`, `shop_products`), 상품 목록·검색·상품 화면(`/shop`, `/shop/items/{id}`, 커뮤니티 메뉴 없는 쇼핑몰 전용 틀), 앱용 상품 API(`/shop/api/v1/categories`, `/products?page=1`(쪽은 1부터, `total`·`totalPages`·`hasNext`), `/products/{id}`, 로그인 없이), 장바구니·주문서·무통장 입금·내 주문(`/shop/cart`, `/shop/order`, `/shop/orders`, 회원만)과 앱용 API(`/api/v1/shop/...`, 앱 로그인, 주문 `POST /api/v1/shop/orders`는 `Idempotency-Key` 머리글을 보내면 다시 보내도 한 번만 주문됨). 입금 기한(`shop.deposit_days`, 기본 3일)이 지난 주문은 저절로 취소되고 재고가 돌아옵니다. 관리는 쇼핑몰 전용 관리자 입구 `/shop-admin`(javaboard `AdminEntrance`, 관리자 비밀 경로를 쓰면 `/<비밀 경로>/shop-admin`)의 "쇼핑몰" 메뉴(`/shop-admin/shop-orders` 주문·입금 확인·상태·취소, `/shop-admin/shop-products` 상품, `/shop-admin/shop-categories` 분류, `/shop-admin/shop-settings` 쇼핑몰 이름·입금 계좌·입금 기한)에서 합니다. 계정·2단계 인증·메뉴 권한·감사 로그는 javaboard 관리자와 같고, 쇼핑몰 메뉴 권한만 받은 관리자는 `/admin`으로 와도 이 입구로 갑니다. 받는 분 주소·연락처는 "보기"를 누를 때만 보이고 감사 로그(`SHOP_ORDER_VIEW`)에 남습니다. 상품 수정 페이지(`/shop-admin/shop-products/{id}`)에서 사진(최대 10장, 첫 장이 목록·장바구니 사진)을 올리고 설명은 javaboard의 웹편집기(Tiptap)로 씁니다. 사진은 `javashop.image.upload-dir`(기본 `./data/shop-images`, 한 장 `javashop.image.max-size` 기본 5MB)에 두고 `/shop-images/...`로 보입니다. 앱은 [javashop-react](https://github.com/2cpukr/javashop-react).

개인정보 보기 한도: 주문 보기(받는 분·연락처·주소)와 환불 계좌 보기는 관리자마다(최고 관리자도) 각각 1시간 60건, 하루 300건까지입니다. 본 것을 다시 여는 것은 세지 않습니다. 넘으면 보기만 막고 관리자 알림과 텔레그램 "보안 경고"로 알립니다. 숫자는 서버 환경변수 `JAVASHOP_ADMIN_PRIVATE_VIEWS_PER_HOUR`·`JAVASHOP_ADMIN_PRIVATE_VIEWS_PER_DAY`에서만 바꿉니다.

쿠폰(영카트형): 종류는 상품·분류·주문 금액·배송비·설치비 할인, 할인은 금액이나 비율(최대 금액·버림 단위, 배송비는 금액만)과 최소 주문 금액. 관리는 `/shop-admin/shop-coupons`에서 한 회원이나 전체 회원에게 발행하거나 쿠폰존에 올립니다(받은 뒤 N일, 그림 하나). 회원은 쿠폰존(`/shop/coupons`, 누구나 봄, 받기는 회원)에서 받고 내 쿠폰함(`/shop/my-coupons`)에서 봅니다. 주문서에서 상품마다 한 장, 주문 금액·배송비·설치비에 한 장씩 고르고, 주문을 취소하면 쿠폰이 돌아옵니다. 쿠폰 번호 입력과 커뮤니티 포인트 교환은 없습니다. 회원가입 쿠폰(주문 금액 할인)은 쇼핑몰 설정에서 켭니다. 무료 배송 기준 금액(쿠폰 전 상품 금액, 비우면 꺼짐)과 추가 배송비(지역 이름·우편번호 범위·금액, 무료 배송이어도 받음)도 쇼핑몰 설정에 있습니다. 앱 API: `/api/v1/shop/coupons`, `/coupon-zone`, `/coupon-zone/{id}/take`, `/order-coupons`, `POST /order-price`(우편번호·쿠폰으로 금액만 계산), 주문 `coupons`.

1차 범위(실물 상품 + 설치): 분류, 상품(사진·설명·가격·설치 같은 옵션·재고), 장바구니, 주문서(배송·설치 주소, 설치 희망일), 회원 구매, 무통장 입금(관리자 입금 확인)과 카드 PG 하나, 배송비·송장 번호, 설치 일정, 주문 상태(주문 → 입금 확인 → 준비 → 배송·설치 → 완료, 취소·반품·환불), 내 주문, 쇼핑몰 관리자(`/shop-admin`)와 월별 매출, 사업자 정보·약관.

배송 추적: 주문 보기에서 "발송 추가"로 택배사·송장 번호와 그 송장으로 보내는 상품을 고르고(상품마다 나눠 보낼 수 있음), 설치 상품은 "설치 일정"(방문 날짜·시간·기사)으로 정합니다. 첫 발송이나 설치 일정에 주문이 "배송·설치"로 바뀌고, 배송 완료·설치 완료를 누를 수 있습니다. 주문 목록은 주문일 기간·송장 번호·받는 분·상품·입금자명·택배사로 찾고, "일부 발송" 탭에 덜 보낸 주문이 모입니다. 택배사 목록(조회 주소의 `{송장}` 자리에 송장 번호, 처음 다섯 곳)은 쇼핑몰 설정에서 고칩니다. 주문마다 상태 기록(언제·무엇·누가)이 남고(`shop_order_events`), 회원의 주문 화면에는 진행 단계, "배송 조회" 버튼, 관리자 이름 없는 상태 기록이 보입니다. 앱 API: `GET /api/v1/shop/orders/{id}/tracking`.

쇼핑 편하게: 상품 목록은 새 상품·낮은 가격·높은 가격·이름 순으로 바꿔 보고(앱 `sort=new|price|price_desc|name`), 상품 사진은 작은 사진을 누르면 큰 사진이 바뀝니다. 장바구니에서 상품을 골라 "고른 상품 주문"(나머지는 남음), "바로 구매"는 그 상품만 주문합니다(앱 주문·`order-price`의 `lines`). 로그인하지 않은 방문자도 담을 수 있고(`/shop/guest-cart`, 이 브라우저에만 저장), 로그인하면 회원 장바구니로 옮겨집니다(같은 상품은 수량을 더함). 주문서의 "우편번호 찾기"는 카카오 우편번호 서비스를 쓰고(주문서에만 그 주소를 허용), 직접 입력해도 됩니다. 입금을 기다리는 주문이 있으면 쇼핑몰 화면 위에 금액·계좌·기한이 보입니다. 현금영수증은 주문서에서 개인 소득공제(휴대폰 번호)나 사업자 지출증빙(사업자등록번호)으로 신청하고, 관리자는 홈택스에서 발행한 뒤 주문 보기에서 "발행함으로 표시"합니다("현금영수증 발행 전" 탭). 쇼핑몰 바닥글(맨 윗줄·링크·글자, 사업자 정보)은 쇼핑몰 설정에서 씁니다(`이름 | 링크`, `**굵게**`, 빈 줄은 링크 줄 나눔).

반품·교환·환불: 회원은 주문 화면에서 받은 상품(배송 완료, 설치 상품 빼고)을 신청 기간 안에 반품·교환 신청하고(이유, 반품은 환불 계좌), 입금 확인 뒤 보내기 전 주문은 취소 요청합니다. 단순 변심은 왕복 반품 배송비를 예상 환불 금액에서 뺍니다. 관리자는 주문 목록 "반품·교환·취소 요청" 탭과 주문 보기에서 받기(회수 송장, 선택)·거절(이유는 회원에게 보임)·도착 확인·환불 완료(금액, 재고로 돌리기; 취소 요청은 주문 취소)·교환 끝으로 처리합니다. 환불 계좌는 `shop_refund_accounts`에만 두고 "계좌 보기"는 감사 로그에 남으며, 환불·거절 30일 뒤 매일 밤 지웁니다. 신청 기간·반품 배송비·돌려보낼 주소·안내(`/shop/returns-policy`)는 쇼핑몰 설정에 있습니다. 앱 API: `GET`·`POST /api/v1/shop/orders/{id}/returns`.

카드·간편결제(토스페이먼츠): 쇼핑몰 설정의 "카드 결제 (토스페이먼츠)"에서 켜고 클라이언트 키(`test_`/`live_`, 결제위젯 `…_gck_` 또는 API 개별 연동 `…_ck_`)와 결제 기다리는 시간(기본 30분)을 넣습니다. 시크릿 키는 서버 환경변수 `JAVASHOP_TOSS_SECRET_KEY`에만 두고(화면·DB에 없음), 두 키가 짝이 맞을 때만 주문서에 카드가 보입니다. 카드 주문은 "결제 대기"로 만들어져 결제 화면(`/shop/orders/{id}/pay`, 이 화면만 토스 스크립트를 허용)으로 가고, 토스에서 돌아오면(`/shop/pay/toss/success`) 회원·금액·주문 상태를 확인한 뒤 승인해 "결제 완료"가 됩니다. 기다리는 시간이 지난 주문은 취소되고 그 뒤에는 승인하지 않습니다(돈이 나가지 않음). 쇼핑몰의 취소와 반품·취소 환불은 토스에 결제 취소(부분 취소 포함)를 보내고, 카드 주문은 환불 계좌를 받지 않습니다. 결제 기록은 `shop_payments`(토스 주문 번호·결제 키·카드사·승인 번호·영수증 주소·취소 금액, 카드 번호는 없음). 앱 주문 응답의 `paymentMethod`(`BANK_TRANSFER`/`CARD`). 앱은 `GET /api/v1/shop/orders/{id}/pay`(클라이언트 키·토스 주문 번호·금액)로 자기 웹뷰에서 결제 창을 열고, 토스가 돌려준 결제 키를 `POST /api/v1/shop/orders/{id}/pay/confirm`으로 보내 승인받습니다(웹과 같은 확인).

받는 분 정보 보관: 주문이 끝난 날(완료·취소, `closed_at`)부터 쇼핑몰 설정 "받는 분 정보 보관"의 기간(`shop.address_keep_days`, 기본 90일, 30~1825일, 반품 신청 기간보다 길게)이 지나면 매일 새벽 받는 분·입금자 이름은 가운데를 `*`로, 휴대폰·주소·설치 요청·현금영수증 번호는 지웁니다(아직 발행하지 않은 번호는 발행한 뒤에; `masked_at`, 되돌릴 수 없음, 상태 기록·감사 로그 `SHOP_ORDER_MASK`). 처리 중인 반품·교환·취소가 있으면 끝날 때까지 기다립니다. 금액·상품 같은 주문 기록은 남고, 회원이 "다음 주문에도 쓰기"로 저장한 배송지는 그대로입니다. 회원·관리자 화면에는 "가림"으로 보이고, 앱 주문 응답에 `maskedAt`.

상품 후기·문의: 회원은 받은 상품(배송 완료된 택배, 설치가 끝난 상품, 완료된 주문)마다 별점 1~5개와 글로 후기를 한 번 쓰고 고치거나 지웁니다(주문 보기의 "후기 쓰기", `shop_reviews`, 산 옵션 이름도 남김). 상품 화면 탭(상품 설명·후기·문의)에 평균 별점과 후기가 보이고, 쓴 사람 닉네임은 가운데를 가립니다(김*매). 상품 문의는 상품 화면 "문의" 탭에서 남기고(비밀 문의는 쓴 회원과 쇼핑몰만 봄, 상품마다 답변 대기 5개까지, `shop_questions`), 답변은 그 화면과 "내 문의"(`/shop/my-questions`)에 보입니다. 쇼핑몰 관리 "상품 후기·문의"(`/shop-admin/shop-reviews`)에서 답변 대기 문의·모든 문의·후기·숨긴 후기를 보고 답하거나 숨깁니다(감사 로그). 회원이 완전히 지워지면 그 회원의 후기·문의도 지웁니다. 앱: `GET /shop/api/v1/products/{id}/reviews`·`/questions`(방문자도), `POST /api/v1/shop/products/{id}/questions`, `GET /api/v1/shop/orders/{id}/reviews`, `PUT /api/v1/shop/orders/{id}/items/{itemId}/review`, `DELETE /api/v1/shop/reviews/{id}`, `GET /api/v1/shop/my-questions`.

상품 옵션(영카트형): 상품 수정 페이지에서 선택 옵션(옵션 이름 3개까지, 값은 쉼표로; "조합 만들기"로 조합마다 추가 금액·재고·판매)과 추가 상품(이름·금액·재고)을 둡니다(`shop_product_options`). 선택 옵션이 있는 상품은 하나를 골라야 담기고, 상품 재고는 판매 중인 조합 재고의 합입니다. 상품 화면에서 여러 조합과 추가 상품을 수량과 함께 한 번에 담고, 장바구니·주문에는 "상품 (조합)", "추가 상품 (상품 추가 상품)"으로 남습니다. 주문하면 그 옵션 재고가 줄고, 취소·반품하면 돌아옵니다. 지운 옵션은 장바구니에서 빠집니다. 앱 API: 상품의 `options`(`groups`·`choices`·`extras`), 장바구니 담기의 `optionId`.

## 코어와 나누는 것

- 같이 쓰는 것: 로그인 계정, 관리자 2단계 인증, 감사 로그, 화면 규칙(CSP 등).
- 따로 두는 것: 쇼핑몰 설정(`shop_settings`), 배송지·연락처·환불 계좌 같은 쇼핑몰 개인정보(`shop_` 표에만), 쇼핑몰 약관·개인정보 동의, 쇼핑몰 관리자 권한. 사이트 관리자는 쇼핑몰 권한이 없으면 주문을 볼 수 없습니다.

## 폴더

```text
javashop/
├── src/main/java/com/javaboard/shop/     ← 쇼핑몰 코드(javaboard가 com.javaboard 아래를 찾으므로 따로 설정 없음)
├── src/main/resources/db/migration/      ← 쇼핑몰 마이그레이션 V2000__부터, 표 이름은 shop_로 시작
└── src/test/                             ← javaboard와 함께 띄우는 테스트(메모리 H2 DB)
```

## 빌드와 테스트

javaboard를 옆 폴더에 받습니다(다른 곳이면 환경변수 `JAVABOARD_DIR`). Java 25가 필요합니다.

```bash
git clone https://github.com/2cpukr/javaboard
git clone https://github.com/2cpukr/javashop
cd javashop
./gradlew build
```

javashop은 혼자 켜지는 jar를 만들지 않습니다. 사이트 저장소가 javaboard와 함께 넣어 한 jar로 빌드합니다.

## 사이트에 넣기

사이트 저장소(예: 2cpu-custom)의 `settings.gradle`에 `includeBuild('../javashop')`, `build.gradle`에 `implementation 'com.javaboard:javashop'`을 더합니다. 빼면 쇼핑몰이 없는 사이트가 됩니다. 커뮤니티가 필요 없는 쇼핑몰만의 사이트도 javaboard + javashop으로 빌드하고 게시판 기능을 쓰지 않으면 됩니다.

javaboard의 버전은 고정하지 않고 main을 씁니다. CI는 javaboard main과 함께 빌드하고 테스트합니다.

## 라이선스

Apache License 2.0([LICENSE](LICENSE)).
