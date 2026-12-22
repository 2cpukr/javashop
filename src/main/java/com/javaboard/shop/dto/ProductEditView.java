package com.javaboard.shop.dto;

import com.javaboard.dto.editor.EditorFormView;
import com.javaboard.shop.service.ShopImages;
import java.util.List;

/** The product edit page: the product (null when adding), its photos in order and the description's editor. */
public record ProductEditView(AdminProductView product, List<ShopImages.Photo> photos, EditorFormView editor) {
}
