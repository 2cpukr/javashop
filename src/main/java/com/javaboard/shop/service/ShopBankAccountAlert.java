package com.javaboard.shop.service;

import com.javaboard.service.emergency.SecurityAlert;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Tells the administrators ({@link ShopAlerts}, 보안 경고) each time the account members
 * send their money to was changed: with a stolen administrator account it could be anyone's. The account itself is not
 * in the alert.
 */
@Component
public class ShopBankAccountAlert {

    public static final String KIND = "SHOP_BANK_ACCOUNT_CHANGED";

    /** The deposit account was changed by the administrator {@code username}. */
    public record Changed(String username) {
    }

    private final ShopAlerts alerts;

    public ShopBankAccountAlert(ShopAlerts alerts) {
        this.alerts = alerts;
    }

    @TransactionalEventListener
    public void onChanged(Changed changed) {
        var title = "쇼핑몰 입금 계좌 바뀜 (" + changed.username() + ")";
        var message = "관리자 " + changed.username() + " 계정이 쇼핑몰 입금 계좌를 바꿨습니다. 쇼핑몰 설정에서 계좌가 맞는지 확인하세요. "
                + "본인이 한 일이 아니면 계좌를 바로 되돌리고 '관리자 관리'에서 그 관리자의 활성을 끄세요.";
        alerts.raise(KIND, SecurityAlert.ID, title, message);
    }
}
