"use strict";

// 쇼핑몰 로그: a member's or visitor's username and IP address are masked in the list; "개인정보 보기" reads that one row's. "오류 자세히" reads a stack trace.
const request = window.adminApi.client("../api/admin/shop/logs");

for (const button of document.querySelectorAll(".log-member")) {
    button.addEventListener("click", async () => {
        button.disabled = true;
        const row = button.closest("tr");
        try {
            const member = await request(`${encodeURIComponent(button.dataset.id)}/member`, { method: "POST" });
            row.querySelector(".log-username").textContent = member.username ?? "—";
            row.querySelector(".log-ip").textContent = member.ip ?? "—";
            button.remove();
        } catch (error) {
            button.textContent = error.message || "불러오지 못했습니다. 다시 눌러 보세요.";
            button.disabled = false;
        }
    });
}

for (const details of document.querySelectorAll(".log-trace")) {
    let loaded = false;
    details.addEventListener("toggle", async () => {
        if (!details.open || loaded) {
            return;
        }
        loaded = true;
        const text = details.querySelector("pre");
        try {
            text.textContent = (await request(`${encodeURIComponent(details.dataset.id)}/trace`)).trace;
        } catch (error) {
            loaded = false;
            text.textContent = "불러오지 못했습니다. 다시 펼쳐 보세요.";
        }
    });
}
