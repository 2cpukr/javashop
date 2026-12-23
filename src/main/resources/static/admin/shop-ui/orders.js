"use strict";

// The shop's orders screen: "보기" (the recipient, audited) with sending (parcels, the installation visit, history),
// the next step (입금 확인 and on) and cancelling.
const request = window.adminApi.client("../api/admin/shop/orders");

const infoDialog = document.querySelector("#info-dialog");
const infoErrors = document.querySelector("#info-errors");
const infoFields = document.querySelector("#info-fields");
const infoItems = document.querySelector("#info-items");
const deliveryBox = document.querySelector("#delivery-box");
const deliveryList = document.querySelector("#delivery-list");
const historyList = document.querySelector("#history-list");
const shipmentDialog = document.querySelector("#shipment-dialog");
const shipmentForm = shipmentDialog.querySelector("form");
const visitDialog = document.querySelector("#visit-dialog");
const visitForm = visitDialog.querySelector("form");
const won = value => `${Number(value).toLocaleString("ko-KR")}원`;
const button = "rounded-md border border-slate-300 bg-white px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50";
let current = null;
let changed = false;

function element(tag, className, text) {
    const node = document.createElement(tag);
    if (className) {
        node.className = className;
    }
    if (text !== undefined) {
        node.textContent = text;
    }
    return node;
}

function field(label, value) {
    const row = element("div", "flex gap-3");
    row.append(element("dt", "w-32 shrink-0 text-slate-500", label), element("dd", "flex-1 text-slate-900", value ?? "-"));
    infoFields.append(row);
}

// A card order's payment: how, the approval and Toss's receipt (opens Toss's page); "결제 대기" before it is paid.
function showPayment(payment) {
    if (!payment) {
        field("결제", "카드·간편결제 (결제 대기)");
        return;
    }
    const parts = [`${payment.method ?? "카드"}${payment.company ? ` (${payment.company})` : ""}`];
    if (payment.approvalNumber) {
        parts.push(`승인 ${payment.approvalNumber}`);
    }
    parts.push("토스페이먼츠");
    if (payment.canceledAmount > 0) {
        parts.push(`취소 ${won(payment.canceledAmount)}`);
    }
    field("결제", parts.join(" · "));
    if (payment.receiptUrl) {
        const link = element("a", "text-indigo-600 underline", "영수증 ↗");
        link.href = payment.receiptUrl;
        link.target = "_blank";
        link.rel = "noopener noreferrer";
        infoFields.lastElementChild.lastElementChild.append(" ", link);
    }
}

function badge(text, tone) {
    return element("span", `inline-flex items-center rounded-full px-2 py-0.5 text-xs font-medium ring-1 ring-inset ${tone}`, text);
}

// A row of the 배송·설치 box: a title, what is in it, a badge and its buttons.
function deliveryRow(title, detail, state, buttons) {
    const row = element("li", "flex flex-wrap items-center justify-between gap-3 px-4 py-3");
    const text = element("div", "min-w-0 flex-1");
    text.append(element("div", "font-medium text-slate-900", title), element("div", "text-slate-500", detail));
    const end = element("div", "flex items-center gap-2");
    end.append(state, ...buttons);
    row.append(text, end);
    deliveryList.append(row);
}

function action(label, run) {
    const node = element("button", button, label);
    node.type = "button";
    node.addEventListener("click", async () => {
        node.disabled = true;
        try {
            await run();
            changed = true;
            await load();
        } catch (error) {
            window.adminApi.showErrors(infoErrors, error);
            node.disabled = false;
        }
    });
    return node;
}

