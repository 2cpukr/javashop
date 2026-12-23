package com.javaboard.shop.service;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.member.MemberDisplayNames;
import com.javaboard.shop.admin.ShopAuditAction;
import com.javaboard.shop.domain.NameMask;
import com.javaboard.shop.domain.OrderStatus;
import com.javaboard.shop.domain.ShopOrder;
import com.javaboard.shop.domain.ShopOrderItem;
import com.javaboard.shop.domain.ShopReview;
import com.javaboard.shop.domain.ShopShipment;
import com.javaboard.shop.dto.ReviewRequest;
import com.javaboard.shop.dto.ReviewSummary;
import com.javaboard.shop.dto.ReviewView;
import com.javaboard.shop.dto.ReviewableItem;
import com.javaboard.shop.repository.ShopOrderItemRepository;
import com.javaboard.shop.repository.ShopOrderRepository;
import com.javaboard.shop.repository.ShopReviewRepository;
import com.javaboard.shop.repository.ShopShipmentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Product reviews: a member reviews each product line of an order they received (a delivered parcel, an installation
 * done, or a finished order), once, and may change or delete it; the product page shows them with the writer's
 * nickname partly hidden. Extras bought with an option are not reviewed on their own.
 */
@Service
@Transactional
public class ShopReviews {

    public static final int PAGE_SIZE = 10;

    private final ShopReviewRepository reviews;
    private final ShopOrderRepository orders;
    private final ShopOrderItemRepository orderItems;
    private final ShopShipmentRepository shipments;
    private final MemberDisplayNames names;
    private final OrderSupport support;

    public ShopReviews(ShopReviewRepository reviews, ShopOrderRepository orders, ShopOrderItemRepository orderItems,
                       ShopShipmentRepository shipments, MemberDisplayNames names, OrderSupport support) {
        this.reviews = reviews;
        this.orders = orders;
        this.orderItems = orderItems;
        this.shipments = shipments;
        this.names = names;
        this.support = support;
    }

    /** The shown reviews of a product, newest first ({@code page} from 1). */
    @Transactional(readOnly = true)
    public Page<ReviewView> page(Long productId, Long viewerId, int page) {
        var found = reviews.findByProductIdAndHiddenFalseOrderByIdDesc(productId,
                PageRequest.of(Math.max(page, 1) - 1, PAGE_SIZE));
        var nicknames = names.of(found.getContent().stream().map(ShopReview::getUserId).distinct().toList());
        return found.map(review -> new ReviewView(review.getId(),
                NameMask.middle(MemberDisplayNames.nameOf(nicknames, review.getUserId())), review.getRating(),
                review.getContent(), review.getOptionLabel(), review.getCreatedAt(), review.getReply(),
                review.getUserId().equals(viewerId)));
    }

    @Transactional(readOnly = true)
    public ReviewSummary summary(Long productId) {
        var row = reviews.summary(productId).stream().findFirst().orElse(null);
        if (row == null || row[0] == null || ((Number) row[0]).longValue() == 0) {
            return ReviewSummary.NONE;
        }
        return new ReviewSummary(((Number) row[0]).longValue(), ((Number) row[1]).doubleValue());
    }

    /** The shown reviews of each product that has any (one query). */
    @Transactional(readOnly = true)
    public Map<Long, ReviewSummary> summaries(java.util.Collection<Long> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        return reviews.summaries(productIds).stream().collect(Collectors.toMap(row -> (Long) row[0],
                row -> new ReviewSummary(((Number) row[1]).longValue(), ((Number) row[2]).doubleValue())));
    }

    /** The order's received products the member can review, with what they wrote. */
    @Transactional(readOnly = true)
    public List<ReviewableItem> reviewable(Long userId, Long orderId) {
        var order = orders.findByIdAndUserId(orderId, userId).orElse(null);
        if (order == null) {
            return List.of();
        }
        var items = received(order);
        if (items.isEmpty()) {
            return List.of();
        }
        Map<Long, ShopReview> written = reviews.findByOrderItemIdIn(items.stream().map(ShopOrderItem::getId).toList())
                .stream().collect(Collectors.toMap(ShopReview::getOrderItemId, Function.identity()));
        return items.stream().map(item -> {
            var review = written.get(item.getId());
            return new ReviewableItem(item.getId(), item.getProductName(), review == null ? null : review.getId(),
                    review == null ? null : review.getRating(), review == null ? null : review.getContent());
        }).toList();
    }

    /** Writes or changes the review of a received product line of the member's order. */
    public ShopReview write(Long userId, Long orderId, Long itemId, ReviewRequest request) {
        var member = support.members().requireActive(userId);
        var rating = request.rating();
        if (rating == null || rating < 1 || rating > 5) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "rating", "별점을 1~5개 골라 주세요.");
        }
        var content = ShopFeedbackText.require(request.content(), "content", "후기");
        var order = orders.findByIdAndUserId(orderId, userId).orElseThrow(ShopReviews::notReviewable);
        var item = received(order).stream().filter(line -> line.getId().equals(itemId)).findFirst()
                .orElseThrow(ShopReviews::notReviewable);
        var review = reviews.findByOrderItemId(itemId)
                .orElseGet(() -> new ShopReview(item.getProductId(), item.getId(), userId, optionLabel(item)));
        review.write(rating, content);
        review = reviews.save(review);
        support.audit().recordMemberAction(ShopAuditAction.SHOP_REVIEW_WRITE, member,
                "review=" + review.getId() + ",product=" + item.getProductId());
        return review;
    }

    public void delete(Long userId, Long reviewId) {
        var member = support.members().requireActive(userId);
        var review = reviews.findById(reviewId).filter(found -> found.getUserId().equals(userId))
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "후기를 찾을 수 없습니다."));
        reviews.delete(review);
        support.audit().recordMemberAction(ShopAuditAction.SHOP_REVIEW_DELETE, member, "review=" + reviewId);
    }

    /**
     * The lines the member has received: all of a finished order; while it is on its way, the products of a
     * delivered parcel and, once installed, the installed ones. Extras and canceled orders are left out.
     */
    private List<ShopOrderItem> received(ShopOrder order) {
        if (order.getStatus() != OrderStatus.SHIPPING && order.getStatus() != OrderStatus.DONE) {
            return List.of();
        }
        var items = orderItems.findByOrderIdOrderById(order.getId()).stream()
                .filter(item -> !item.isOptionExtra()).toList();
        if (order.getStatus() == OrderStatus.DONE) {
            return items;
        }
        var delivered = shipments.findByOrderIdOrderById(order.getId()).stream()
                .filter(parcel -> parcel.getDeliveredAt() != null).map(ShopShipment::getId)
                .collect(Collectors.toSet());
        return items.stream().filter(item -> item.isInstall() ? order.getInstalledAt() != null
                : item.getShipmentId() != null && delivered.contains(item.getShipmentId())).toList();
    }

    /** "32GB" of "서버 (32GB)": the option the member bought, kept with the review. */
    static String optionLabel(ShopOrderItem item) {
        var name = item.getProductName();
        if (item.getOptionId() == null || !name.endsWith(")")) {
            return null;
        }
        var start = name.lastIndexOf(" (");
        return start < 0 ? null : name.substring(start + 2, name.length() - 1);
    }

    private static BusinessException notReviewable() {
        return new BusinessException(HttpStatus.BAD_REQUEST, "받은 상품만 후기를 쓸 수 있습니다.");
    }
}
