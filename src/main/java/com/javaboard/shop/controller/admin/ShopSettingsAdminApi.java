package com.javaboard.shop.controller.admin;

import com.javaboard.security.menu.AdminMenu;
import com.javaboard.shop.dto.AddressKeepRequest;
import com.javaboard.shop.dto.FooterRequest;
import com.javaboard.shop.service.ShopAddressRetention;
import com.javaboard.shop.service.ShopFooter;
import com.javaboard.shop.service.ShopLogRetention;
import com.javaboard.shop.service.ShopReturnPolicy;
import com.javaboard.shop.service.pay.ShopPaymentSettings;
import com.javaboard.shop.dto.LogKeepRequest;
import com.javaboard.shop.dto.PaymentSettingsRequest;
import com.javaboard.shop.dto.ReturnPolicyRequest;
import com.javaboard.shop.dto.ShopSettingsRequest;
import com.javaboard.shop.service.ShopSettingsAdmin;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@AdminMenu(ShopAdminMenus.SETTINGS)
@RestController
@RequestMapping("/api/admin/shop/settings")
public class ShopSettingsAdminApi {

    private final ShopSettingsAdmin settings;
    private final ShopFooter footer;
    private final ShopReturnPolicy returns;
    private final ShopPaymentSettings payment;
    private final ShopAddressRetention retention;
    private final ShopLogRetention logs;

    public ShopSettingsAdminApi(ShopSettingsAdmin settings, ShopFooter footer, ShopReturnPolicy returns,
                                ShopPaymentSettings payment, ShopAddressRetention retention, ShopLogRetention logs) {
        this.logs = logs;
        this.retention = retention;
        this.payment = payment;
        this.returns = returns;
        this.settings = settings;
        this.footer = footer;
    }

    /** The shop footer's boxes (the business details). */
    @PutMapping("/footer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void saveFooter(@Valid @RequestBody FooterRequest body) {
        footer.save(body);
    }

    /** The 반품·교환·환불 rules. */
    @PutMapping("/returns")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void saveReturns(@Valid @RequestBody ReturnPolicyRequest body) {
        returns.save(body);
    }

    /** Card payment through 토스페이먼츠 (on or off, client key, minutes to pay); the secret key is not here. */
    @PutMapping("/payment")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void savePayment(@Valid @RequestBody PaymentSettingsRequest body) {
        payment.save(body);
    }

    /** Days a finished order keeps its recipient before it is masked. */
    @PutMapping("/address-keep")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void saveAddressKeep(@Valid @RequestBody AddressKeepRequest body) {
        retention.save(body);
    }

    /** Years each kind of the shop's log is kept. */
    @PutMapping("/log-keep")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void saveLogKeep(@Valid @RequestBody LogKeepRequest body) {
        logs.save(body);
    }

    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void save(@Valid @RequestBody ShopSettingsRequest body) {
        settings.save(body);
    }
}
