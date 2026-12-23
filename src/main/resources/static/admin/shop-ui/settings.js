"use strict";

// The shop's settings screen, saved with PUT /api/admin/shop/settings, its regions with an extra shipping fee and its carriers.
const request = window.adminApi.client("../api/admin/shop/settings");
const regions = window.adminApi.client("../api/admin/shop/shipping-regions");
const carriers = window.adminApi.client("../api/admin/shop/carriers");
const form = document.querySelector("#shop-settings-form");
const number = field => field.value.trim() === "" ? null : Number(field.value);

window.adminApi.saveForm(form, {
    errors: document.querySelector("#shop-settings-errors"),
    labels: {
        name: "쇼핑몰 이름", bankAccount: "입금 계좌", depositDays: "입금 기한", freeShippingOver: "무료 배송 기준 금액",
        signupAmount: "가입 쿠폰 할인 금액", signupMinOrder: "가입 쿠폰 최소 주문 금액", signupDays: "가입 쿠폰 쓸 수 있는 날"
    },
    send: () => request("", {
        method: "PUT",
        json: {
            name: form.elements.name.value,
            bankAccount: form.elements.bankAccount.value,
            depositDays: number(form.elements.depositDays),
            freeShippingOver: number(form.elements.freeShippingOver),
            signupCoupon: form.querySelector('input[name="signupCoupon"]:checked')?.value === "true",
            signupAmount: number(form.elements.signupAmount),
            signupMinOrder: number(form.elements.signupMinOrder),
            signupDays: number(form.elements.signupDays)
        }
    }),
    done: "쇼핑몰 설정을 저장했습니다."
});

const footer = document.querySelector("#footer-form");
window.adminApi.saveForm(footer, {
    errors: document.querySelector("#footer-errors"),
    labels: { top: "맨 윗줄", links: "링크", text: "글자" },
    send: () => request("footer", {
        method: "PUT",
        json: { top: footer.elements.top.value, links: footer.elements.links.value, text: footer.elements.text.value }
    }),
    done: "바닥글을 저장했습니다."
});

const returnsForm = document.querySelector("#returns-form");
window.adminApi.saveForm(returnsForm, {
    errors: document.querySelector("#returns-errors"),
    labels: { days: "신청 기간", shipping: "반품 배송비", address: "돌려보낼 주소", guide: "안내" },
    send: () => request("returns", {
        method: "PUT",
        json: {
            days: number(returnsForm.elements.days), shipping: number(returnsForm.elements.shipping),
            address: returnsForm.elements.address.value, guide: returnsForm.elements.guide.value
        }
    }),
    done: "반품·교환·환불 기준을 저장했습니다."
});

const keepForm = document.querySelector("#keep-form");
window.adminApi.saveForm(keepForm, {
    errors: document.querySelector("#keep-errors"),
    labels: { days: "보관 기간" },
    send: () => request("address-keep", { method: "PUT", json: { days: number(keepForm.elements.days) } }),
    done: "받는 분 정보 보관 기간을 저장했습니다."
});

const logForm = document.querySelector("#log-form");
window.adminApi.saveForm(logForm, {
    errors: document.querySelector("#log-errors"),
    labels: { general: "일반 로그", security: "보안 로그", commerce: "상거래 로그" },
    send: () => request("log-keep", {
        method: "PUT",
        json: {
            general: number(logForm.elements.general), security: number(logForm.elements.security),
            commerce: number(logForm.elements.commerce)
        }
    }),
    done: "쇼핑몰 로그 보관 기간을 저장했습니다."
});

const paymentForm = document.querySelector("#payment-form");
window.adminApi.saveForm(paymentForm, {
    errors: document.querySelector("#payment-errors"),
    labels: { clientKey: "클라이언트 키", waitMinutes: "결제 기다리는 시간" },
    send: () => request("payment", {
        method: "PUT",
        json: {
            enabled: paymentForm.elements.enabled.checked, clientKey: paymentForm.elements.clientKey.value,
            waitMinutes: number(paymentForm.elements.waitMinutes)
        }
    }),
    done: "카드 결제 설정을 저장했습니다. 시크릿 키와 짝이 맞는지는 화면을 새로 열면 보여요."
});

window.adminDialogs.editor({
    dialog: document.querySelector("#region-dialog"),
    title: document.querySelector("#region-title"),
    titles: { create: "지역 추가", edit: "지역 수정" },
    createButton: "#open-create",
    editButtons: ".edit-region",
    errors: document.querySelector("#region-errors"),
    submit: document.querySelector("#region-submit"),
    labels: { name: "지역 이름", zipFrom: "우편번호 시작", zipTo: "우편번호 끝", fee: "추가 금액" },
    fill(fields, data) {
        if (data) {
            fields.name.value = data.name;
            fields.zipFrom.value = data.zipFrom;
            fields.zipTo.value = data.zipTo;
            fields.fee.value = data.fee;
        }
    },
    save: (id, fields) => regions(id ? encodeURIComponent(id) : "", {
        method: id ? "PUT" : "POST",
        json: { name: fields.name.value, zipFrom: fields.zipFrom.value.trim(), zipTo: fields.zipTo.value.trim(), fee: number(fields.fee) }
    }),
    doneMessage: (fields, adding) => `지역 "${fields.name.value.trim()}"을(를) ${adding ? "추가" : "저장"}했습니다.`
});

window.adminDialogs.confirmDelete({
    buttons: ".delete-region",
    action: id => regions(encodeURIComponent(id), { method: "DELETE" }),
    doneMessage: name => `지역 "${name}"을(를) 지웠습니다.`
});

window.adminDialogs.editor({
    dialog: document.querySelector("#carrier-dialog"),
    title: document.querySelector("#carrier-title"),
    titles: { create: "택배사 추가", edit: "택배사 수정" },
    createButton: "#open-carrier",
    editButtons: ".edit-carrier",
    errors: document.querySelector("#carrier-errors"),
    submit: document.querySelector("#carrier-submit"),
    labels: { name: "이름", trackingUrl: "조회 주소" },
    fill(fields, data) {
        if (data) {
            fields.name.value = data.name;
            fields.trackingUrl.value = data.trackingUrl ?? "";
        }
    },
    save: (id, fields) => carriers(id ? encodeURIComponent(id) : "", {
        method: id ? "PUT" : "POST",
        json: { name: fields.name.value, trackingUrl: fields.trackingUrl.value.trim() }
    }),
    doneMessage: (fields, adding) => `택배사 "${fields.name.value.trim()}"을(를) ${adding ? "추가" : "저장"}했습니다.`
});

window.adminDialogs.confirmEach({
    buttons: ".delete-carrier",
    dialog: document.querySelector("#carrier-delete-dialog"),
    name: document.querySelector("#carrier-delete-name"),
    nameKey: "name",
    errors: document.querySelector("#carrier-delete-errors"),
    confirm: document.querySelector("#carrier-delete-confirm"),
    action: id => carriers(encodeURIComponent(id), { method: "DELETE" }),
    doneMessage: name => `택배사 "${name}"을(를) 지웠습니다.`
});

window.adminApi.moveButtons(carriers, { buttons: ".carrier-row .move-item", row: ".carrier-row", path: id => `${id}/place` });
