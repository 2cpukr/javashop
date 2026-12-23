// The pay page: loads 토스페이먼츠' script (allowed on this page only), then either draws its payment widget (a 결제위젯
// key) or opens its payment window on the button (an API key). Toss sends the member back to the success or fail page,
// where the shop approves the payment.
(() => {
    const box = document.querySelector("#shop-pay");
    if (!box) {
        return;
    }
    const data = box.dataset;
    const button = document.querySelector("#pay-button");
    const error = document.querySelector("#pay-error");
    const amount = { currency: "KRW", value: Number(data.amount) };
    const request = {
        orderId: data.orderId,
        orderName: data.orderName,
        successUrl: location.origin + data.success,
        failUrl: location.origin + data.fail,
    };

    function show(message) {
        error.textContent = message;
        error.hidden = false;
    }

    function failed(reason) {
        if (reason?.code === "USER_CANCEL" || reason?.code === "PAY_PROCESS_CANCELED") {
            return;
        }
        show(reason?.message ?? "결제를 끝내지 못했어요. 다시 해 주세요.");
    }

    function script() {
        return new Promise((resolve, reject) => {
            const tag = document.createElement("script");
            tag.src = data.script;
            tag.onload = resolve;
            tag.onerror = reject;
            document.head.append(tag);
        });
    }

    script().then(async () => {
        const toss = window.TossPayments(data.clientKey);
        const customerKey = window.TossPayments.ANONYMOUS;
        if (data.widget === "true") {
            const widgets = toss.widgets({ customerKey });
            await widgets.setAmount(amount);
            await Promise.all([
                widgets.renderPaymentMethods({ selector: "#pay-methods", variantKey: "DEFAULT" }),
                widgets.renderAgreement({ selector: "#pay-agreement", variantKey: "AGREEMENT" }),
            ]);
            button.addEventListener("click", () => widgets.requestPayment(request).catch(failed));
        } else {
            const payment = toss.payment({ customerKey });
            button.addEventListener("click", () => payment.requestPayment({ method: "CARD", amount, ...request }).catch(failed));
        }
        button.disabled = false;
    }).catch(() => show("결제 창을 불러오지 못했어요. 새로 고침해 주세요."));
})();
