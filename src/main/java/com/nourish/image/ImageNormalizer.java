package com.nourish.image;

import com.drew.imaging.ImageMetadataReader;
import com.drew.metadata.exif.ExifIFD0Directory;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import org.springframework.stereotype.Component;

/**
 * Fixes up a phone photo before the AI sees it. Ported from legacy-python/app/images.py.
 *
 *   1. Turn it the right way up. Phones store the rotation in a tag instead of rotating the
 *      pixels, and Java's ImageIO ignores that tag, so it is read here.
 *   2. Shrink it to fit in 1536 x 1536 pixels (never enlarge it). Enough detail for small
 *      leftovers, and less to upload.
 *   3. Save it again as a JPEG. Writing a new file leaves out the hidden data of the old one,
 *      including the GPS position, which in a care home would reveal where a resident lives.
 */
@Component
public class ImageNormalizer {

    static final int MAX_UPLOAD_BYTES = 10 * 1024 * 1024;
    static final int MAX_IMAGE_SIDE = 1536;
    private static final float JPEG_QUALITY = 0.85f;

    /** The cleaned-up photo as JPEG bytes, or an InvalidImageException saying what is wrong. */
    public byte[] normalize(byte[] data) {
        if (data == null || data.length == 0) {
            throw new InvalidImageException("empty file");
        }
        if (data.length > MAX_UPLOAD_BYTES) {
            throw new InvalidImageException("image larger than 10 MB");
        }
        BufferedImage image = read(data);
        image = rotate(image, orientationOf(data));
        image = shrink(image);
        return writeJpeg(image);
    }

    private static BufferedImage read(byte[] data) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(data));
            if (image == null) {
                throw new InvalidImageException("not a readable image"); // no reader understood the bytes
            }
            return image;
        } catch (IOException | RuntimeException e) {
            if (e instanceof InvalidImageException invalid) {
                throw invalid;
            }
            throw new InvalidImageException("not a readable image");
        }
    }

    /** The EXIF rotation tag, 1 to 8. 1 means "already the right way up", and is also used when there is no tag. */
    private static int orientationOf(byte[] data) {
        try {
            var directory = ImageMetadataReader.readMetadata(new ByteArrayInputStream(data))
                    .getFirstDirectoryOfType(ExifIFD0Directory.class);
            if (directory != null && directory.containsTag(ExifIFD0Directory.TAG_ORIENTATION)) {
                return directory.getInt(ExifIFD0Directory.TAG_ORIENTATION);
            }
        } catch (Exception e) {
            // A PNG has no EXIF, and a broken tag is not worth rejecting the photo for.
        }
        return 1;
    }

    /**
     * Applies the EXIF rotation tag. The eight values are the eight ways a camera can be held:
     *   1 normal   2 mirrored   3 upside down   4 upside down and mirrored
     *   5 to 8: turned on its side (the width and height swap)
     * Each case is a small matrix that says where a pixel at (x, y) ends up.
     */
    private static BufferedImage rotate(BufferedImage image, int orientation) {
        int w = image.getWidth();
        int h = image.getHeight();
        AffineTransform t = switch (orientation) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, w, 0);   // mirror left to right
            case 3 -> new AffineTransform(-1, 0, 0, -1, w, h);  // turn 180 degrees
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, h);   // mirror top to bottom
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);    // mirror along the diagonal
            case 6 -> new AffineTransform(0, 1, -1, 0, h, 0);   // turn 90 degrees clockwise
            case 7 -> new AffineTransform(0, -1, -1, 0, h, w);  // the other diagonal
            case 8 -> new AffineTransform(0, -1, 1, 0, 0, w);   // turn 90 degrees counter-clockwise
            default -> null;                                    // 1, or a value that makes no sense
        };
        if (t == null) {
            return toRgb(image);
        }
        boolean sideways = orientation >= 5;
        var result = new BufferedImage(sideways ? h : w, sideways ? w : h, BufferedImage.TYPE_INT_RGB);
        var g = result.createGraphics();
        // Nearest neighbour: a turn only moves pixels, it must not blur them.
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(image, t, null);
        g.dispose();
        return result;
    }

    // Python's convert("RGB"): three colour channels, no transparency.
    private static BufferedImage toRgb(BufferedImage image) {
        if (image.getType() == BufferedImage.TYPE_INT_RGB) {
            return image;
        }
        var result = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        var g = result.createGraphics();
        g.drawImage(image, 0, 0, null);
        g.dispose();
        return result;
    }

    /** Like Pillow's thumbnail(): fit inside the box, keep the shape, never enlarge. */
    private static BufferedImage shrink(BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        if (w <= MAX_IMAGE_SIDE && h <= MAX_IMAGE_SIDE) {
            return image;
        }
        double scale = Math.min((double) MAX_IMAGE_SIDE / w, (double) MAX_IMAGE_SIDE / h);
        int newW = Math.max(1, (int) Math.round(w * scale));
        int newH = Math.max(1, (int) Math.round(h * scale));
        // Halve repeatedly while the target is less than half the size: one big jump drops detail.
        BufferedImage current = image;
        while (current.getWidth() / 2 >= newW && current.getHeight() / 2 >= newH) {
            current = scaleTo(current, current.getWidth() / 2, current.getHeight() / 2);
        }
        return scaleTo(current, newW, newH);
    }

    private static BufferedImage scaleTo(BufferedImage image, int width, int height) {
        var result = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        var g = result.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(image, 0, 0, width, height, null);
        g.dispose();
        return result;
    }

    private static byte[] writeJpeg(BufferedImage image) {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        try (var bytes = new ByteArrayOutputStream(); var stream = new MemoryCacheImageOutputStream(bytes)) {
            ImageWriteParam params = writer.getDefaultWriteParam();
            params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            params.setCompressionQuality(JPEG_QUALITY);
            writer.setOutput(stream);
            // IIOImage(image, thumbnails, metadata): no metadata means nothing hidden is copied over.
            writer.write(null, new IIOImage(image, null, null), params);
            stream.flush();
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new InvalidImageException("not a readable image");
        } finally {
            writer.dispose();
        }
    }
}
