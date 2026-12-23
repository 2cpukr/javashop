package com.javaboard.shop.service;

import com.javaboard.domain.attachment.StoredFile;
import com.javaboard.domain.common.ImageType;
import com.javaboard.service.attachment.AttachmentStore;
import com.javaboard.service.attachment.ThumbnailSlots;
import com.javaboard.service.storage.ImageDimensions;
import com.javaboard.service.storage.ImageReaders;
import com.javaboard.service.storage.LocalFiles;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.awt.Dimension;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;

/**
 * The smaller copies of product images that lists and product pages show instead of the uploaded photo (up to 5MB each):
 * made by javaboard's {@link AttachmentStore} right after the upload, or when one is first asked for (images uploaded
 * before there were copies). At most {@link ThumbnailSlots} are made at once. They are kept beside the images
 * ({@link ShopImageStore#copy}) and go with them.
 */
@Component
public class ShopImageCopies {

    /** An image to send: the file and whether it is the final answer ({@code false}: the copy could not be made now). */
    public record Shown(Path path, String mediaType, boolean lasting) {
    }

    private static final Logger log = LoggerFactory.getLogger(ShopImageCopies.class);

    private final ShopImageStore store;
    private final ThumbnailSlots slots;
    /** Works on one picture under a random name, so a copy is moved to its own name only once it is whole. */
    private final AttachmentStore workshop;
    private final ConcurrentHashMap<String, Object> making = new ConcurrentHashMap<>();

    public ShopImageCopies(ShopImageStore store, ThumbnailSlots slots) {
        this.store = store;
        this.slots = slots;
        this.workshop = new AttachmentStore(store.copyFolder().resolve("making"));
    }

    /** The image in that size: its copy, or the image itself when it is not wider; empty for an unknown name. */
    public Optional<Shown> shown(String name, ShopImageSize size) {
        var original = store.find(name).orElse(null);
        if (original == null) {
            return Optional.empty();
        }
        var copy = store.copy(name, size);
        if (!Files.isRegularFile(copy) && wider(original.path(), size)) {
            make(name, original.path());
        }
        if (!Files.isRegularFile(copy)) {
            return Optional.of(new Shown(original.path(), original.mediaType(), !wider(original.path(), size)));
        }
        try {
            return AttachmentStore.imageType(copy).map(type -> new Shown(copy, type.mediaType(), true));
        } catch (IOException gone) {
            return Optional.of(new Shown(original.path(), original.mediaType(), false));
        }
    }

    /** Makes the copies an image needs and does not have (just uploaded). */
    public void prepare(String name) {
        shown(name, ShopImageSize.SMALL);
        shown(name, ShopImageSize.MEDIUM);
    }

    private static boolean wider(Path image, ShopImageSize size) {
        return shownSize(image).filter(found -> found.width > size.width()).isPresent();
    }

    /** The picture's size as it is shown, with the turn a phone's photo asks for. */
    private static Optional<Dimension> shownSize(Path image) {
        return ImageDimensions.of(image).map(size -> PhotoTurn.of(image).sideways() ? new Dimension(size.height, size.width) : size);
    }

    /** One maker for a picture at a time on this server; the others wait for its copies. */
    private void make(String name, Path original) {
        var lock = making.computeIfAbsent(name, any -> new Object());
        try {
            synchronized (lock) {
                if (!Files.isRegularFile(store.copy(name, ShopImageSize.SMALL))) {
                    slots.run(() -> {
                        copy(name, original);
                        return true;
                    });
                }
            }
        } finally {
            making.remove(name, lock);
        }
    }

    private void copy(String name, Path original) {
        var working = LocalFiles.randomName();
        var source = store.copyFolder().resolve("making").resolve(working.substring(0, 2)).resolve(working);
        String medium = null;
        try {
            Files.createDirectories(source.getParent());
            var size = upright(original, source);
            var made = workshop.makeCopies(new StoredFile(working, name, Files.size(source),
                    AttachmentStore.imageType(source).orElse(ImageType.PNG), size.width, size.height, null), ShopImageSize.MEDIUM.width());
            medium = made.map(AttachmentStore.Copies::thumbnailName).orElse(null);
            if (medium != null) {
                move(workshop.find(medium), store.copy(name, ShopImageSize.MEDIUM));
            }
            if (made.isPresent() && size.width > ShopImageSize.SMALL.width()) {
                move(workshop.findSmall(working, null).filter(path -> !path.equals(source)), store.copy(name, ShopImageSize.SMALL));
            }
        } catch (IOException | RuntimeException failed) {
            log.warn("Could not make the smaller copies of a shop image; it stays shown as uploaded: {}", failed.toString());
        } finally {
            LocalFiles.delete(workshop.paths(working, medium));
        }
    }

    /** Puts the picture to copy at {@code source}: the image itself, or drawn upright when its EXIF data says to turn it. */
    private static Dimension upright(Path original, Path source) throws IOException {
        var size = ImageDimensions.of(original).orElseThrow(() -> new IOException("No size"));
        var turn = PhotoTurn.of(original);
        if (turn == PhotoTurn.NONE) {
            Files.copy(original, source);
            return size;
        }
        // Sideways, the copy's width comes from the photo's height.
        int width = turn.sideways() ? (int) ((long) ShopImageSize.MEDIUM.width() * size.width / size.height) : ShopImageSize.MEDIUM.width();
        var picture = turn.apply(ImageReaders.readScaled(original, width).orElseThrow(() -> new IOException("Too large to turn")));
        ImageIO.write(picture, "png", source.toFile());
        return new Dimension(picture.getWidth(), picture.getHeight());
    }

    private static void move(Optional<Path> made, Path target) throws IOException {
        if (made.isPresent()) {
            Files.move(made.get(), target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
