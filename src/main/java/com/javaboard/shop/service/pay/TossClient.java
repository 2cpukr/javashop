package com.javaboard.shop.service.pay;

import com.javaboard.exception.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.LinkedHashMap;

/**
 * Calls 토스페이먼츠 (v1 payments API): confirms a payment the member finished in Toss's window, and cancels one (all
 * or part). The secret key goes only in the Authorization header; requests and answers are not logged.
 */
@Component
public class TossClient {

    private static final Logger log = LoggerFactory.getLogger(TossClient.class);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final TossKeys keys;
    private final String apiUrl;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public TossClient(TossKeys keys, @Value("${javashop.toss.api-url:https://api.tosspayments.com}") String apiUrl) {
        this.keys = keys;
        this.apiUrl = apiUrl.endsWith("/") ? apiUrl.substring(0, apiUrl.length() - 1) : apiUrl;
    }

    /** What Toss says about an approved payment. */
    public record Approved(String paymentKey, String orderId, long amount, String method, String cardCompany,
                           String approvalNumber, String receiptUrl, Instant approvedAt) {
    }

    public Approved confirm(String paymentKey, String orderId, long amount) {
        var body = new LinkedHashMap<String, Object>();
        body.put("paymentKey", paymentKey);
        body.put("orderId", orderId);
        body.put("amount", amount);
        var answer = post("/v1/payments/confirm", body, "confirm-" + orderId);
        var card = answer.path("card");
        var easyPay = text(answer.path("easyPay"), "provider");
        var company = easyPay != null ? easyPay : TossCardCompanies.name(text(card, "issuerCode"));
        return new Approved(text(answer, "paymentKey"), text(answer, "orderId"), answer.path("totalAmount").asLong(),
                text(answer, "method"), company, text(card, "approveNo"),
                text(answer.path("receipt"), "url"), time(text(answer, "approvedAt")));
    }

    /** Gives back {@code amount} won of the payment; {@code key} keeps a retried cancel from canceling twice. */
    public void cancel(String paymentKey, long amount, String reason, String key) {
        var body = new LinkedHashMap<String, Object>();
        body.put("cancelReason", reason);
        body.put("cancelAmount", amount);
        post("/v1/payments/" + paymentKey + "/cancel", body, key);
    }

    private JsonNode post(String path, Object body, String idempotencyKey) {
        if (!keys.secretSet()) {
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "카드 결제가 준비되지 않았습니다. 쇼핑몰에 문의해 주세요.");
        }
        var auth = Base64.getEncoder().encodeToString((keys.secret() + ":").getBytes(StandardCharsets.UTF_8));
        var request = HttpRequest.newBuilder(URI.create(apiUrl + path)).timeout(Duration.ofSeconds(30))
                .header("Authorization", "Basic " + auth).header("Content-Type", "application/json")
                .header("Idempotency-Key", idempotencyKey)
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body))).build();
        HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException failed) {
            log.warn("토스페이먼츠에 연결하지 못했습니다: {}", failed.getClass().getSimpleName());
            throw unreachable();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw unreachable();
        }
        JsonNode answer;
        try {
            answer = JSON.readTree(response.body());
        } catch (RuntimeException unreadable) {
            throw unreachable();
        }
        if (response.statusCode() / 100 != 2) {
            var code = text(answer, "code");
            log.info("토스페이먼츠가 거절했습니다: {} {}", response.statusCode(), code);
            var message = text(answer, "message");
            throw new BusinessException(HttpStatus.CONFLICT, message == null ? "결제사가 거절했습니다." : message);
        }
        return answer;
    }

    private static BusinessException unreachable() {
        return new BusinessException(HttpStatus.BAD_GATEWAY, "결제사에 연결하지 못했습니다. 잠시 뒤 다시 해 주세요.");
    }

    private static String text(JsonNode node, String field) {
        var value = node == null ? null : node.get(field);
        return value == null || value.isNull() ? null : value.asString();
    }

    private static Instant time(String value) {
        try {
            return value == null ? Instant.now() : OffsetDateTime.parse(value).toInstant();
        } catch (DateTimeParseException unreadable) {
            return Instant.now();
        }
    }
}
