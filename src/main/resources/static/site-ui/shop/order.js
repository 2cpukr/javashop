"use strict";

// The order form: as the postcode or a coupon changes, asks the shop for the totals (nothing is saved) and shows
// them, the extra shipping fee of the address's region and why a coupon cannot be used.
(() => {
    const form = document.querySelector("#order-form");
    if (!form) {
        return;
    }
    const won = window.shopTotals.won;
    const hint = document.querySelector("#extra-hint");
    const couponError = document.querySelector("#coupon-error");
    let asked = 0;

    function show(price) {
        window.shopTotals.show(price);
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

    // 현금영수증: the number box shows with a kind, labelled for it.
    const numberBox = document.querySelector("#receipt-number");
    for (const radio of form.querySelectorAll('input[name="cashReceipt"]')) {
        radio.addEventListener("change", () => {
            numberBox.hidden = !radio.value;
            if (radio.value) {
                document.querySelector("#receipt-number-label").textContent = `${radio.dataset.number} *`;
            }
        });
    }

    // 결제 방법: 카드 hides the depositor and 현금영수증 (disabled, so they are neither checked nor sent).
    const bankFields = document.querySelector("#bank-fields");
    const cardNote = document.querySelector("#card-note");
    const submit = document.querySelector("#order-submit");
    function showPayment() {
        const card = form.querySelector('input[name="payment"]:checked')?.value === "CARD";
        bankFields.hidden = card;
        for (const field of bankFields.querySelectorAll("input")) {
            field.disabled = card;
        }
        if (cardNote) {
            cardNote.hidden = !card;
        }
        submit.textContent = card ? "결제하기" : "주문하기";
    }
    for (const radio of form.querySelectorAll('input[name="payment"]')) {
        radio.addEventListener("change", showPayment);
    }
    showPayment();

    // "우편번호 찾기": Kakao's postcode service (its own window). Its script loads on the first press; the page's
    // Content-Security-Policy allows that host on this page only. Typing the address stays possible.
    const POSTCODE_SCRIPT = "https://t1.kakaocdn.net/mapjsapi/bundle/postcode/prod/postcode.v2.js";
    const search = document.querySelector("#postcode-search");
    let loading = null;

    function postcodeScript() {
        if (!loading) {
            loading = new Promise((resolve, reject) => {
                const script = document.createElement("script");
                script.src = POSTCODE_SCRIPT;
                script.onload = resolve;
                script.onerror = () => {
                    loading = null;
                    reject(new Error("postcode script"));
                };
                document.head.append(script);
            });
        }
        return loading;
    }

    search.hidden = false;
    document.querySelector("#postcode-note").hidden = false;
    search.addEventListener("click", async () => {
        try {
            await postcodeScript();
        } catch (error) {
            search.textContent = "찾기를 열 수 없어요. 직접 입력해 주세요";
            return;
        }
        new window.daum.Postcode({
            oncomplete: data => {
                const road = data.userSelectedType !== "J";
                let address = road ? data.roadAddress : data.jibunAddress;
                const extra = [data.bname && /[동로가]$/.test(data.bname) ? data.bname : "",
                    data.apartment === "Y" ? data.buildingName : ""].filter(Boolean).join(", ");
                if (road && extra) {
                    address += ` (${extra})`;
                }
                form.elements.postcode.value = data.zonecode;
                form.elements.address1.value = address;
                form.elements.address2.focus();
                refresh();
            }
        }).open();
    });
})();
