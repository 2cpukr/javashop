"use strict";

// The shop's categories screen: add, rename, ▲▼ (saved at once) and delete one without products.
const request = window.adminApi.client("../api/admin/shop/categories");

window.adminDialogs.editor({
    dialog: document.querySelector("#category-dialog"),
    title: document.querySelector("#category-title"),
    titles: { create: "분류 추가", edit: "분류 이름 바꾸기" },
    createButton: "#open-create",
    editButtons: ".edit-category",
    errors: document.querySelector("#category-errors"),
    submit: document.querySelector("#category-submit"),
    labels: { name: "이름" },
    fill(fields, data) {
        if (data) {
            fields.name.value = data.name;
        }
    },
    save: (id, fields) => request(id ? encodeURIComponent(id) : "", {
        method: id ? "PUT" : "POST",
        json: { name: fields.name.value }
    }),
    doneMessage: (fields, adding) => `분류 "${fields.name.value.trim()}"을(를) ${adding ? "추가" : "저장"}했습니다.`
});

window.adminApi.moveButtons(request, { buttons: ".category-row .move-item", row: ".category-row", path: id => `${id}/place` });

window.adminDialogs.confirmDelete({
    buttons: ".delete-category",
    action: id => request(encodeURIComponent(id), { method: "DELETE" }),
    doneMessage: name => `분류 "${name}"을(를) 지웠습니다.`
});
