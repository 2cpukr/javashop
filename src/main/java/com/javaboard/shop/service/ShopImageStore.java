package com.javaboard.shop.service;

import com.javaboard.service.attachment.AttachmentStore;
import com.javaboard.service.storage.LocalFiles;
import com.javaboard.service.storage.PhotoMetadata;
import com.javaboard.service.storage.PublicImageStore;
import java.io.IOException;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;

/**
 * The shop's product images (photos and description images): files checked by content, in
 * {@code javashop.image.upload-dir} (default {@code ./data/shop-images}) up to {@code javashop.image.max-size}
 * (default 5MB), served to everyone at {@code /shop-images/<name>}, and their smaller copies ({@link ShopImageCopies})
 * at {@code /shop-images/<s or m>/<name>}. A photo keeps only its orientation: no place, camera or owner.
 */
@Component
public class ShopImageStore extends PublicImageStore {

    public static final String URL_PREFIX = "/shop-images/";

    private final Path copies;

    public ShopImageStore(@Value("${javashop.image.upload-dir:./data/shop-images}") Path directory,
                          @Value("${javashop.image.max-size:5MB}") DataSize maxSize) {
        super(directory, maxSize, URL_PREFIX);
        this.copies = directory.toAbsolutePath().normalize().resolve("copies");
    }

    @Override
    public String store(MultipartFile file) {
        var name = super.store(file);
        var path = find(name).orElseThrow().path();
        try {
            PhotoMetadata.strip(path, AttachmentStore.imageType(path).orElse(null));
            return name;
        } catch (IOException failed) {
            LocalFiles.delete(path);
            throw new IllegalStateException("Could not store an image", failed);
        } catch (RuntimeException refused) {
            LocalFiles.delete(path);
            throw refused;
        }
    }

    Path copyFolder() {
        return copies;
    }

    /** Where the image's copy of that size is, or would be ({@code name} is one this store gave). */
    Path copy(String name, ShopImageSize size) {
        return copies.resolve(name.substring(0, name.indexOf('.')) + "-" + size.key());
    }

    @Override
    public void delete(String imageFile) {
        find(imageFile).ifPresent(image -> LocalFiles.delete(withCopies(image.path(), imageFile)));
    }

    @Override
    public void deleteAfterCommit(String imageFile) {
        find(imageFile).ifPresent(image -> LocalFiles.deleteAfterCommit(withCopies(image.path(), imageFile)));
    }

    private Path[] withCopies(Path image, String name) {
        return new Path[] {image, copy(name, ShopImageSize.SMALL), copy(name, ShopImageSize.MEDIUM)};
    }

    public static String url(String storedName) {
        return storedName == null ? null : URL_PREFIX + storedName;
    }

    /** Where the image is shown in that size (null for none). A big GIF is the uploaded one, so it keeps moving. */
    public static String url(String storedName, ShopImageSize size) {
        if (storedName == null || size == ShopImageSize.MEDIUM && storedName.endsWith(".gif")) {
            return url(storedName);
        }
        return URL_PREFIX + size.key() + "/" + storedName;
    }
}
