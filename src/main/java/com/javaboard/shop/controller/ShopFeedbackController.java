package com.javaboard.shop.controller;

import com.javaboard.exception.BusinessException;
import com.javaboard.shop.dto.QuestionRequest;
import com.javaboard.shop.dto.ReviewRequest;
import com.javaboard.shop.service.ShopQuestions;
import com.javaboard.shop.service.ShopReviews;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * A member's product questions (asked on the product page, listed on 내 문의) and reviews (written on their order's
 * page); a refused one goes back to its form with the reason and what they wrote.
 */
@Controller
public class ShopFeedbackController {

    public static final String MY_QUESTIONS = "/shop/my-questions";

    private final ShopQuestions questions;
    private final ShopReviews reviews;

    public ShopFeedbackController(ShopQuestions questions, ShopReviews reviews) {
        this.questions = questions;
        this.reviews = reviews;
    }

    @PostMapping("/shop/items/{id}/questions")
    public String ask(@PathVariable Long id, @RequestParam(required = false) String content,
                      @RequestParam(defaultValue = "false") boolean secret, Authentication authentication,
                      RedirectAttributes redirect) {
        try {
            questions.ask(ShopMember.id(authentication), id, new QuestionRequest(content, secret));
        } catch (BusinessException refused) {
            if (refused.getStatus() == HttpStatus.NOT_FOUND) {
                throw refused;
            }
            redirect.addFlashAttribute("questionError", refused.getMessage());
            redirect.addFlashAttribute("questionText", content);
            redirect.addFlashAttribute("questionSecret", secret);
            return "redirect:/shop/items/" + id + "?tab=questions#ask";
        }
        return "redirect:/shop/items/" + id + "?tab=questions#questions";
    }

    @GetMapping(MY_QUESTIONS)
    public String mine(@RequestParam(defaultValue = "1") int page, Authentication authentication, Model model) {
        model.addAttribute("questions", questions.mine(ShopMember.id(authentication), page));
        return "shop/my-questions";
    }

    @PostMapping("/shop/orders/{orderId}/items/{itemId}/review")
    public String review(@PathVariable Long orderId, @PathVariable Long itemId,
                         @RequestParam(required = false) Integer rating, @RequestParam(required = false) String content,
                         Authentication authentication, RedirectAttributes redirect) {
        try {
            reviews.write(ShopMember.id(authentication), orderId, itemId, new ReviewRequest(rating, content));
        } catch (BusinessException refused) {
            redirect.addFlashAttribute("reviewError", refused.getMessage());
            redirect.addFlashAttribute("reviewRating", rating);
            redirect.addFlashAttribute("reviewText", content);
            return "redirect:/shop/orders/" + orderId + "?review=" + itemId + "#review";
        }
        redirect.addFlashAttribute("reviewSaved", true);
        return "redirect:/shop/orders/" + orderId + "#reviews";
    }

    @PostMapping("/shop/orders/{orderId}/reviews/{reviewId}/delete")
    public String deleteReview(@PathVariable Long orderId, @PathVariable Long reviewId, Authentication authentication) {
        reviews.delete(ShopMember.id(authentication), reviewId);
        return "redirect:/shop/orders/" + orderId + "#reviews";
    }
}
