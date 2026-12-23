package com.javaboard.shop.service;

import com.javaboard.dto.editor.UploadedImage;
import com.javaboard.exception.BusinessException;
import com.javaboard.service.editor.RenderContext;
import com.javaboard.service.storage.ImageDimensions;
import com.javaboard.service.storage.LocalFiles;
import com.javaboard.service.system.JobLabel;
import com.javaboard.shop.domain.ShopImage;
import com.javaboard.shop.dto.ProductPhoto;
import com.javaboard.shop.repository.ShopImageRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

/**
 * Product images uploaded by the shop's administrators (as javaboard's popup images): loose until a product is saved
 * with them, then its photos (in order) and description images; ones it no longer shows are deleted, and loose ones
 * after a day. The admin editor shows them from {@value #ADMIN_URL}{@code /<id>}, shop pages from {@code /shop-images/}.
 */
@Service
public class ShopImages {

    public static final String ADMIN_URL = "/admin/shop-images";
    /** Photos a product may have. */
    public static final int MAX_PHOTOS = 10;
    static final Duration LOOSE_FOR = Duration.ofDays(1);

    /** A product's photo as the edit page shows it. */
    public record Photo(Long id, String url) {
    }

    private final ShopImageRepository images;
    private final ShopImageStore store;
    private final ShopImageCopies copies;

    public ShopImages(ShopImageRepository images, ShopImageStore store, ShopImageCopies copies) {
        this.images = images;
        this.store = store;
        this.copies = copies;
    }

    public long maxBytes() {
        return store.maxBytes();
    }

    @Transactional
    public UploadedImage upload(MultipartFile file) {
        var name = store.store(file);
        var path = store.find(name).orElseThrow().path();
        var size = ImageDimensions.of(path).filter(found -> found.width > 0 && found.height > 0).orElse(null);
        if (size == null) {
            LocalFiles.delete(path);
            throw new BusinessException(HttpStatus.BAD_REQUEST, "file", "이미지의 크기를 읽을 수 없습니다. 다른 파일을 고르세요.");
        }
        LocalFiles.deleteOnRollback(path);
        prepareAfterCommit(name);
        var image = images.save(new ShopImage(name, size.width, size.height));
        return new UploadedImage(image.getId(), ADMIN_URL + "/" + image.getId(), size.width, size.height);
    }

    /** Makes the smaller copies beside the request, once its transaction gave back the database connection. */
    private void prepareAfterCommit(String name) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                Thread.ofVirtual().name("shop-image-copies").start(() -> copies.prepare(name));
            }
        });
    }

    @Transactional(readOnly = true)
    public Optional<String> storedName(Long id) {
        return images.findById(id).map(ShopImage::getStoredName);
    }

    @Transactional(readOnly = true)
    public List<Photo> photos(Long productId) {
        return images.findByProductIdAndPhotoTrueOrderBySortOrderAscIdAsc(productId).stream()
                .map(image -> new Photo(image.getId(), ADMIN_URL + "/" + image.getId())).toList();
    }

    @Transactional(readOnly = true)
    public List<ProductPhoto> gallery(Long productId) {
        return images.findByProductIdAndPhotoTrueOrderBySortOrderAscIdAsc(productId).stream()
                .map(image -> ProductPhoto.of(image.getStoredName())).toList();
    }

    /** The description images of a product as its page shows them (image id to image). */
    @Transactional(readOnly = true)
    public Map<Long, RenderContext.ImageView> shown(Long productId) {
        var shown = new HashMap<Long, RenderContext.ImageView>();
        for (var image : images.findByProductId(productId)) {
            shown.put(image.getId(), new RenderContext.ImageView(ShopImageStore.url(image.getStoredName(), ShopImageSize.MEDIUM),
                    image.getWidth(), image.getHeight()));
        }
        return shown;
    }

    /**
     * Ties the photos (in order) and the description images to the product, deletes its images it no longer shows,
     * and returns the stored name of the first photo (null without photos). Refuses images of another product.
     */
    public String keep(Long productId, List<Long> photoIds, Set<Long> bodyImages) {
        var photos = new ArrayList<>(new LinkedHashSet<>(photoIds == null ? List.<Long>of() : photoIds));
        if (photos.size() > MAX_PHOTOS) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "photoIds", "사진은 " + MAX_PHOTOS + "장까지 올릴 수 있습니다.");
        }
        var wanted = new HashSet<Long>(photos);
        wanted.addAll(bodyImages);
        var usable = new HashMap<Long, ShopImage>();
        if (!wanted.isEmpty()) {
            images.findUsable(wanted, productId).forEach(image -> usable.put(image.getId(), image));
        }
        if (!usable.keySet().containsAll(wanted)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "photoIds", "올린 이미지를 찾을 수 없습니다. 다시 올려 주세요.");
        }
        for (int i = 0; i < photos.size(); i++) {
            usable.get(photos.get(i)).belongTo(productId, true, i + 1);
        }
        for (var id : bodyImages) {
            if (!photos.contains(id)) {
                usable.get(id).belongTo(productId, false, 0);
            }
        }
        delete(images.findByProductId(productId).stream().filter(image -> !wanted.contains(image.getId())).toList());
        return photos.isEmpty() ? null : usable.get(photos.getFirst()).getStoredName();
    }

    /**
     * Makes the image (just uploaded, or already the coupon's) the coupon zone picture of the coupon, deletes its
     * other pictures and returns the stored name; {@code imageId} null deletes them all and returns null.
     */
    @Transactional
    public String keepForCoupon(Long couponId, Long imageId) {
        ShopImage kept = null;
        if (imageId != null) {
            kept = images.findById(imageId)
                    .filter(image -> image.getProductId() == null
                            && (image.getCouponId() == null || couponId.equals(image.getCouponId())))
                    .orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, "imageId", "올린 그림을 찾을 수 없습니다. 다시 올려 주세요."));
            kept.belongToCoupon(couponId);
        }
        var keptId = kept == null ? null : kept.getId();
        delete(images.findByCouponId(couponId).stream().filter(image -> !image.getId().equals(keptId)).toList());
        return kept == null ? null : kept.getStoredName();
    }

    @JobLabel("안 쓰는 쇼핑몰 이미지 지우기")
    @Scheduled(fixedDelayString = "${javaboard.editor.cleanup-interval:1h}")
    @Transactional
    public void removeLoose() {
        delete(images.findLooseBefore(Instant.now().minus(LOOSE_FOR)));
    }

    private void delete(List<ShopImage> unused) {
        images.deleteAll(unused);
        unused.forEach(image -> store.deleteAfterCommit(image.getStoredName()));
    }
}
