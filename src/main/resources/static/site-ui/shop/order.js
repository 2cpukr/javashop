"use strict";

// The order form: as the postcode or a coupon changes, asks the shop for the totals (nothing is saved) and shows
// them, the extra shipping fee of the address's region and why a coupon cannot be used.
(() => {
    const form = document.querySelector("#order-form");
    if (!form) {
        return;
    }
    const won = value => `${Number(value).toLocaleString("ko-KR")}원`;
    const sum = name => document.querySelector(`[data-sum="${name}"]`);
    const hint = document.querySelector("#extra-hint");
    const couponError = document.querySelector("#coupon-error");
    let asked = 0;

    function show(price) {
        sum("goods").textContent = won(price.goods);
        if (sum("installation")) {
            sum("installation").textContent = won(price.installation);
        }
        sum("shipping").textContent = won(price.shipping);
        sum("shippingFee").hidden = !price.freeShipping;
        document.querySelector('[data-row="extra"]').hidden = price.extraShipping === 0;
        sum("extraShipping").textContent = won(price.extraShipping);
        sum("extraRegion").textContent = price.extraRegion ? ` (${price.extraRegion})` : "";
        document.querySelector('[data-row="discount"]').hidden = price.discount === 0;
        sum("discount").textContent = `-${won(price.discount)}`;
        sum("total").textContent = won(price.total);
        hint.hidden = price.extraShipping === 0;
        hint.textContent = price.extraShipping === 0 ? "" : `${price.extraRegion} 지역이라 추가 배송비 ${won(price.extraShipping)}이 붙어요.`;
        if (couponError) {
            couponError.hidden = !price.error;
            couponError.textContent = price.error ?? "";
        }
    }

    async function refresh() {
        const mine = ++asked;
        try {
            const response = await fetch(form.dataset.price, {
                method: "POST", body: new FormData(form), credentials: "same-origin",
                headers: { Accept: "application/json" }
            });
            if (response.ok && mine === asked) {
                show(await response.json());
            }
        } catch (error) {
            // The order is priced again when it is placed; the form keeps the last totals.
        }
    }

    form.elements.postcode.addEventListener("change", refresh);
    form.elements.postcode.addEventListener("input", () => {
        if (/^[0-9]{5}$/.test(form.elements.postcode.value.trim())) {
            refresh();
        }
    });
    for (const select of form.querySelectorAll("#coupon-box select")) {
        select.addEventListener("change", refresh);
    }
})();
