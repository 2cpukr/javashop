package com.javaboard.shop.controller;

import com.javaboard.shop.dto.QuestionRequest;
import com.javaboard.shop.dto.QuestionView;
import com.javaboard.shop.dto.ReviewRequest;
import com.javaboard.shop.dto.ReviewSummary;
import com.javaboard.shop.dto.ReviewView;
import com.javaboard.shop.dto.ReviewableItem;
import com.javaboard.shop.service.ShopQuestions;
import com.javaboard.shop.service.ShopReviews;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Reviews and questions for the app: a product's (open to visitors, under the catalog API) and the member's own
 * (asking, reviewing received products, 내 문의).
 */
@RestController
public class ShopFeedbackApiController {

    private final ShopReviews reviews;
    private final ShopQuestions questions;

    public ShopFeedbackApiController(ShopReviews reviews, ShopQuestions questions) {
        this.reviews = reviews;
        this.questions = questions;
    }

    @GetMapping(ShopCatalogApiController.BASE + "/products/{id}/reviews")
    public ReviewPage reviews(@PathVariable Long id, @RequestParam(defaultValue = "1") int page,
                              Authentication authentication) {
        var found = reviews.page(id, ShopMember.idOrNull(authentication), page);
        return new ReviewPage(reviews.summary(id), found.getContent(), found.getNumber() + 1, found.getTotalPages());
    }

    @GetMapping(ShopCatalogApiController.BASE + "/products/{id}/questions")
    public QuestionPage questions(@PathVariable Long id, @RequestParam(defaultValue = "1") int page,
                                  Authentication authentication) {
        return QuestionPage.of(questions.page(id, ShopMember.idOrNull(authentication), page));
    }

    @PostMapping("/api/v1/shop/products/{id}/questions")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Long> ask(@PathVariable Long id, @RequestBody QuestionRequest body,
                                 Authentication authentication) {
        return Map.of("id", questions.ask(ShopMember.id(authentication), id, body).getId());
    }

    @GetMapping("/api/v1/shop/my-questions")
    public QuestionPage mine(@RequestParam(defaultValue = "1") int page, Authentication authentication) {
        return QuestionPage.of(questions.mine(ShopMember.id(authentication), page));
    }

    @GetMapping("/api/v1/shop/orders/{id}/reviews")
    public List<ReviewableItem> reviewable(@PathVariable Long id, Authentication authentication) {
        return reviews.reviewable(ShopMember.id(authentication), id);
    }

    @PutMapping("/api/v1/shop/orders/{id}/items/{itemId}/review")
    public Map<String, Long> review(@PathVariable Long id, @PathVariable Long itemId, @RequestBody ReviewRequest body,
                                    Authentication authentication) {
        return Map.of("id", reviews.write(ShopMember.id(authentication), id, itemId, body).getId());
    }

    @DeleteMapping("/api/v1/shop/reviews/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteReview(@PathVariable Long id, Authentication authentication) {
        reviews.delete(ShopMember.id(authentication), id);
    }

    /** A page of a product's reviews (from 1) with their average. */
    public record ReviewPage(ReviewSummary summary, List<ReviewView> items, int page, int totalPages) {
    }

    /** A page of questions (from 1). */
    public record QuestionPage(List<QuestionView> items, long total, int page, int totalPages) {

        static QuestionPage of(Page<QuestionView> found) {
            return new QuestionPage(found.getContent(), found.getTotalElements(), found.getNumber() + 1,
                    found.getTotalPages());
        }
    }
}
