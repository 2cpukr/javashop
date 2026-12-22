"use strict";

// The shop's orders screen: "보기" (the recipient, audited), the next step (입금 확인 and on) and cancelling.
const request = window.adminApi.client("../api/admin/shop/orders");

const infoDialog = document.querySelector("#info-dialog");
const infoErrors = document.querySelector("#info-errors");
const infoFields = document.querySelector("#info-fields");
const infoItems = document.querySelector("#info-items");
const won = value => `${Number(value).toLocaleString("ko-KR")}원`;

function field(label, value) {
    const row = document.createElement("div");
    row.className = "flex gap-3";
    const term = document.createElement("dt");
    term.className = "w-32 shrink-0 text-slate-500";
    term.textContent = label;
    const detail = document.createElement("dd");
    detail.className = "flex-1 text-slate-900";
    detail.textContent = value ?? "-";
    row.append(term, detail);
    infoFields.append(row);
}

for (const button of document.querySelectorAll(".order-info")) {
    button.addEventListener("click", async () => {
        infoFields.replaceChildren();
        infoItems.replaceChildren();
        infoErrors.hidden = true;
        document.querySelector("#info-title").textContent = `주문 ${button.dataset.id}`;
        infoDialog.showModal();
        try {
            const order = await request(`${encodeURIComponent(button.dataset.id)}/info`, { method: "POST" });
            field("상태", order.statusLabel);
            field("입금자명", order.depositorName);
            field("받는 분", order.recipientName);
            field("연락처", order.phone);
            field("주소", `(${order.postcode}) ${order.address1} ${order.address2 ?? ""}`.trim());
            if (order.installDate) {
                field("설치 희망일", order.installDate);
                field("설치 요청", order.installRequest);
            }
            const parts = [`상품 ${won(order.goodsTotal)}`, `설치 ${won(order.installTotal)}`, `배송 ${won(order.shippingTotal)}`];
            if (order.extraShipping > 0) {
                parts.push(`추가 배송 ${won(order.extraShipping)}(${order.extraShippingRegion ?? ""})`);
            }
            if (order.discountTotal > 0) {
                parts.push(`쿠폰 -${won(order.discountTotal)}`);
            }
            field("합계", `${won(order.total)} (${parts.join(" · ")})`);
            for (const item of order.items) {
                const line = document.createElement("li");
                line.className = "flex justify-between gap-3 py-2";
                const name = document.createElement("span");
                name.textContent = `${item.productName}${item.install ? " (설치까지)" : ""} × ${item.quantity}`;
                const price = document.createElement("span");
                price.className = "tabular-nums";
                price.textContent = won((item.price + item.installFee) * item.quantity);
                line.append(name, price);
                infoItems.append(line);
            }
        } catch (error) {
            window.adminApi.showErrors(infoErrors, error);
        }
    });
}

window.adminDialogs.confirmEach({
    buttons: ".order-next",
    dialog: document.querySelector("#next-dialog"),
    name: document.querySelector("#next-name"),
    nameKey: "summary",
    errors: document.querySelector("#next-errors"),
    confirm: document.querySelector("#next-confirm"),
    action: id => request(`${encodeURIComponent(id)}/status`, {
        method: "PUT",
        json: { status: document.querySelector(`.order-next[data-id="${CSS.escape(id)}"]`).dataset.status }
    }),
    doneMessage: summary => `${summary}(으)로 바꿨습니다.`
});

const refund = document.querySelector("#cancel-refund");
for (const button of document.querySelectorAll(".order-cancel")) {
    button.addEventListener("click", () => {
        refund.hidden = button.dataset.paid !== "true";
    });
}

window.adminDialogs.confirmDelete({
    buttons: ".order-cancel",
    action: id => request(`${encodeURIComponent(id)}/cancel`, { method: "POST" }),
    doneMessage: name => `${name}을(를) 취소했습니다.`
});