// 현금영수증: what the member asked for; the shop issues it (홈택스 etc.) after the deposit and marks it here.
function showReceipt(order) {
    const row = element("div", "flex gap-3");
    const value = element("dd", "flex flex-1 flex-wrap items-center gap-2 text-slate-900",
        `${order.cashReceipt} · ${order.cashReceiptNumber ?? "가림"}`);
    if (order.cashReceiptIssuedAt) {
        value.append(badge("발행함", "bg-emerald-50 text-emerald-700 ring-emerald-200"));
    } else if (order.status === "AWAITING_DEPOSIT" || order.status === "CANCELED") {
        value.append(badge(order.status === "CANCELED" ? "취소된 주문" : "입금 뒤 발행", "bg-slate-50 text-slate-600 ring-slate-200"));
    } else {
        const mark = action("발행함으로 표시", () => request(`${encodeURIComponent(order.id)}/cash-receipt`, { method: "POST" }));
        mark.dataset.manage = "";
        value.append(badge("발행 전", "bg-amber-50 text-amber-700 ring-amber-200"), mark);
    }
    row.append(element("dt", "w-32 shrink-0 text-slate-500", "현금영수증"), value);
    infoFields.append(row);
}

// 반품·교환·취소 requests: a row each with its amounts and the buttons for its next steps.
const returnsApi = window.adminApi.client("../api/admin/shop/returns");
const returnsBox = document.querySelector("#returns-box");
const returnsList = document.querySelector("#returns-list");
const returnTones = {
    REQUESTED: "bg-amber-50 text-amber-700 ring-amber-200", PICKING_UP: "bg-sky-50 text-sky-700 ring-sky-200",
    ARRIVED: "bg-violet-50 text-violet-700 ring-violet-200", REFUNDED: "bg-emerald-50 text-emerald-700 ring-emerald-200",
    EXCHANGED: "bg-emerald-50 text-emerald-700 ring-emerald-200", REJECTED: "bg-slate-50 text-slate-600 ring-slate-200"
};

function showReturns(order) {
    returnsList.replaceChildren();
    returnsBox.hidden = order.returns.length === 0;
    for (const asked of order.returns) {
        const parts = [asked.kindLabel];
        if (asked.items.length) {
            parts.push(asked.items.join(", "));
        }
        if (asked.reasonLabel) {
            parts.push(asked.reasonLabel);
        }
        const money = asked.refundAmount !== null ? `환불 ${won(asked.refundAmount)}`
            : asked.kind === "EXCHANGE" ? "" : `예상 환불 ${won(asked.expectedRefund)}`
                + (asked.returnShipping > 0 ? ` (반품 배송비 ${won(asked.returnShipping)})` : "");
        const details = [asked.detail ? `"${asked.detail}"` : "", money,
            asked.carrierName ? `회수 ${asked.carrierName} ${asked.invoice ?? ""}`.trim() : "",
            asked.rejectReason ? `거절 이유: ${asked.rejectReason}` : ""].filter(Boolean);
        const buttons = [];
        const step = (label, path) => action(label, () => returnsApi(`${asked.id}/${path}`, { method: "POST" }));
        if (asked.status === "REQUESTED" && asked.kind !== "CANCEL") {
            buttons.push(dialogButton("받기", () => openAccept(asked)));
        }
        if (asked.status === "REQUESTED" && asked.kind === "CANCEL") {
            buttons.push(dialogButton("환불 완료", () => openRefund(asked)));
        }
        if (asked.status === "PICKING_UP") {
            buttons.push(step("도착 확인", "arrived"));
        }
        if (asked.status === "ARRIVED" && asked.kind === "RETURN") {
            buttons.push(dialogButton("환불 완료", () => openRefund(asked)));
        }
        if (asked.status === "ARRIVED" && asked.kind === "EXCHANGE") {
            buttons.push(step("교환 끝", "exchanged"));
        }
        if (asked.status === "REQUESTED" || asked.status === "PICKING_UP") {
            buttons.push(dialogButton("거절", () => openReject(asked)));
        }
        for (const node of buttons) {
            node.dataset.manage = "";
        }
        const row = element("li", "flex flex-wrap items-center justify-between gap-3 px-4 py-3");
        const text = element("div", "min-w-0 flex-1");
        text.append(element("div", "font-medium text-slate-900", parts.join(" · ")),
            element("div", "text-slate-500", details.join(" · ")));
        const end = element("div", "flex items-center gap-2");
        end.append(badge(asked.statusLabel, returnTones[asked.status] ?? returnTones.REJECTED), ...buttons);
        row.append(text, end);
        returnsList.append(row);
    }
}

function dialogButton(label, open) {
    const node = element("button", button, label);
    node.type = "button";
    node.addEventListener("click", open);
    return node;
}

