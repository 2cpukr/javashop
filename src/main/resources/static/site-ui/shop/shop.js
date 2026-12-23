"use strict";

// What every shop page shares: the totals box (shopTotals.show, also used by the order form), the product photos,
// a visitor's cart kept in this browser (and moved into the member's cart after signing in), and the cart page's
// choosing of lines.
(() => {
    const won = value => `${Number(value).toLocaleString("ko-KR")}원`;
    const sum = name => document.querySelector(`[data-sum="${name}"]`);

    // The totals box (shop/fragments :: totals) with the shop's answer for an order's price.
    window.shopTotals = {
        won,
        show(price) {
            sum("goods").textContent = won(price.goods);
            if (sum("installation")) {
                sum("installation").textContent = won(price.installation);
            }
            sum("shipping").textContent = won(price.shipping);
            sum("shippingFee").hidden = !price.freeShipping;
            document.querySelector('[data-row="extra"]').hidden = price.extraShipping === 0;
            sum("extraShipping").textContent = won(price.extraShipping);
            sum("extraRegion").textContent = price.extraRegion ? ` (${price.extraRegion})` : "";
            document.querySelector('[data-row="discount"]').hidden = price.discount === 0;
            sum("discount").textContent = `-${won(price.discount)}`;
            sum("total").textContent = won(price.total);
        }
    };

    // A product's photos: a small one shows in the big frame; the big one opens the photo in a new tab.
    const big = document.querySelector("#shop-big-photo");
    if (big) {
        for (const thumb of document.querySelectorAll(".shop-thumbs a")) {
            thumb.addEventListener("click", event => {
                event.preventDefault();
                big.href = thumb.href;
                big.querySelector("img").src = thumb.dataset.shown;
                for (const other of document.querySelectorAll(".shop-thumbs a")) {
                    other.classList.toggle("on", other === thumb);
                    other.toggleAttribute("aria-current", other === thumb);
                }
            });
        }
    }

    // A visitor's cart: lines of { productId, optionId, install, quantity } in this browser only.
    const KEY = "shop.guestCart";
    const guestLines = () => {
        try {
            const lines = JSON.parse(localStorage.getItem(KEY) ?? "[]");
            return Array.isArray(lines) ? lines : [];
        } catch (error) {
            return [];
        }
    };
    const keep = lines => lines.length ? localStorage.setItem(KEY, JSON.stringify(lines)) : localStorage.removeItem(KEY);
    const header = document.querySelector(".shop-top");
    const signedIn = header?.dataset.signedIn === "true";

    const merge = document.querySelector("#guest-merge");
    if (signedIn && merge && guestLines().length) {
        merge.elements.lines.value = JSON.stringify(guestLines());
        keep([]);
        merge.submit();
        return;
    }

    const count = document.querySelector("#guest-cart-count");
    const showCount = () => {
        if (count) {
            const lines = guestLines();
            count.hidden = lines.length === 0;
            count.textContent = lines.length;
        }
    };
    showCount();

    // The product page's buttons for a visitor: 담기 keeps the lines here; 바로 구매 also goes to sign in and order.
    // A product with options gives its picks (options.js): each its own line.
    const add = document.querySelector("#shop-add");
    if (add && !signedIn) {
        add.addEventListener("submit", event => {
            event.preventDefault();
            const productId = Number(add.elements.productId.value);
            const install = add.elements.install.value === "true";
            const picks = [...add.querySelectorAll('input[name="pick"]')].map(field => {
                const [id, count] = field.value.split(":").map(Number);
                return { optionId: id || null, install: field.dataset.extra === "true" ? false : install, quantity: count };
            });
            const wanted = picks.length ? picks
                : [{ optionId: null, install, quantity: Number(add.elements.quantity.value) || 1 }];
            const lines = guestLines();
            for (const want of wanted) {
                const quantity = Math.min(Math.max(want.quantity, 1), 99);
                const same = lines.find(line => sameLine(line, { productId, ...want }));
                if (same) {
                    same.quantity = Math.min(same.quantity + quantity, 99);
                } else {
                    lines.push({ productId, optionId: want.optionId, install: want.install, quantity });
                }
            }
            keep(lines);
            window.location.href = event.submitter?.name === "buy" ? add.dataset.member : add.dataset.guest;
        });
    }

    function sameLine(one, other) {
        return one.productId === other.productId && (one.optionId ?? null) === (other.optionId ?? null)
            && one.install === other.install;
    }

    // A guest line's name and price from the product (and its option, gone if the shop took it away).
    function priced(line, product) {
        if (!line.optionId) {
            return product.options.groups.length ? null
                : { name: product.name, unit: product.price + (line.install ? product.installFee : 0) };
        }
        const choice = product.options.choices.find(option => option.id === line.optionId);
        if (choice) {
            return { name: `${product.name} (${choice.label})`, unit: product.price + choice.price + (line.install ? product.installFee : 0) };
        }
        const extra = product.options.extras.find(option => option.id === line.optionId);
        return extra ? { name: `${extra.label} (${product.name} 추가 상품)`, unit: extra.price, extra: true } : null;
    }

    // The visitor's cart page: the lines drawn from the shop's product API.
    const guestList = document.querySelector("#guest-lines");
    if (guestList) {
        drawGuestCart(guestList);
    }

    async function drawGuestCart(list) {
        const lines = guestLines();
        const empty = document.querySelector("#guest-empty");
        const filled = document.querySelector("#guest-filled");
        empty.hidden = lines.length > 0;
        filled.hidden = lines.length === 0;
        list.replaceChildren();
        let total = 0;
        const kept = [];
        for (const line of lines) {
            let product;
            try {
                const response = await fetch(`${list.dataset.api}${encodeURIComponent(line.productId)}`,
                    { headers: { Accept: "application/json" } });
                if (!response.ok) {
                    continue;
                }
                product = await response.json();
            } catch (error) {
                kept.push(line);
                continue;
            }
            const price = priced(line, product);
            if (!price) {
                continue;
            }
            kept.push(line);
            const amount = price.unit * line.quantity;
            total += amount;
            list.append(guestRow(line, product, price, amount));
        }
        if (kept.length !== lines.length) {
            keep(kept);
        }
        document.querySelector("#guest-total").textContent = won(total);
        empty.hidden = kept.length > 0;
        filled.hidden = kept.length === 0;
        showCount();
    }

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

    function guestRow(line, product, price, amount) {
        const row = element("li", "shop-line");
        const photo = product.photos.length ? element("img", "shop-photo small") : element("div", "shop-photo small");
        if (product.photos.length) {
            photo.src = product.photos[0];
            photo.alt = "";
        }
        const body = element("div", "shop-line-body");
        const name = element("a", "", price.name);
        name.href = `${guestList.dataset.item}${product.id}`;
        const quantity = element("input");
        quantity.type = "number";
        quantity.min = "1";
        quantity.max = "99";
        quantity.value = line.quantity;
        quantity.setAttribute("aria-label", "수량");
        quantity.addEventListener("change", () => {
            update(line, { quantity: Math.min(Math.max(Number(quantity.value) || 1, 1), 99) });
        });
        const qty = element("div", "shop-qty");
        qty.append(quantity);
        body.append(name, element("div", "shop-muted", price.extra ? "추가 상품" : line.install ? "설치까지" : "물건만 받기"), qty);
        const end = element("div", "shop-line-end");
        const remove = element("button", "shop-link", "삭제");
        remove.type = "button";
        remove.addEventListener("click", () => update(line, null));
        end.append(element("b", "", won(amount)), remove);
        row.append(photo, body, end);
        return row;
    }

    function update(line, change) {
        const lines = guestLines().flatMap(one => sameLine(one, line) ? (change ? [{ ...one, ...change }] : []) : [one]);
        keep(lines);
        drawGuestCart(guestList);
    }

    // The 반품 request form: the expected refund as products and the reason change (the shop works it out again).
    const returnForm = document.querySelector("#return-form");
    if (returnForm && document.querySelector("#return-refund")) {
        const refund = () => {
            const goods = [...returnForm.querySelectorAll('input[name="items"]:checked')]
                .reduce((total, box) => total + Number(box.dataset.amount), 0);
            const reason = returnForm.querySelector('input[name="reason"]:checked');
            const shipping = reason?.dataset.memberPays === "true" ? Number(returnForm.dataset.shipping) * 2 : 0;
            const capped = Math.min(goods, Number(returnForm.dataset.total));
            document.querySelector("#return-goods").textContent = won(capped);
            document.querySelector("#return-shipping-row").hidden = shipping === 0;
            document.querySelector("#return-shipping").textContent = `-${won(shipping)}`;
            document.querySelector("#return-refund").textContent = won(Math.max(capped - shipping, 0));
        };
        returnForm.addEventListener("change", refund);
        refund();
    }

    // The member's cart page: the totals follow the chosen lines; "고른 상품 주문" orders those alone.
    const pick = document.querySelector("#cart-pick");
    if (pick) {
        const price = document.querySelector("#cart-price");
        const boxes = [...pick.elements].filter(box => box.name === "lines");
        const all = document.querySelector("#cart-all");
        const chosenCount = document.querySelector("#cart-chosen");
        const order = document.querySelector("#cart-order-chosen");
        let asked = 0;

        async function refresh() {
            const chosen = boxes.filter(box => box.checked);
            all.checked = chosen.length === boxes.length;
            chosenCount.textContent = `${chosen.length}/${boxes.length}`;
            order.disabled = chosen.length === 0;
            order.textContent = `고른 상품 주문 (${chosen.length})`;
            if (chosen.length === 0) {
                return;
            }
            const body = new FormData(price);
            for (const box of chosen) {
                body.append("lines", box.value);
            }
            const mine = ++asked;
            try {
                const response = await fetch(price.action, {
                    method: "POST", body, credentials: "same-origin", headers: { Accept: "application/json" }
                });
                if (response.ok && mine === asked) {
                    window.shopTotals.show(await response.json());
                }
            } catch (error) {
                // The order form prices the chosen lines again.
            }
        }

        all.addEventListener("change", () => {
            for (const box of boxes) {
                box.checked = all.checked;
            }
            refresh();
        });
        for (const box of boxes) {
            box.addEventListener("change", refresh);
        }
        if (boxes.some(box => !box.checked)) {
            refresh();
        }
    }
})();
