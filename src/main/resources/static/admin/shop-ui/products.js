"use strict";

// The shop's products screen: one dialog adds a product or, after reading it (with its description), changes it.
const request = window.adminApi.client("../api/admin/shop/products");

const dialog = document.querySelector("#product-dialog");
const form = document.querySelector("#product-form");
const title = document.querySelector("#product-title");
const errors = document.querySelector("#product-errors");
const submit = document.querySelector("#product-submit");
const labels = { categoryId: "분류", name: "이름", price: "가격", shippingFee: "배송비", stock: "재고",
    installFee: "설치비", description: "설명" };
let targetId = null;

const number = value => value.trim() === "" ? null : Number(value);

function syncInstall() {
    form.elements.installFee.disabled = !form.elements.installAvailable.checked;
}

function open(product) {
    targetId = product ? product.id : null;
    form.reset();
    errors.hidden = true;
    title.textContent = product ? "상품 수정" : "상품 추가";
    if (product) {
        const fields = form.elements;
        fields.categoryId.value = product.categoryId ?? "";
        fields.name.value = product.name;
        fields.price.value = product.price;
        fields.shippingFee.value = product.shippingFee;
        fields.stock.value = product.stock;
        fields.installAvailable.checked = product.installAvailable;
        fields.installFee.value = product.installAvailable ? product.installFee : "";
        fields.visible.value = String(product.visible);
        fields.description.value = product.description;
    }
    syncInstall();
    dialog.showModal();
}

form.elements.installAvailable.addEventListener("change", syncInstall);
document.querySelector("#open-create")?.addEventListener("click", () => open(null));
for (const button of document.querySelectorAll(".edit-product")) {
    button.addEventListener("click", async () => {
        try {
            open(await request(encodeURIComponent(button.dataset.id)));
        } catch (error) {
            window.alert(error.status ? error.message : window.adminApi.connectionError);
        }
    });
}

form.addEventListener("submit", async event => {
    event.preventDefault();
    const fields = form.elements;
    submit.disabled = true;
    try {
        const saved = await request(targetId ? encodeURIComponent(targetId) : "", {
            method: targetId ? "PUT" : "POST",
            json: {
                categoryId: number(fields.categoryId.value),
                name: fields.name.value,
                price: number(fields.price.value),
                shippingFee: number(fields.shippingFee.value),
                stock: number(fields.stock.value),
                installAvailable: fields.installAvailable.checked,
                installFee: fields.installAvailable.checked ? number(fields.installFee.value) : null,
                visible: fields.visible.value === "true",
                description: fields.description.value
            }
        });
        window.adminNotice.reloadWith(`상품 "${saved.name}"을(를) ${targetId ? "수정" : "추가"}했습니다.`);
    } catch (error) {
        window.adminApi.showErrors(errors, error, labels);
    } finally {
        submit.disabled = false;
    }
});
