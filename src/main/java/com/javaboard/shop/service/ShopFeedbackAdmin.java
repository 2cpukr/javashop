package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.member.MemberDisplayNames;
import com.javaboard.service.member.MemberRecords;
import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.ShopQuestion;
import com.javaboard.shop.domain.ShopReview;
import com.javaboard.shop.dto.AdminFeedbackRow;
import com.javaboard.shop.dto.CategoryItem;
import com.javaboard.shop.repository.ShopProductRepository;
import com.javaboard.shop.repository.ShopQuestionRepository;
import com.javaboard.shop.repository.ShopReviewRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The shop's side of reviews and questions: lists, answers and replies, hiding; changes go to the audit log. */
@Service
@Transactional
public class ShopFeedbackAdmin {

    public static final int PAGE_SIZE = 20;

    /** The 상품 후기·문의 screen's tabs. */
    public enum Tab {
        WAITING("답변 대기 문의"), QUESTIONS("모든 문의"), REVIEWS("후기"), HIDDEN("숨긴 후기");

        private final String label;

        Tab(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        public String key() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        public boolean questions() {
            return this == WAITING || this == QUESTIONS;
        }

        public static Tab of(String key) {
            return Stream.of(values()).filter(tab -> tab.key().equals(key)).findFirst().orElse(WAITING);
        }
    }

    private final ShopQuestionRepository questions;
    private final ShopReviewRepository reviews;
    private final ShopProductRepository products;
    private final MemberDisplayNames names;
    private final MemberRecords members;
    private final AuditRecorder audit;

    public ShopFeedbackAdmin(ShopQuestionRepository questions, ShopReviewRepository reviews,
                             ShopProductRepository products, MemberDisplayNames names, MemberRecords members,
                             AuditRecorder audit) {
        this.questions = questions;
        this.reviews = reviews;
        this.products = products;
        this.names = names;
        this.members = members;
        this.audit = audit;
    }

    /** One tab's rows ({@code page} from 1). */
    @Transactional(readOnly = true)
    public Page<AdminFeedbackRow> list(Tab tab, int page) {
        var request = PageRequest.of(Math.max(page, 1) - 1, PAGE_SIZE);
        if (tab.questions()) {
            var found = tab == Tab.WAITING ? questions.findByAnswerIsNullAndHiddenFalseOrderByIdAsc(request)
                    : questions.findAllByOrderByIdDesc(request);
            var context = context(found.getContent().stream().map(ShopQuestion::getProductId).toList(),
                    found.getContent().stream().map(ShopQuestion::getUserId).toList());
            return found.map(question -> new AdminFeedbackRow(question.getId(),
                    context.product(question.getProductId()), context.writer(question.getUserId()), 0,
                    question.getContent(), question.getAnswer(), question.getCreatedAt(), question.isSecret(),
                    question.isHidden()));
        }
        var found = reviews.findByHiddenOrderByIdDesc(tab == Tab.HIDDEN, request);
        var context = context(found.getContent().stream().map(ShopReview::getProductId).toList(),
                found.getContent().stream().map(ShopReview::getUserId).toList());
        return found.map(review -> new AdminFeedbackRow(review.getId(), context.product(review.getProductId()),
                context.writer(review.getUserId()), review.getRating(), review.getContent(), review.getReply(),
                review.getCreatedAt(), false, review.isHidden()));
    }

    @Transactional(readOnly = true)
    public long waiting() {
        return questions.countByAnswerIsNullAndHiddenFalse();
    }

    public void answer(Long questionId, String text) {
        var question = question(questionId);
        question.answer(ShopFeedbackText.optional(text, "text", "답변"));
        audit.recordAdminAction(ShopAuditAction.SHOP_QUESTION_ANSWER, String.valueOf(questionId));
    }

    public void hideQuestion(Long questionId, boolean hidden) {
        question(questionId).hide(hidden);
        audit.recordAdminAction(ShopAuditAction.SHOP_QUESTION_HIDE, String.valueOf(questionId), "hidden=" + hidden);
    }

    public void reply(Long reviewId, String text) {
        var review = review(reviewId);
        review.reply(ShopFeedbackText.optional(text, "text", "답변"));
        audit.recordAdminAction(ShopAuditAction.SHOP_REVIEW_REPLY, String.valueOf(reviewId));
    }

    public void hideReview(Long reviewId, boolean hidden) {
        review(reviewId).hide(hidden);
        audit.recordAdminAction(ShopAuditAction.SHOP_REVIEW_HIDE, String.valueOf(reviewId), "hidden=" + hidden);
    }

    private ShopQuestion question(Long id) {
        return questions.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "문의를 찾을 수 없습니다."));
    }

    private ShopReview review(Long id) {
        return reviews.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "후기를 찾을 수 없습니다."));
    }

    private Context context(List<Long> productIds, List<Long> userIds) {
        var ids = userIds.stream().distinct().toList();
        return new Context(products.findNames(productIds.stream().distinct().toList()).stream()
                .collect(Collectors.toMap(CategoryItem::id, CategoryItem::name)), names.of(ids), members.usernames(ids));
    }

    /** The products' names and the writers' nicknames and usernames of one page. */
    private record Context(Map<Long, String> products, Map<Long, String> nicknames, Map<Long, String> usernames) {

        String product(Long id) {
            return products.getOrDefault(id, "");
        }

        /** "김구매(look-buyer)". */
        String writer(Long id) {
            var name = MemberDisplayNames.nameOf(nicknames, id);
            var username = usernames.get(id);
            return username == null ? name : name + "(" + username + ")";
        }
    }
}
