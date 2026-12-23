package com.javaboard.shop.service;

import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * How a JPEG photo has to be turned to be upright (the EXIF orientation phones write): browsers do it for the photo
 * itself, but a redrawn copy carries no EXIF data, so it has to be drawn upright. The mirrored orientations, which
 * cameras do not write, count as none.
 */
enum PhotoTurn {
    NONE(0), RIGHT(1), HALF(2), LEFT(3);

    private static final int HEAD = 128 * 1024;
    private static final int ORIENTATION_TAG = 0x0112;

    private final int quarters;

    PhotoTurn(int quarters) {
        this.quarters = quarters;
    }

    boolean sideways() {
        return quarters % 2 == 1;
    }

    static PhotoTurn of(Path image) {
        try (var in = Files.newInputStream(image)) {
            return switch (orientation(in.readNBytes(HEAD))) {
                case 3 -> HALF;
                case 6 -> RIGHT;
                case 8 -> LEFT;
                default -> NONE;
            };
        } catch (IOException | IndexOutOfBoundsException unreadable) {
            return NONE;
        }
    }

    /** Goes through the JPEG's segments to its EXIF one; 1 (upright) without it. */
    private static int orientation(byte[] bytes) {
        var data = ByteBuffer.wrap(bytes);
        if (bytes.length < 4 || data.getShort(0) != (short) 0xFFD8) {
            return 1;
        }
        for (int at = 2; at + 4 <= bytes.length && data.get(at) == (byte) 0xFF && data.get(at + 1) != (byte) 0xDA;
                at += 2 + (data.getShort(at + 2) & 0xFFFF)) {
            if (data.get(at + 1) == (byte) 0xE1
                    && new String(bytes, at + 4, 6, StandardCharsets.ISO_8859_1).equals("Exif\0\0")) {
                return fromTiff(data, at + 10);
            }
        }
        return 1;
    }

    private static int fromTiff(ByteBuffer data, int tiff) {
        data.order(data.get(tiff) == 'I' ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
        int directory = tiff + data.getInt(tiff + 4);
        int entries = data.getShort(directory) & 0xFFFF;
        for (int i = 0; i < entries; i++) {
            int entry = directory + 2 + i * 12;
            if ((data.getShort(entry) & 0xFFFF) == ORIENTATION_TAG) {
                return data.getShort(entry + 8);
            }
        }
        return 1;
    }

    /** The picture turned clockwise. */
    BufferedImage apply(BufferedImage picture) {
        int width = picture.getWidth();
        int height = picture.getHeight();
        var turned = new BufferedImage(sideways() ? height : width, sideways() ? width : height, BufferedImage.TYPE_INT_RGB);
        var turn = new AffineTransform();
        turn.translate(turned.getWidth() / 2.0, turned.getHeight() / 2.0);
        turn.quadrantRotate(quarters);
        turn.translate(-width / 2.0, -height / 2.0);
        var graphics = turned.createGraphics();
        try {
            graphics.drawImage(picture, turn, null);
        } finally {
            graphics.dispose();
        }
        return turned;
    }
}
