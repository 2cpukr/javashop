"use strict";

// A product's options on its page (shop/item): a select per option name builds a choice, the extras select adds an
// extra, and each pick is listed with its own quantity. The picks go with the form as "pick" fields ("option id:quantity",
// 0 for the product itself when it has no choices), kept up to date so the visitor's cart (shop.js) reads them too.
(() => {
    const box = document.querySelector("#shop-choose");
    if (!box) {
        return;
    }
    const form = box.closest("form");
    const won = value => `${Number(value).toLocaleString("ko-KR")}원`;
    const base = Number(box.dataset.price);
    const choiceSelect = form.elements.optionId;
    const extraSelect = form.elements.extraId;
    const list = box.querySelector("#shop-picked");
    const error = box.querySelector("#shop-pick-error");
    const sum = document.querySelector("#shop-pick-sum");
    const quantity = document.querySelector("#shop-qty");
    const picks = [];

    const say = message => {
        error.hidden = !message;
        error.textContent = message ?? "";
    };

    const add = (option, extra) => {
        const id = Number(option.value);
        const same = picks.find(pick => pick.id === id);
        if (same) {
            same.quantity = Math.min(same.quantity + 1, 99, same.stock);
        } else {
            const price = Number(option.dataset.price);
            picks.push({
                id, extra, label: extra ? `추가 · ${option.dataset.label}` : option.dataset.label,
                unit: extra ? price : base + price, stock: Math.min(Number(option.dataset.stock), 99), quantity: 1
            });
        }
        say("");
        draw();
    };

    // Without choices the product itself is the first pick; extras are added beside it.
    if (!choiceSelect) {
        picks.push({ id: 0, extra: false, label: box.dataset.name, unit: base, stock: 99, quantity: 1 });
    }

    if (choiceSelect) {
        const options = [...choiceSelect.options].filter(option => option.value);
        const names = box.dataset.names.split("|");
        const groups = names.map((name, index) => {
            const values = [...new Set(options.map(option => option.dataset.label.split(" / ")[index]))];
            const label = document.createElement("label");
            label.className = "shop-field";
            const title = document.createElement("span");
            title.textContent = `${name} *`;
            const select = document.createElement("select");
            select.append(new Option("골라 주세요", ""));
            for (const value of values) {
                select.append(new Option(value, value));
            }
            label.append(title, select);
            box.querySelector("#choice-row").before(label);
            return select;
        });
        box.querySelector("#choice-row").hidden = true;
        choiceSelect.disabled = true;
        for (const select of groups) {
            select.addEventListener("change", () => {
                if (groups.some(one => !one.value)) {
                    return;
                }
                const label = groups.map(one => one.value).join(" / ");
                const option = options.find(one => one.dataset.label === label);
                for (const one of groups) {
                    one.value = "";
                }
                if (!option) {
                    say("팔지 않는 조합이에요.");
                } else if (option.disabled) {
                    say(`${label}: 품절이에요.`);
                } else {
                    add(option, false);
                }
            });
        }
    }

    if (extraSelect) {
        extraSelect.addEventListener("change", () => {
            const option = extraSelect.selectedOptions[0];
            if (option?.value) {
                add(option, true);
            }
            extraSelect.value = "";
        });
    }

    function draw() {
        list.replaceChildren();
        for (const field of form.querySelectorAll('input[name="pick"]')) {
            field.remove();
        }
        let total = 0;
        for (const pick of picks) {
            total += pick.unit * pick.quantity;
            const row = document.createElement("li");
            const name = document.createElement("span");
            name.textContent = pick.label;
            const amount = document.createElement("b");
            amount.textContent = won(pick.unit * pick.quantity);
            const count = document.createElement("label");
            count.className = "shop-picked-qty";
            count.textContent = "수량 ";
            const input = document.createElement("input");
            input.type = "number";
            input.min = "1";
            input.max = String(pick.stock);
            input.value = pick.quantity;
            input.addEventListener("change", () => {
                pick.quantity = Math.min(Math.max(Number(input.value) || 1, 1), pick.stock);
                draw();
            });
            count.append(input);
            row.append(name, amount, count);
            if (pick.id !== 0) {
                const remove = document.createElement("button");
                remove.type = "button";
                remove.className = "shop-link";
                remove.textContent = "빼기";
                remove.addEventListener("click", () => {
                    picks.splice(picks.indexOf(pick), 1);
                    draw();
                });
                row.append(remove);
            }
            list.append(row);
            const field = document.createElement("input");
            field.type = "hidden";
            field.name = "pick";
            field.value = `${pick.id}:${pick.quantity}`;
            field.dataset.extra = String(pick.extra);
            form.append(field);
        }
        list.hidden = picks.length === 0;
        sum.hidden = picks.length === 0;
        document.querySelector("#shop-pick-total").textContent = won(total);
    }

    quantity.hidden = true;
    quantity.querySelector("input").disabled = true;
    if (extraSelect) {
        extraSelect.name = "";
    }
    draw();

    // Before the cart (or the visitor's cart) takes the form: a product with choices needs one.
    form.addEventListener("submit", event => {
        if (choiceSelect && !picks.some(pick => !pick.extra)) {
            event.preventDefault();
            event.stopImmediatePropagation();
            say("옵션을 골라 주세요.");
        }
    }, { capture: true });
})();
