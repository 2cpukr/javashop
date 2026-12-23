package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.member.MemberDisplayNames;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.NameMask;
import com.javaboard.shop.domain.ShopQuestion;
import com.javaboard.shop.dto.CategoryItem;
import com.javaboard.shop.dto.QuestionRequest;
import com.javaboard.shop.dto.QuestionView;
import com.javaboard.shop.repository.ShopProductRepository;
import com.javaboard.shop.repository.ShopQuestionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * Product questions: members ask about a product they can see (at most {@value #OPEN_LIMIT} unanswered per product);
 * a secret question and its answer are read only by the asker and the shop.
 */
@Service
@Transactional
public class ShopQuestions {

    public static final int PAGE_SIZE = 10;
    static final int OPEN_LIMIT = 5;

    private final ShopQuestionRepository questions;
    private final ShopProductRepository products;
    private final MemberDisplayNames names;
    private final OrderSupport support;

    public ShopQuestions(ShopQuestionRepository questions, ShopProductRepository products, MemberDisplayNames names,
                         OrderSupport support) {
        this.questions = questions;
        this.products = products;
        this.names = names;
        this.support = support;
    }

    /** The shown questions of a product, newest first ({@code page} from 1). */
    @Transactional(readOnly = true)
    public Page<QuestionView> page(Long productId, Long viewerId, int page) {
        var found = questions.findByProductIdAndHiddenFalseOrderByIdDesc(productId,
                PageRequest.of(Math.max(page, 1) - 1, PAGE_SIZE));
        var nicknames = names.of(found.getContent().stream().map(ShopQuestion::getUserId).distinct().toList());
        return found.map(question -> view(question, viewerId,
                NameMask.middle(MemberDisplayNames.nameOf(nicknames, question.getUserId())), null));
    }

    @Transactional(readOnly = true)
    public long count(Long productId) {
        return questions.countByProductIdAndHiddenFalse(productId);
    }

    /** The member's own questions, newest first, with the product's name. */
    @Transactional(readOnly = true)
    public Page<QuestionView> mine(Long userId, int page) {
        var found = questions.findByUserIdOrderByIdDesc(userId, PageRequest.of(Math.max(page, 1) - 1, PAGE_SIZE));
        Map<Long, String> productNames = products.findNames(found.getContent().stream()
                        .map(ShopQuestion::getProductId).distinct().toList()).stream()
                .collect(Collectors.toMap(CategoryItem::id, CategoryItem::name));
        return found.map(question -> view(question, userId, "", productNames.get(question.getProductId())));
    }

    public ShopQuestion ask(Long userId, Long productId, QuestionRequest request) {
        var member = support.members().requireActive(userId);
        var content = ShopFeedbackText.require(request.content(), "content", "문의 내용");
        products.findByIdAndVisibleTrue(productId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "상품을 찾을 수 없습니다."));
        if (questions.countByUserIdAndProductIdAndAnswerIsNull(userId, productId) >= OPEN_LIMIT) {
            throw new BusinessException(HttpStatus.CONFLICT, "content",
                    "답변을 기다리는 문의가 " + OPEN_LIMIT + "개 있어요. 답변이 달린 뒤 더 남겨 주세요.");
        }
        var question = questions.save(new ShopQuestion(productId, userId, content, request.secret()));
        support.audit().recordMemberAction(ShopAuditAction.SHOP_QUESTION_ASK, member,
                "question=" + question.getId() + ",product=" + productId);
        return question;
    }

    private static QuestionView view(ShopQuestion question, Long viewerId, String name, String productName) {
        var readable = question.readableBy(viewerId);
        return new QuestionView(question.getId(), name, question.isSecret(), readable,
                readable ? question.getContent() : null, readable ? question.getAnswer() : null,
                question.getCreatedAt(), question.answered(), question.getUserId().equals(viewerId),
                question.getProductId(), productName);
    }
}
