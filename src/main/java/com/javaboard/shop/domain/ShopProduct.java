package com.javaboard.shop.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * A product for sale. Prices are whole won. A product may offer installation ("설치까지") for {@link #getInstallFee()}
 * on top of its price; a hidden one is left out of every visitor page and API. Lists read {@code ProductCard}, never
 * this entity, so they do not load the description.
 */
@Entity
@Table(name = "shop_products")
public class ShopProduct {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "category_id")
    private Long categoryId;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    /** The web editor's document (Tiptap JSON), or null for a plain text description. */
    @Column(name = "description_doc", columnDefinition = "TEXT")
    private String descriptionDoc;

    /** The stored name of the first photo, shown on lists and in the cart; null without photos. */
    @Column(name = "cover_image", length = 60)
    private String coverImage;

    @Column(nullable = false)
    private long price;

    @Column(name = "shipping_fee", nullable = false)
    private long shippingFee;

    @Column(nullable = false)
    private int stock;

    @Column(name = "install_available", nullable = false)
    private boolean installAvailable;

    @Column(name = "install_fee", nullable = false)
    private long installFee;

    @Column(nullable = false)
    private boolean visible = true;

    /** The choices' names and values as the admin page edits them again ("메모리:16GB,32GB" a line), or null. */
    @Column(name = "option_groups", length = 600)
    private String optionGroups;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ShopProduct() {
    }

    public ShopProduct(Long categoryId, String name, String description, long price, long shippingFee, int stock) {
        this.categoryId = categoryId;
        this.name = name;
        this.description = description;
        this.price = price;
        this.shippingFee = shippingFee;
        this.stock = stock;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    /** Changes what the shop's administrators edit (installation and visibility are set apart). */
    public void change(Long categoryId, String name, String description, long price, long shippingFee, int stock) {
        this.categoryId = categoryId;
        this.name = name;
        this.description = description;
        this.price = price;
        this.shippingFee = shippingFee;
        this.stock = stock;
    }

    /** The description written in the web editor: its document and its plain text (search, the app, the cart). */
    public void describe(String doc, String text) {
        this.descriptionDoc = doc;
        this.description = text;
    }

    public void setCoverImage(String coverImage) { this.coverImage = coverImage; }

    /** Offers installation for the given fee, or none with {@code null}. */
    public void offerInstallation(Long fee) {
        this.installAvailable = fee != null;
        this.installFee = fee != null ? fee : 0;
    }

    public void setVisible(boolean visible) { this.visible = visible; }

    /** The choices' names and values (null without choices) and the stock (with choices, theirs on sale summed). */
    public void setOptions(String optionGroups, int stock) {
        this.optionGroups = optionGroups;
        this.stock = stock;
    }

    public String getOptionGroups() { return optionGroups; }

    public Long getId() { return id; }
    public Long getCategoryId() { return categoryId; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getDescriptionDoc() { return descriptionDoc; }
    public String getCoverImage() { return coverImage; }
    public long getPrice() { return price; }
    public long getShippingFee() { return shippingFee; }
    public int getStock() { return stock; }
    public boolean isInstallAvailable() { return installAvailable; }
    public long getInstallFee() { return installFee; }
    public boolean isVisible() { return visible; }
    public boolean isSoldOut() { return stock <= 0; }
}
