package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.ShopSetting;
import com.javaboard.shop.dto.FooterRequest;
import com.javaboard.shop.dto.ShopFooterView;
import com.javaboard.shop.dto.ShopFooterView.Item;
import com.javaboard.shop.repository.ShopSettingRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The shop's own footer (the business details the law asks a shop to show: 상호, 대표자, 주소, 전화,
 * 사업자등록번호, 통신판매업 신고번호), kept apart from the site's footer and written as javaboard's footer is: a
 * line per item, {@code 이름 | 링크} for a link ({@code /…} or {@code http(s)://…}), {@code **이름**} in bold and,
 * among the links, an empty line to start a new row. Changes are audited by key, never by value.
 */
@Service
@Transactional
public class ShopFooter {

    public static final String TOP = "shop.footer.top";
    public static final String LINKS = "shop.footer.links";
    public static final String TEXT = "shop.footer.text";
    private static final List<String> KEYS = List.of(TOP, LINKS, TEXT);
    private static final Pattern LINK = Pattern.compile(
            "(.*\\S)\\s*\\|\\s*(/(?![/\\\\])\\S*|https?://\\S+|mailto:[^\\s:/]+@\\S+|tel:[0-9+-]+)");

    private final ShopSettingRepository settings;
    private final ShopSettings shopSettings;
    private final AuditRecorder audit;

    public ShopFooter(ShopSettingRepository settings, ShopSettings shopSettings, AuditRecorder audit) {
        this.settings = settings;
        this.shopSettings = shopSettings;
        this.audit = audit;
    }

    /** The three boxes as saved (one query). */
    @Transactional(readOnly = true)
    public FooterRequest current() {
        var saved = settings.findAllById(KEYS).stream()
                .collect(Collectors.toMap(ShopSetting::getSettingKey, ShopSetting::getSettingValue));
        return new FooterRequest(saved.getOrDefault(TOP, ""), saved.getOrDefault(LINKS, ""), saved.getOrDefault(TEXT, ""));
    }

    /** The footer as the shop's pages draw it. */
    @Transactional(readOnly = true)
    public ShopFooterView view() {
        var saved = current();
        var rows = new ArrayList<List<Item>>();
        var row = new ArrayList<Item>();
        for (var line : lines(saved.links())) {
            if (line.isEmpty()) {
                if (!row.isEmpty()) {
                    rows.add(List.copyOf(row));
                    row.clear();
                }
                continue;
            }
            row.add(item(line));
        }
        if (!row.isEmpty()) {
            rows.add(List.copyOf(row));
        }
        return new ShopFooterView(items(saved.top()), rows, items(saved.text()));
    }

    public void save(FooterRequest request) {
        var before = current();
        var after = new FooterRequest(clean(request.top(), false), clean(request.links(), true), clean(request.text(), false));
        checkLinks(after.links());
        Map<String, Function<FooterRequest, String>> boxes = Map.of(TOP, FooterRequest::top, LINKS, FooterRequest::links,
                TEXT, FooterRequest::text);
        for (var key : KEYS) {
            var value = boxes.get(key).apply(after);
            if (!Objects.equals(value, boxes.get(key).apply(before))) {
                shopSettings.set(key, value);
                audit.recordAdminAction(ShopAuditAction.SHOP_SETTINGS_UPDATE, key);
            }
        }
    }

    /** Every non-empty line of the links box must be {@code 이름 | 링크}. */
    private static void checkLinks(String links) {
        for (var line : lines(links)) {
            if (!line.isEmpty() && !LINK.matcher(line).matches()) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "links",
                        "링크는 줄마다 \"이름 | 링크\"(링크는 /로 시작하는 주소, http(s)://, mailto:, tel:)로 써 주세요.");
            }
        }
    }

    private static List<Item> items(String box) {
        return lines(box).stream().filter(line -> !line.isEmpty()).map(ShopFooter::item).toList();
    }

    private static Item item(String line) {
        var link = LINK.matcher(line);
        var text = link.matches() ? link.group(1) : line;
        var bold = text.length() > 4 && text.startsWith("**") && text.endsWith("**");
        return new Item(bold ? text.substring(2, text.length() - 2).strip() : text, link.matches() ? link.group(2) : null, bold);
    }

    private static List<String> lines(String box) {
        return box == null || box.isEmpty() ? List.of() : box.lines().map(String::strip).toList();
    }

    /** Lines trimmed; empty lines kept only among the links (a new row), never two in a row or at the ends. */
    private static String clean(String box, boolean keepRows) {
        var kept = new ArrayList<String>();
        for (var line : lines(box)) {
            if (!line.isEmpty() || (keepRows && !kept.isEmpty() && !kept.getLast().isEmpty())) {
                kept.add(line);
            }
        }
        while (!kept.isEmpty() && kept.getLast().isEmpty()) {
            kept.removeLast();
        }
        return String.join("\n", kept);
    }
}
