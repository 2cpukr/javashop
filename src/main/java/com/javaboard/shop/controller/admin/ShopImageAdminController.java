package com.javaboard.shop.controller.admin;

import com.javaboard.controller.support.PublicImageResponses;
import com.javaboard.dto.editor.UploadedImage;
import com.javaboard.security.menu.AdminMenu;
import com.javaboard.shop.service.ShopImageStore;
import com.javaboard.shop.service.ShopImages;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Product photos and description images: uploaded with the product form's CSRF token and shown back to it. */
@AdminMenu(ShopAdminMenus.PRODUCTS)
@RestController
public class ShopImageAdminController {

    private final ShopImages images;
    private final ShopImageStore store;

    public ShopImageAdminController(ShopImages images, ShopImageStore store) {
        this.images = images;
        this.store = store;
    }

    @PostMapping(ShopImages.ADMIN_URL)
    public UploadedImage upload(@RequestParam(name = "file", required = false) MultipartFile file) {
        return images.upload(file);
    }

    @GetMapping(ShopImages.ADMIN_URL + "/{id}")
    public ResponseEntity<Resource> image(@PathVariable Long id) {
        return images.storedName(id).map(name -> PublicImageResponses.of(store, name))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
