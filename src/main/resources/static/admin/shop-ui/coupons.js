"use strict";

// The shop's coupons screen: issue a coupon (one member or every member) or put one in the coupon zone (with a
// picture), change its name and dates, and delete it. The discount is set when it is made.
const request = window.adminApi.client("../api/admin/shop/coupons");
const dialog = document.querySelector("#coupon-dialog");
const form = dialog.querySelector("form");
const errors = document.querySelector("#coupon-errors");
const summary = document.querySelector("#coupon-summary");
const zone = form.dataset.source === "ZONE";
const labels = {
    name: "쿠폰 이름", username: "받는 회원", kind: "쿠폰 종류", targetId: "할인할 곳", rate: "할인 방식",
    amount: "할인", maxDiscount: "최대 할인 금액", roundUnit: "버림 단위", minOrder: "최소 주문 금액",
    startsOn: "시작일", endsOn: "끝나는 날", validDays: "받은 뒤 쓸 수 있는 날", imageId: "쿠폰 그림"
};
const fieldsOf = () => form.elements;
const checked = name => form.querySelector(`input[name="${name}"]:checked`)?.value;
const number = field => field.value.trim() === "" ? null : Number(field.value);

/** Shows the fields of the chosen kind, discount and receiver. */
function sync() {
    const kind = checked("kind");
    const fields = fieldsOf();
    form.querySelector(".target-product").hidden = kind !== "PRODUCT";
    form.querySelector(".target-category").hidden = kind !== "CATEGORY";
    const shipping = kind === "SHIPPING";
    if (shipping) {
        form.querySelector('input[name="rate"][value="false"]').checked = true;
    }
    form.querySelector('input[name="rate"][value="true"]').disabled = shipping;
    form.querySelector(".shipping-note").hidden = !shipping;
    const rate = checked("rate") === "true";
    form.querySelectorAll(".rate-only").forEach(element => { element.hidden = !rate; });
    form.querySelector(".amount-label").textContent = rate ? "할인 비율(%)" : "할인 금액(원)";
    if (fields.username) {
        fields.username.disabled = checked("whom") === "all";
    }
}
form.addEventListener("change", sync);

let showImage = () => {};
if (zone) {
    const upload = window.adminApi.client(form.dataset.upload);
    const removeButton = document.querySelector("#image-remove");
    const show = window.adminApi.imageUpload({
        input: fieldsOf().imageUpload,
        nameField: fieldsOf().imageId,
        preview: document.querySelector("#image-preview"),
        status: document.querySelector("#image-status"),
        upload: async body => {
            const answer = await upload("", { method: "POST", body });
            fieldsOf().removeImage.value = "false";
            removeButton.hidden = false;
            return { imageFile: String(answer.id), url: form.dataset.upload + "/" + answer.id };
        },
        errors,
        labels
    });
    showImage = url => { show(url); removeButton.hidden = !url; };
    removeButton.addEventListener("click", () => {
        fieldsOf().imageId.value = "";
        fieldsOf().removeImage.value = "true";
        fieldsOf().imageUpload.value = "";
        showImage("");
    });
}

window.adminDialogs.editor({
    dialog,
    title: document.querySelector("#coupon-title"),
    titles: zone ? { create: "쿠폰존에 올리기", edit: "쿠폰존 쿠폰 수정" } : { create: "쿠폰 발행", edit: "발행한 쿠폰 수정" },
    createButton: "#open-create",
    editButtons: ".edit-coupon",
    errors,
    submit: document.querySelector("#coupon-submit"),
    labels,
    fill(fields, data) {
        const editing = Boolean(data);
        form.querySelectorAll(".discount-only").forEach(element => {
            element.hidden = editing;
            element.querySelectorAll("input, select").forEach(field => { field.disabled = editing; });
        });
        summary.hidden = !editing;
        summary.textContent = editing ? `${data.summary} (할인과 받는 회원은 바꿀 수 없습니다)` : "";
        if (zone) {
            fields.imageId.value = "";
            fields.removeImage.value = "false";
            showImage(data?.imageUrl ?? "");
        }
        if (editing) {
            fields.name.value = data.name;
            fields.startsOn.value = data.startsOn ?? "";
            fields.endsOn.value = data.endsOn ?? "";
            if (fields.validDays) {
                fields.validDays.value = data.validDays ?? "";
            }
        } else {
            sync();
            if (fields.validDays) {
                fields.validDays.value = "30";
            }
        }
    },
    save(id, fields) {
        const kind = checked("kind");
        const body = {
            source: zone ? "ZONE" : "ISSUE",
            name: fields.name.value,
            kind,
            targetId: kind === "PRODUCT" ? number(fields.productId) : kind === "CATEGORY" ? number(fields.categoryId) : null,
            rate: checked("rate") === "true",
            amount: number(fields.amount),
            maxDiscount: number(fields.maxDiscount),
            roundUnit: number(fields.roundUnit),
            minOrder: number(fields.minOrder),
            username: !zone && checked("whom") === "one" ? fields.username.value.trim() : null,
            startsOn: fields.startsOn.value || null,
            endsOn: fields.endsOn.value || null,
            validDays: fields.validDays ? number(fields.validDays) : null,
            imageId: fields.imageId ? number(fields.imageId) : null,
            removeImage: fields.removeImage ? fields.removeImage.value === "true" : false
        };
        if (!zone && !id && checked("whom") === "one" && !body.username) {
            const error = new Error("받는 회원의 아이디를 입력해 주세요.");
            error.fields = [];
            return Promise.reject(error);
        }
        return request(id ? encodeURIComponent(id) : "", { method: id ? "PUT" : "POST", json: body });
    },
    doneMessage: (fields, adding) => `쿠폰 "${fields.name.value.trim()}"을(를) ${adding ? (zone ? "쿠폰존에 올렸" : "발행했") : "저장했"}습니다.`
});

window.adminDialogs.confirmDelete({
    buttons: ".delete-coupon",
    action: id => request(encodeURIComponent(id), { method: "DELETE" }),
    doneMessage: name => `쿠폰 "${name}"을(를) 지웠습니다.`
});
