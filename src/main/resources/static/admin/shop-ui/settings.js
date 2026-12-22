"use strict";

// The shop's settings screen, saved with PUT /api/admin/shop/settings.
const request = window.adminApi.client("../api/admin/shop/settings");
const form = document.querySelector("#shop-settings-form");

window.adminApi.saveForm(form, {
    errors: document.querySelector("#shop-settings-errors"),
    labels: { name: "쇼핑몰 이름", bankAccount: "입금 계좌", depositDays: "입금 기한" },
    send: () => request("", {
        method: "PUT",
        json: {
            name: form.elements.name.value,
            bankAccount: form.elements.bankAccount.value,
            depositDays: form.elements.depositDays.value.trim() === "" ? null : Number(form.elements.depositDays.value)
        }
    }),
    done: "쇼핑몰 설정을 저장했습니다."
});