function showDelivery(order) {
    deliveryList.replaceChildren();
    const delivery = order.delivery;
    deliveryBox.hidden = !(order.deliverable || delivery.parcels.length || delivery.visit);
    document.querySelector("#open-shipment").hidden = !order.deliverable || delivery.unsent.length === 0;
    document.querySelector("#open-visit").hidden = !order.deliverable || !delivery.visit;
    document.querySelector("#info-partial").hidden = !(delivery.parcels.length && delivery.unsent.length);
    delivery.parcels.forEach((parcel, index) => {
        const buttons = [];
        if (parcel.trackingLink) {
            const link = element("a", button, "조회 ↗");
            link.href = parcel.trackingLink;
            link.target = "_blank";
            link.rel = "noopener noreferrer";
            buttons.push(link);
        }
        if (order.deliverable && !parcel.delivered) {
            buttons.push(action("배송 완료", () => request(`${current}/shipments/${parcel.id}/delivered`, { method: "POST" })));
        }
        if (order.deliverable) {
            const edit = element("button", button, "고치기");
            edit.type = "button";
            edit.addEventListener("click", () => openShipment(order, parcel));
            buttons.push(edit);
        }
        deliveryRow(`발송 ${index + 1} · ${parcel.carrier} ${parcel.invoice}`, parcel.items.join(", "),
            parcel.delivered ? badge("배송 완료", "bg-slate-100 text-slate-600 ring-slate-200")
                : badge("배송 중", "bg-sky-50 text-sky-700 ring-sky-200"), buttons);
    });
    const visit = delivery.visit;
    if (visit && visit.day) {
        const buttons = [];
        if (order.deliverable && !visit.installed) {
            buttons.push(action("설치 완료", () => request(`${current}/installed`, { method: "POST" })));
        }
        const when = `${visit.day.slice(5)}${visit.time ? ` ${visit.time}` : ""}`;
        deliveryRow(`설치 · ${when}${visit.technician ? ` · 기사 ${visit.technician}` : ""}`, visit.items.join(", "),
            visit.installed ? badge("설치 완료", "bg-slate-100 text-slate-600 ring-slate-200")
                : badge("방문 예정", "bg-violet-50 text-violet-700 ring-violet-200"), buttons);
    }
    if (delivery.unsent.length) {
        deliveryRow("아직 안 보냄", delivery.unsent.join(", "), badge("준비", "bg-slate-100 text-slate-600 ring-slate-200"), []);
    }
}

function showHistory(order) {
    historyList.replaceChildren();
    for (const line of order.history) {
        const row = element("li", "flex gap-3");
        row.append(element("span", "w-32 shrink-0 tabular-nums text-slate-500", line.when), element("span", "flex-1 text-slate-900", line.text), element("span", "text-slate-500", line.by ?? ""));
        historyList.append(row);
    }
}

async function load() {
    infoFields.replaceChildren();
    infoItems.replaceChildren();
    infoErrors.hidden = true;
    try {
        const order = await request(`${encodeURIComponent(current)}/info`, { method: "POST" });
        infoDialog.order = order;
        document.querySelector("#info-status").textContent = order.statusLabel;
        if (order.card) {
            showPayment(order.payment);
        } else {
            field("입금자명", order.depositorName);
        }
        field("받는 분", order.recipientName);
        if (order.maskedAt) {
            field("연락처", "가림");
            field("주소", "가림 (보관 기간이 지나 지웠어요)");
        } else {
            field("연락처", order.phone);
            field("주소", `(${order.postcode}) ${order.address1} ${order.address2 ?? ""}`.trim());
        }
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
        if (order.cashReceipt) {
            showReceipt(order);
        }
        for (const item of order.items) {
            const line = element("li", "flex justify-between gap-3 py-2");
            line.append(element("span", "", `${item.productName}${item.install ? " (설치까지)" : ""} × ${item.quantity}`),
                element("span", "tabular-nums", won((item.price + item.installFee) * item.quantity)));
            infoItems.append(line);
        }
        showDelivery(order);
        showReturns(order);
        showHistory(order);
    } catch (error) {
        window.adminApi.showErrors(infoErrors, error);
    }
}

