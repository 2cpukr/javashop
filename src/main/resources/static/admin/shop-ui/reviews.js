"use strict";

// 상품 후기·문의: saves an answer to a question or a reply to a review, and hides or shows either again.
const request = window.adminApi.client("../api/admin/shop");

for (const row of document.querySelectorAll("li[data-id]")) {
    const path = `${row.dataset.kind}/${encodeURIComponent(row.dataset.id)}`;
    const form = row.querySelector(".feedback-form");
    const errors = row.querySelector(".feedback-errors");
    window.adminApi.saveForm(form, {
        errors,
        labels: { text: "답변" },
        send: () => request(`${path}/${row.dataset.kind === "questions" ? "answer" : "reply"}`, {
            method: "PUT",
            json: { text: form.elements.text.value }
        }),
        done: "답변을 저장했습니다."
    });
    const hide = row.querySelector(".hide-button");
    hide.addEventListener("click", async () => {
        hide.disabled = true;
        const hidden = hide.dataset.hidden === "true";
        try {
            await request(`${path}/hidden`, { method: "PUT", json: { hidden } });
            window.adminNotice.reloadWith(hidden ? "숨겼습니다." : "다시 보이게 했습니다.");
        } catch (error) {
            errors.hidden = false;
            window.adminApi.showErrors(errors, error);
            hide.disabled = false;
        }
    });
}
