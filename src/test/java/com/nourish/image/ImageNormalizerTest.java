package com.nourish.image;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.drew.imaging.ImageMetadataReader;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.GpsDirectory;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Phone photos are fixed up before the AI sees them (and before anything is stored): turned the
 * right way up using the rotation tag, stripped of hidden data such as GPS, shrunk to at most
 * 1536 pixels, and saved as JPEG. Ported from legacy-python/app/images.py.
 */
class ImageNormalizerTest {

    private static final Path IMAGES = Path.of("src/test/resources/images");
    private final ImageNormalizer normalizer = new ImageNormalizer();

    // Four colour blocks: red | green on top, blue | yellow below.
    private static final int[][] COLOURS = {{220, 20, 20}, {20, 200, 20}, {20, 20, 220}, {230, 220, 20}};
    private static final List<String> NAMES = List.of("red", "green", "blue", "yellow");

    private static BufferedImage decode(byte[] jpeg) throws Exception {
        return ImageIO.read(new ByteArrayInputStream(jpeg));
    }

    /** The name of the closest of the four colours, at one pixel. JPEG changes colours a little, so match the nearest. */
    private static String colourAt(BufferedImage image, int x, int y) {
        int rgb = image.getRGB(x, y);
        int[] pixel = {(rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF};
        int best = 0;
        long bestDistance = Long.MAX_VALUE;
        for (int i = 0; i < COLOURS.length; i++) {
            long distance = 0;
            for (int c = 0; c < 3; c++) {
                distance += (long) (COLOURS[i][c] - pixel[c]) * (COLOURS[i][c] - pixel[c]);
            }
            if (distance < bestDistance) {
                best = i;
                bestDistance = distance;
            }
        }
        return NAMES.get(best);
    }

    // One photo for each of the 8 rotation tags. The expected size and colours come from running
    // Python's ImageOps.exif_transpose on the same files (orientation-expected.json).
    @ParameterizedTest(name = "rotation tag {0}")
    @ValueSource(ints = {1, 2, 3, 4, 5, 6, 7, 8})
    void turnsThePhotoTheRightWayUp(int tag) throws Exception {
        JsonNode expected = JsonMapper.builder().build()
                .readTree(IMAGES.resolve("orientation-expected.json").toFile()).get(String.valueOf(tag));

        BufferedImage result = decode(normalizer.normalize(Files.readAllBytes(IMAGES.resolve("orientation-" + tag + ".jpg"))));

        assertThat(result.getWidth()).isEqualTo(expected.get("size").get(0).asInt());
        assertThat(result.getHeight()).isEqualTo(expected.get("size").get(1).asInt());
        int w = result.getWidth();
        int h = result.getHeight();
        List<String> quarters = List.of(
                colourAt(result, w / 4, h / 4), colourAt(result, 3 * w / 4, h / 4),
                colourAt(result, w / 4, 3 * h / 4), colourAt(result, 3 * w / 4, 3 * h / 4));
        assertThat(quarters).containsExactlyElementsOf(
                List.of(expected.get("quarters").get(0).asString(), expected.get("quarters").get(1).asString(),
                        expected.get("quarters").get(2).asString(), expected.get("quarters").get(3).asString()));
    }

    // The source photos carry a GPS position. A resident's room is private, so it must not survive.
    @Test
    void removesTheGpsPosition() throws Exception {
        byte[] original = Files.readAllBytes(IMAGES.resolve("orientation-6.jpg"));
        assertThat(hasGps(original)).as("the test photo has GPS to begin with").isTrue();

        assertThat(hasGps(normalizer.normalize(original))).isFalse();
    }

    private static boolean hasGps(byte[] jpeg) throws Exception {
        Metadata metadata = ImageMetadataReader.readMetadata(new ByteArrayInputStream(jpeg));
        return metadata.containsDirectoryOfType(GpsDirectory.class);
    }

    private static byte[] encode(BufferedImage image, String format) throws Exception {
        var out = new ByteArrayOutputStream();
        ImageIO.write(image, format, out);
        return out.toByteArray();
    }

    @Test
    void shrinksALargePhotoToFitIn1536PixelsKeepingItsShape() throws Exception {
        var big = new BufferedImage(3000, 2000, BufferedImage.TYPE_INT_RGB);

        BufferedImage result = decode(normalizer.normalize(encode(big, "jpg")));

        assertThat(result.getWidth()).isEqualTo(1536);
        assertThat(result.getHeight()).isEqualTo(1024);
    }

    @Test
    void aTallPhotoIsLimitedByItsHeight() throws Exception {
        var tall = new BufferedImage(1000, 3000, BufferedImage.TYPE_INT_RGB);

        BufferedImage result = decode(normalizer.normalize(encode(tall, "jpg")));

        assertThat(result.getHeight()).isEqualTo(1536);
        assertThat(result.getWidth()).isEqualTo(512);
    }

    // Python's thumbnail() only shrinks.
    @Test
    void neverEnlargesASmallPhoto() throws Exception {
        var small = new BufferedImage(200, 100, BufferedImage.TYPE_INT_RGB);

        BufferedImage result = decode(normalizer.normalize(encode(small, "jpg")));

        assertThat(result.getWidth()).isEqualTo(200);
        assertThat(result.getHeight()).isEqualTo(100);
    }

    // The app sends JPEG, but a PNG (which may have transparency) is converted to a plain JPEG too.
    @Test
    void convertsAPngToJpeg() throws Exception {
        var png = new BufferedImage(40, 40, BufferedImage.TYPE_INT_ARGB);

        byte[] result = normalizer.normalize(encode(png, "png"));

        assertThat(result[0] & 0xFF).isEqualTo(0xFF); // a JPEG file starts with the bytes FF D8
        assertThat(result[1] & 0xFF).isEqualTo(0xD8);
        assertThat(decode(result).getWidth()).isEqualTo(40);
    }

    // The messages are shown to staff, so they match Python's word for word.
    @Test
    void anEmptyFileIsRejected() {
        assertThatThrownBy(() -> normalizer.normalize(new byte[0]))
                .isInstanceOf(InvalidImageException.class).hasMessage("empty file");
    }

    @Test
    void textThatIsNotAnImageIsRejected() {
        assertThatThrownBy(() -> normalizer.normalize("not an image".getBytes()))
                .isInstanceOf(InvalidImageException.class).hasMessage("not a readable image");
    }

    @Test
    void aFileOver10MbIsRejected() {
        assertThatThrownBy(() -> normalizer.normalize(new byte[10 * 1024 * 1024 + 1]))
                .isInstanceOf(InvalidImageException.class).hasMessage("image larger than 10 MB");
    }

    @Test
    void exactly10MbIsNotTooLarge() {
        // Not a real image, so it fails later with a different message. The point is it is not "too large".
        assertThatThrownBy(() -> normalizer.normalize(new byte[10 * 1024 * 1024]))
                .isInstanceOf(InvalidImageException.class).hasMessage("not a readable image");
    }
}