for (const row of document.querySelectorAll(".order-info")) {
    row.addEventListener("click", () => {
        current = row.dataset.id;
        changed = false;
        document.querySelector("#info-title").textContent = `주문 ${current}`;
        document.querySelector("#info-status").textContent = "";
        deliveryBox.hidden = true;
        historyList.replaceChildren();
        infoDialog.showModal();
        load();
    });
}

// The list shows the old state until the page is read again.
infoDialog.addEventListener("close", () => {
    if (changed) {
        window.location.reload();
    }
});

let editing = null;

function openShipment(order, parcel) {
    editing = parcel ?? null;
    shipmentForm.reset();
    document.querySelector("#shipment-errors").hidden = true;
    document.querySelector("#shipment-title").textContent = parcel ? `발송 고치기 · 주문 ${order.id}` : `발송 추가 · 주문 ${order.id}`;
    const box = document.querySelector("#shipment-items");
    box.replaceChildren();
    for (const item of order.items.filter(one => !one.install && (one.unsent || (parcel && parcel.itemIds.includes(one.id))))) {
        const label = element("label", "flex items-center gap-2");
        const check = element("input", "h-4 w-4 rounded border-slate-300 text-indigo-600");
        check.type = "checkbox";
        check.name = "itemIds";
        check.value = item.id;
        check.checked = parcel ? parcel.itemIds.includes(item.id) : order.items.filter(one => one.unsent).length === 1;
        label.append(check, element("span", "", `${item.productName} × ${item.quantity}`));
        box.append(label);
    }
    const installed = order.items.filter(one => one.install).map(one => one.productName);
    const note = document.querySelector("#shipment-install-note");
    note.hidden = installed.length === 0;
    note.textContent = `설치 상품(${installed.join(", ")})은 "설치 일정"에서 정해요.`;
    if (parcel) {
        const carrier = [...shipmentForm.elements.carrierId.options].find(option => option.textContent === parcel.carrier);
        if (carrier) {
            shipmentForm.elements.carrierId.value = carrier.value;
        }
        shipmentForm.elements.invoice.value = parcel.invoice;
    }
    shipmentDialog.showModal();
}

document.querySelector("#open-shipment").addEventListener("click", () => openShipment(infoDialog.order, null));

shipmentForm.addEventListener("submit", async event => {
    event.preventDefault();
    const submit = document.querySelector("#shipment-submit");
    submit.disabled = true;
    try {
        const body = {
            carrierId: Number(shipmentForm.elements.carrierId.value) || null,
            invoice: shipmentForm.elements.invoice.value.trim(),
            itemIds: [...shipmentForm.querySelectorAll("input[name=itemIds]:checked")].map(check => Number(check.value))
        };
        await request(editing ? `${current}/shipments/${editing.id}` : `${current}/shipments`,
            { method: editing ? "PUT" : "POST", json: body });
        shipmentDialog.close();
        changed = true;
        await load();
    } catch (error) {
        window.adminApi.showErrors(document.querySelector("#shipment-errors"), error,
            { carrierId: "택배사", invoice: "송장 번호", itemIds: "보내는 상품" });
    } finally {
        submit.disabled = false;
    }
});

document.querySelector("#open-visit").addEventListener("click", () => {
    const order = infoDialog.order;
    visitForm.reset();
    document.querySelector("#visit-errors").hidden = true;
    document.querySelector("#visit-wish").textContent = order.installDate
        ? `회원이 고른 설치 희망일: ${order.installDate}${order.installRequest ? ` · ${order.installRequest}` : ""}` : "";
    const visit = order.delivery.visit;
    visitForm.elements.day.value = visit?.day ?? order.installDate ?? "";
    visitForm.elements.time.value = visit?.time ?? "";
    visitForm.elements.technician.value = visit?.technician ?? "";
    visitDialog.showModal();
});

