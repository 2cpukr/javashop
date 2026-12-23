package com.javaboard.shop;

import com.javaboard.shop.service.ShopImageSize;
import com.javaboard.shop.service.ShopImageStore;
import com.javaboard.support.WebIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/** Lists and product pages get small copies of the photos, not the uploaded files. */
class ShopImageCopiesTest extends WebIntegrationTest {

    @Autowired private ShopImageStore store;

    @Test
    void aLargePhotoIsShownSmallerAndItsCopiesGoWithIt() throws Exception {
        var name = store.store(jpeg(photo(2400, 1200), 1));

        // The page's visitors come at once: one of them has the copies made, all get them.
        var answers = IntStream.range(0, 6).parallel().mapToObj(i -> get("/shop-images/s/" + name)).toList();
        assertThat(answers).allSatisfy(answer -> {
            assertThat(answer.statusCode()).isEqualTo(200);
            assertThat(answer.headers().firstValue("Cache-Control").orElse("")).contains("max-age=31536000", "immutable");
            assertThat(read(answer).getWidth()).isEqualTo(400);
        });
        var medium = get("/shop-images/m/" + name);
        assertThat(read(medium).getWidth()).isEqualTo(1000);
        assertThat(read(medium).getHeight()).isEqualTo(500);
        assertThat(medium.body().length).isLessThan(get("/shop-images/" + name).body().length);
        assertThat(get("/shop-images/x/" + name).statusCode()).isEqualTo(404);
        assertThat(get("/shop-images/s/" + "0".repeat(32) + ".jpg").statusCode()).isEqualTo(404);

        var small = store.find(name).orElseThrow().path().resolveSibling("copies").resolve(name.replace(".jpg", "-s"));
        assertThat(small).exists();
        store.delete(name);
        assertThat(small).doesNotExist();
        assertThat(get("/shop-images/s/" + name).statusCode()).isEqualTo(404);
    }

    @Test
    void aSmallPhotoIsShownAsItIs() throws Exception {
        var name = store.store(jpeg(photo(300, 300), 1));
        var answer = get("/shop-images/s/" + name);
        assertThat(answer.body()).isEqualTo(get("/shop-images/" + name).body());
        assertThat(answer.headers().firstValue("Cache-Control").orElse("")).contains("max-age=31536000");
    }

    /** A phone writes the photo lying down and says how to turn it; the copy has to stand. The left half is red. */
    @Test
    void aPhonePhotoIsUprightInItsCopies() throws Exception {
        for (int orientation : List.of(3, 6, 8)) {
            var name = store.store(jpeg(photo(2400, 1200), orientation));
            var small = read(get("/shop-images/s/" + name));
            int width = small.getWidth();
            int height = small.getHeight();
            assertThat(new int[] {width, height}).isEqualTo(orientation == 3 ? new int[] {400, 200} : new int[] {400, 800});
            var red = switch (orientation) {
                case 3 -> small.getRGB(width - 20, height / 2);
                case 6 -> small.getRGB(width / 2, 20);
                default -> small.getRGB(width / 2, height - 20);
            };
            assertThat(new Color(red).getRed()).as("orientation " + orientation).isGreaterThan(200);
            assertThat(new Color(red).getBlue()).isLessThan(60);
        }
    }

    /** The photo is open to everyone, so where it was taken does not stay in it. */
    @Test
    void theUploadedPhotoLosesWhatItSaysAboutItsPlace() throws Exception {
        var photo = ImageIO.read(new ByteArrayInputStream(jpeg(photo(60, 40), 1).getBytes()));
        var bytes = withSegment(bytes(photo), (byte) 0xFE, "zqplace 37.5665".getBytes(StandardCharsets.ISO_8859_1));
        var name = store.store(new MockMultipartFile("file", "a.jpg", "image/jpeg", bytes));
        assertThat(new String(Files.readAllBytes(store.find(name).orElseThrow().path()), StandardCharsets.ISO_8859_1))
                .doesNotContain("zqplace");
        assertThat(ShopImageStore.url(name.replace(".jpg", ".gif"), ShopImageSize.MEDIUM)).as("a GIF keeps moving")
                .doesNotContain("/m/");
    }

    private HttpResponse<byte[]> get(String path) {
        try {
            return HttpClient.newHttpClient().send(request(path).build(),
                    HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException | InterruptedException failed) {
            throw new IllegalStateException(failed);
        }
    }

    private static BufferedImage read(HttpResponse<byte[]> answer) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(answer.body()));
    }

    /** Red on the left half, blue on the right. */
    private static BufferedImage photo(int width, int height) {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        graphics.setColor(Color.RED);
        graphics.fillRect(0, 0, width / 2, height);
        graphics.setColor(Color.BLUE);
        graphics.fillRect(width / 2, 0, width - width / 2, height);
        graphics.dispose();
        return image;
    }

    private static byte[] bytes(BufferedImage image) throws IOException {
        var out = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", out);
        return out.toByteArray();
    }

    private static MockMultipartFile jpeg(BufferedImage image, int orientation) throws IOException {
        var exif = new byte[] {'E', 'x', 'i', 'f', 0, 0, 'M', 'M', 0, 42, 0, 0, 0, 8, 0, 1,
                1, 0x12, 0, 3, 0, 0, 0, 1, 0, (byte) orientation, 0, 0, 0, 0, 0, 0};
        return new MockMultipartFile("file", "a.jpg", "image/jpeg", withSegment(bytes(image), (byte) 0xE1, exif));
    }

    private static byte[] withSegment(byte[] jpeg, byte marker, byte[] content) {
        var out = new ByteArrayOutputStream();
        out.write(jpeg, 0, 2);
        out.write(0xFF);
        out.write(marker);
        out.write((content.length + 2) >> 8);
        out.write(content.length + 2);
        out.writeBytes(content);
        out.write(jpeg, 2, jpeg.length - 2);
        return out.toByteArray();
    }
}
