"use strict";

// The product page (admin/shop/product-edit.html): photos are uploaded at once and kept in the order shown, the
// description is javaboard's web editor (site-ui/editor.js fills contentDoc and content on submit, before this
// script sends the form as JSON).
const form = document.querySelector("#product-form");
const request = window.adminApi.client(form.dataset.api);
const errors = document.querySelector("#product-errors");
const submit = document.querySelector("#product-submit");
const photos = document.querySelector("#photos");
const photoFile = document.querySelector("#photo-file");
const photoNotice = document.querySelector("#photo-notice");
const template = document.querySelector("#photo-template");
const maxPhotos = Number(form.dataset.maxPhotos);
const labels = { categoryId: "분류", name: "이름", price: "가격", shippingFee: "배송비", stock: "재고",
    installFee: "설치비", content: "설명", photoIds: "사진" };

const number = value => value.trim() === "" ? null : Number(value);

function syncInstall() {
    form.elements.installFee.disabled = !form.elements.installAvailable.checked;
}

function tell(message) {
    photoNotice.textContent = message;
    photoNotice.hidden = !message;
}

photos.addEventListener("click", event => {
    const item = event.target.closest(".photo-item");
    if (!item) {
        return;
    }
    if (event.target.closest(".photo-left") && item.previousElementSibling) {
        item.previousElementSibling.before(item);
    } else if (event.target.closest(".photo-right") && item.nextElementSibling) {
        item.nextElementSibling.after(item);
    } else if (event.target.closest(".photo-remove")) {
        item.remove();
    }
});

photoFile.addEventListener("change", async () => {
    tell("");
    for (const file of photoFile.files) {
        if (photos.children.length >= maxPhotos) {
            tell(`사진은 ${maxPhotos}장까지 올릴 수 있습니다.`);
            break;
        }
        const body = new FormData();
        body.append("file", file);
        body.append("_csrf", form.elements._csrf.value);
        try {
            const response = await fetch(form.dataset.upload, {
                method: "POST", body, credentials: "same-origin", headers: { Accept: "application/json" }
            });
            const answer = await response.json().catch(() => ({}));
            if (!response.ok) {
                tell(`${file.name}: ${answer.detail ?? (response.status === 413 ? "파일이 너무 큽니다." : "올리지 못했습니다.")}`);
                continue;
            }
            const item = template.content.firstElementChild.cloneNode(true);
            item.dataset.id = answer.id;
            item.querySelector("img").src = form.dataset.upload + "/" + answer.id; // at this door and secret path
            photos.append(item);
        } catch (error) {
            tell(window.adminApi.connectionError);
        }
    }
    photoFile.value = "";
});

form.elements.installAvailable.addEventListener("change", syncInstall);
syncInstall();

form.addEventListener("submit", async event => {
    event.preventDefault();
    const fields = form.elements;
    const id = form.dataset.id;
    submit.disabled = true;
    try {
        const saved = await request(id ? encodeURIComponent(id) : "", {
            method: id ? "PUT" : "POST",
            json: {
                categoryId: number(fields.categoryId.value),
                name: fields.name.value,
                price: number(fields.price.value),
                shippingFee: number(fields.shippingFee.value),
                stock: number(fields.stock.value),
                installAvailable: fields.installAvailable.checked,
                installFee: fields.installAvailable.checked ? number(fields.installFee.value) : null,
                visible: fields.visible.value === "true",
                content: fields.content.value,
                contentDoc: fields.contentDoc?.value ?? null,
                photoIds: [...photos.querySelectorAll(".photo-item")].map(item => Number(item.dataset.id))
            }
        });
        window.adminNotice.goWith(form.dataset.list, `상품 "${saved.name}"을(를) 저장했습니다.`);
    } catch (error) {
        window.adminApi.showErrors(errors, error, labels);
        submit.disabled = false;
    }
});
