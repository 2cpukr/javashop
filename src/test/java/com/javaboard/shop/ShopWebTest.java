package com.javaboard.shop;

import com.javaboard.support.WebIntegrationTest;
import org.springframework.http.HttpHeaders;

import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/** What the shop's web tests share: members' form posts and a filled order form. */
abstract class ShopWebTest extends WebIntegrationTest {

    protected static final String MEMBER_PASSWORD = "Member!pass1";

    /** A member's form post (with the CSRF token) to a shop page. */
    protected HttpResponse<String> post(String user, String path, Map<String, String> fields) throws Exception {
        var body = fields.entrySet().stream().map(entry -> URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8)
                + "=" + URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8)).collect(Collectors.joining("&"));
        var request = request(path, user, MEMBER_PASSWORD)
                .header(HttpHeaders.CONTENT_TYPE, "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        return send(withCsrf(request, user, MEMBER_PASSWORD));
    }

    /** A filled order form to postcode 06000 (with an installation date when {@code installation}). */
    protected static Map<String, String> orderFields(boolean installation) {
        var fields = new LinkedHashMap<String, String>();
        fields.put("name", "받는 분");
        fields.put("phone", "010-0000-0000");
        fields.put("postcode", "06000");
        fields.put("address1", "서울시 시험로 1");
        fields.put("address2", "3층");
        if (installation) {
            fields.put("installDate", LocalDate.now(ZoneId.of("Asia/Seoul")).plusDays(3).toString());
            fields.put("installRequest", "서버실");
        }
        fields.put("depositorName", "입금자");
        fields.put("keepAddress", "true");
        fields.put("agree", "true");
        return fields;
    }

    protected HttpResponse<String> page(String path, String user, String password) throws Exception {
        return send(request(path, user, password).setHeader("Accept", "text/html"));
    }
}
