package com.javaboard.shop.controller.admin;

import com.javaboard.controller.support.PublicImageResponses;
import com.javaboard.dto.editor.UploadedImage;
import com.javaboard.security.menu.AdminMenu;
import com.javaboard.shop.dto.CouponRequest;
import com.javaboard.shop.service.ShopCouponAdmin;
import com.javaboard.shop.service.ShopImageStore;
import com.javaboard.shop.service.ShopImages;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/** The coupons screen's API (each change audited) and the coupon zone pictures it uploads and shows back. */
@AdminMenu(ShopAdminMenus.COUPONS)
@RestController
public class ShopCouponAdminApi {

    static final String API = "/api/admin/shop/coupons";
    static final String IMAGES = "/admin/shop-coupon-images";

    private final ShopCouponAdmin coupons;
    private final ShopImages images;
    private final ShopImageStore store;

    public ShopCouponAdminApi(ShopCouponAdmin coupons, ShopImages images, ShopImageStore store) {
        this.coupons = coupons;
        this.images = images;
        this.store = store;
    }

    @PostMapping(API)
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Long> create(@Valid @RequestBody CouponRequest body) {
        return Map.of("id", coupons.create(body));
    }

    @PutMapping(API + "/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable Long id, @Valid @RequestBody CouponRequest body) {
        coupons.update(id, body);
    }

    @DeleteMapping(API + "/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        coupons.delete(id);
    }

    @PostMapping(IMAGES)
    public UploadedImage upload(@RequestParam(name = "file", required = false) MultipartFile file) {
        var uploaded = images.upload(file);
        return new UploadedImage(uploaded.id(), IMAGES + "/" + uploaded.id(), uploaded.width(), uploaded.height());
    }

    @GetMapping(IMAGES + "/{id}")
    public ResponseEntity<Resource> image(@PathVariable Long id) {
        return images.storedName(id).map(name -> PublicImageResponses.of(store, name))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
