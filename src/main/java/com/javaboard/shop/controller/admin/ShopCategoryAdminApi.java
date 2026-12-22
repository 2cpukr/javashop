package com.javaboard.shop.controller.admin;

import com.javaboard.dto.common.MoveDirection;
import com.javaboard.dto.common.MoveRequest;
import com.javaboard.security.menu.AdminMenu;
import com.javaboard.shop.dto.CategoryRequest;
import com.javaboard.shop.service.ShopCategoryAdmin;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The categories screen's API (each change audited). */
@AdminMenu(ShopAdminMenus.CATEGORIES)
@RestController
@RequestMapping("/api/admin/shop/categories")
public class ShopCategoryAdminApi {

    private final ShopCategoryAdmin categories;

    public ShopCategoryAdminApi(ShopCategoryAdmin categories) {
        this.categories = categories;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Long> create(@Valid @RequestBody CategoryRequest body) {
        return Map.of("id", categories.create(body));
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rename(@PathVariable Long id, @Valid @RequestBody CategoryRequest body) {
        categories.rename(id, body);
    }

    /** One place up or down (javaboard's ▲▼ buttons); nothing at either end. */
    @PatchMapping("/{id}/place")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void place(@PathVariable Long id, @Valid @RequestBody MoveRequest body) {
        categories.move(id, body.direction() == MoveDirection.UP);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        categories.delete(id);
    }
}