visitForm.addEventListener("submit", async event => {
    event.preventDefault();
    const submit = document.querySelector("#visit-submit");
    submit.disabled = true;
    try {
        await request(`${current}/visit`, {
            method: "PUT",
            json: { day: visitForm.elements.day.value || null, time: visitForm.elements.time.value, technician: visitForm.elements.technician.value }
        });
        visitDialog.close();
        changed = true;
        await load();
    } catch (error) {
        window.adminApi.showErrors(document.querySelector("#visit-errors"), error, { day: "방문 날짜", time: "시간", technician: "기사 이름" });
    } finally {
        submit.disabled = false;
    }
});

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
const cardRefund = document.querySelector("#cancel-card");
for (const button of document.querySelectorAll(".order-cancel")) {
    button.addEventListener("click", () => {
        const paid = button.dataset.paid === "true";
        const card = button.dataset.card === "true";
        refund.hidden = !paid || card;
        cardRefund.hidden = !paid || !card;
    });
}

window.adminDialogs.confirmDelete({
    buttons: ".order-cancel",
    action: id => request(`${encodeURIComponent(id)}/cancel`, { method: "POST" }),
    doneMessage: name => `${name}을(를) 취소했습니다.`
});

// The 반품·교환 dialogs: 받기 (pickup carrier and invoice), 거절 (a reason the member sees), 환불 완료 (the amount sent).
let asking = null;

function decisionDialog(id, open, send, labels) {
    const dialog = document.querySelector(`#${id}-dialog`);
    const form = dialog.querySelector("form");
    const errors = document.querySelector(`#${id}-errors`);
    form.addEventListener("submit", async event => {
        event.preventDefault();
        const submit = document.querySelector(`#${id}-submit`);
        submit.disabled = true;
        try {
            await send(form);
            dialog.close();
            changed = true;
            await load();
        } catch (error) {
            window.adminApi.showErrors(errors, error, labels);
        } finally {
            submit.disabled = false;
        }
    });
    return asked => {
        asking = asked;
        form.reset();
        errors.hidden = true;
        open?.(form, asked);
        dialog.showModal();
    };
}

const openAccept = decisionDialog("return-accept", null, form => returnsApi(`${asking.id}/accept`, {
    method: "POST",
    json: { carrierId: form.elements.carrierId.value ? Number(form.elements.carrierId.value) : null, invoice: form.elements.invoice.value }
}), { carrierId: "회수 택배사", invoice: "회수 송장 번호" });

const openReject = decisionDialog("return-reject", null, form => returnsApi(`${asking.id}/reject`, {
    method: "POST", json: { reason: form.elements.reason.value }
}), { reason: "거절 이유" });

const accountText = document.querySelector("#return-refund-account");
const openRefund = decisionDialog("return-refund", (form, asked) => {
    const cancel = asked.kind === "CANCEL";
    document.querySelector("#return-refund-title").textContent = cancel ? "취소 요청 환불" : "환불 완료";
    document.querySelector("#return-refund-what").textContent = [asked.kindLabel, ...asked.items, asked.reasonLabel]
        .filter(Boolean).join(" · ") + (asked.memberPays ? " (반품 배송비 회원 부담)" : asked.reasonLabel ? " (쇼핑몰 부담)" : "");
    document.querySelector("#return-restock-row").hidden = cancel;
    document.querySelector("#return-refund-note").textContent = cancel
        ? "계좌로 보낸 뒤 저장하세요. 주문이 취소되고 재고·쿠폰이 돌아가요."
        : "계좌로 보낸 뒤 저장하세요. 회원의 주문에 \"환불했어요\"가 남아요.";
    form.elements.amount.value = asked.expectedRefund;
    accountText.textContent = asked.account ? "(가려 둠)" : "(지웠거나 없음)";
    document.querySelector("#return-account-show").hidden = !asked.account;
}, form => returnsApi(`${asking.id}/refund`, {
    method: "POST",
    json: { amount: form.elements.amount.value === "" ? null : Number(form.elements.amount.value), restock: form.elements.restock.checked }
}), { amount: "환불한 금액" });

document.querySelector("#return-account-show").addEventListener("click", async () => {
    try {
        const shown = await returnsApi(`${asking.id}/account`, { method: "POST" });
        accountText.textContent = shown.account;
    } catch (error) {
        window.adminApi.showErrors(document.querySelector("#return-refund-errors"), error);
    }
});
