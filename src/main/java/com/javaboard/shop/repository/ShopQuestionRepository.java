package com.javaboard.shop.repository;

import com.javaboard.shop.domain.ShopQuestion;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShopQuestionRepository extends JpaRepository<ShopQuestion, Long> {

    Page<ShopQuestion> findByProductIdAndHiddenFalseOrderByIdDesc(Long productId, Pageable page);

    Page<ShopQuestion> findByUserIdOrderByIdDesc(Long userId, Pageable page);

    /** 답변 대기 (not hidden). */
    Page<ShopQuestion> findByAnswerIsNullAndHiddenFalseOrderByIdAsc(Pageable page);

    Page<ShopQuestion> findAllByOrderByIdDesc(Pageable page);

    long countByAnswerIsNullAndHiddenFalse();

    long countByProductIdAndHiddenFalse(Long productId);

    long countByUserIdAndProductIdAndAnswerIsNull(Long userId, Long productId);
}
