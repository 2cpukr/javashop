package com.javaboard.shop.controller;

import com.javaboard.config.SecurityConfig;
import jakarta.servlet.http.HttpServletResponse;

/**
 * The order form's "우편번호 찾기": Kakao's postcode service (우편번호 서비스, free, no key) opens its own window from its
 * script. The site's Content-Security-Policy allows no other host's script, so the order form alone sends the same
 * policy plus that script's hosts (javaboard writes its policy only when a page has not set one). Its window is
 * Kakao's page, not ours; the form still takes a typed address when the script cannot load.
 */
final class PostcodeSearch {

    static final String SCRIPT = "https://t1.kakaocdn.net/mapjsapi/bundle/postcode/prod/postcode.v2.js";
    private static final String SCRIPT_HOSTS = "https://t1.kakaocdn.net https://t1.daumcdn.net";
    private static final String FRAME_HOSTS = "https://postcode.map.kakao.com https://postcode.map.daum.net";

    static final String POLICY = SecurityConfig.CONTENT_SECURITY_POLICY
            .replace("script-src 'self'", "script-src 'self' " + SCRIPT_HOSTS)
            .replace("frame-src 'self'", "frame-src 'self' " + FRAME_HOSTS);

    private PostcodeSearch() {
    }

    static void allow(HttpServletResponse response) {
        response.setHeader("Content-Security-Policy", POLICY);
    }
}
