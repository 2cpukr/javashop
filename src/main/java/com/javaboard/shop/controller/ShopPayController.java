package com.javaboard.shop.controller;

import com.javaboard.config.SecurityConfig;
import com.javaboard.exception.BusinessException;
import com.javaboard.shop.service.pay.ShopCardPayments;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Card payment through 토스페이먼츠 (members only): the pay page shows Toss's payment widget (or opens its payment
 * window), and Toss sends the member back to {@link #SUCCESS} or {@link #FAIL}. Only the pay page lets Toss's script
 * and frames in (javaboard writes its own policy only when a page has not set one).
 */
@Controller
public class ShopPayController {

    static final String SUCCESS = "/shop/pay/toss/success";
    static final String FAIL = "/shop/pay/toss/fail";
    static final String SCRIPT = "https://js.tosspayments.com/v2/standard";
    private static final String TOSS = "https://*.tosspayments.com";
    private static final String TOSS_IM = "https://*.toss.im";
    static final String POLICY = SecurityConfig.CONTENT_SECURITY_POLICY
            .replace("script-src 'self'", "script-src 'self' " + TOSS)
            .replace("style-src 'self'", "style-src 'self' 'unsafe-inline'")
            .replace("img-src 'self' data:", "img-src 'self' data: " + TOSS + " " + TOSS_IM)
            .replace("connect-src 'self'", "connect-src 'self' " + TOSS + " " + TOSS_IM)
            .replace("frame-src 'self'", "frame-src 'self' " + TOSS + " " + TOSS_IM)
            .replace("form-action 'self'", "form-action 'self' " + TOSS);

    private final ShopCardPayments cards;

    public ShopPayController(ShopCardPayments cards) {
        this.cards = cards;
    }

    @GetMapping("/shop/orders/{id}/pay")
    public String pay(@PathVariable Long id, Authentication authentication, HttpServletResponse response, Model model) {
        try {
            var page = cards.start(ShopMember.id(authentication), id);
            response.setHeader("Content-Security-Policy", POLICY);
            model.addAttribute("page", page);
            model.addAttribute("tossScript", SCRIPT);
            model.addAttribute("successPath", SUCCESS);
            model.addAttribute("failPath", FAIL);
            return "shop/pay";
        } catch (BusinessException refused) {
            return failed(model, refused.getMessage(), id);
        }
    }

    /** Toss sends the member here after they paid in its window; the payment is approved only now. */
    @GetMapping(SUCCESS)
    public String success(@RequestParam(required = false) String paymentKey,
                          @RequestParam(required = false) String orderId,
                          @RequestParam(required = false) Long amount, Authentication authentication, Model model) {
        var userId = ShopMember.id(authentication);
        try {
            var id = cards.confirm(userId, paymentKey, orderId, amount == null ? -1 : amount);
            return "redirect:/shop/orders/" + id + "?placed";
        } catch (BusinessException refused) {
            return failed(model, refused.getMessage(), cards.orderOf(userId, orderId).orElse(null));
        }
    }

    /**
     * Toss sends the member here when the payment did not go through (canceled in the window, card refused...). The
     * page says why in the shop's own words by Toss's {@code code}: the {@code message} in the address could be
     * anyone's, such as another account to pay to.
     */
    @GetMapping(FAIL)
    public String fail(@RequestParam(required = false) String code, @RequestParam(required = false) String orderId,
                       Authentication authentication, Model model) {
        var text = switch (code == null ? "" : code) {
            case "PAY_PROCESS_CANCELED", "USER_CANCEL" -> "결제를 취소했어요.";
            case "PAY_PROCESS_ABORTED" -> "결제가 중간에 멈췄어요. 다시 해 주세요.";
            case "REJECT_CARD_COMPANY" -> "카드사에서 거절했어요. 카드 정보와 한도를 확인하거나 다른 카드로 해 주세요.";
            default -> "결제를 끝내지 못했어요.";
        };
        return failed(model, text, cards.orderOf(ShopMember.id(authentication), orderId).orElse(null));
    }

    private static String failed(Model model, String message, Long orderId) {
        model.addAttribute("message", message);
        model.addAttribute("orderId", orderId);
        return "shop/pay-failed";
    }
}
