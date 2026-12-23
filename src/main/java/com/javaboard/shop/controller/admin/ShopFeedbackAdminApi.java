package com.javaboard.shop.controller.admin;

import com.javaboard.security.menu.AdminMenu;
import com.javaboard.shop.dto.HideRequest;
import com.javaboard.shop.dto.ReplyRequest;
import com.javaboard.shop.service.ShopFeedbackAdmin;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Answers to questions, replies to reviews and hiding either (audited). */
@AdminMenu(ShopAdminMenus.REVIEWS)
@RestController
@RequestMapping("/api/admin/shop")
public class ShopFeedbackAdminApi {

    private final ShopFeedbackAdmin feedback;

    public ShopFeedbackAdminApi(ShopFeedbackAdmin feedback) {
        this.feedback = feedback;
    }

    @PutMapping("/questions/{id}/answer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void answer(@PathVariable Long id, @Valid @RequestBody ReplyRequest body) {
        feedback.answer(id, body.text());
    }

    @PutMapping("/questions/{id}/hidden")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void hideQuestion(@PathVariable Long id, @RequestBody HideRequest body) {
        feedback.hideQuestion(id, body.hidden());
    }

    @PutMapping("/reviews/{id}/reply")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reply(@PathVariable Long id, @Valid @RequestBody ReplyRequest body) {
        feedback.reply(id, body.text());
    }

    @PutMapping("/reviews/{id}/hidden")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void hideReview(@PathVariable Long id, @RequestBody HideRequest body) {
        feedback.hideReview(id, body.hidden());
    }
}
