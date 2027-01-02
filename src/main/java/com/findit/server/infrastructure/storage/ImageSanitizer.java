package com.findit.server.infrastructure.storage;

import com.findit.server.exception.InvalidRequestException;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Locale;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;

/**
 * 올린 사진을 픽셀만 남기고 다시 인코딩한다. 촬영 위치를 비롯한 메타데이터는 새 파일로 옮기지 않는다.
 * 형식은 파일 이름이 아니라 내용으로 정한다. JPEG 는 JPEG 로, PNG 와 GIF(첫 장면)는 PNG 로 저장한다.
 */
final class ImageSanitizer {

    record SanitizedImage(byte[] bytes, String extension) {
    }

    static final int MAX_EDGE = 2048;
    static final long MAX_PIXELS = 50_000_000L;
    private static final float JPEG_QUALITY = 0.85f;
    private static final int EXIF_ORIENTATION_TAG = 0x0112;

    private ImageSanitizer() {
    }

    /** 큰 사진 여러 장을 한꺼번에 풀면 힙이 모자라므로 한 번에 한 장만 처리한다. */
    static synchronized SanitizedImage sanitize(byte[] original) {
        try (ImageInputStream in = new MemoryCacheImageInputStream(new ByteArrayInputStream(original))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                throw unreadable(null);
            }
            ImageReader reader = readers.next();
            try {
                return switch (reader.getFormatName().toLowerCase(Locale.ROOT)) {
                    case "jpeg" -> jpeg(upright(decode(reader, in), exifOrientation(original)));
                    case "png", "gif" -> png(upright(decode(reader, in), 1));
                    default -> throw unreadable(null);
                };
            } finally {
                reader.dispose();
            }
        } catch (InvalidRequestException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw unreadable(e);
        }
    }

    private static InvalidRequestException unreadable(Exception cause) {
        return new InvalidRequestException("사진으로 읽을 수 없는 파일입니다. JPG, PNG, GIF 사진만 올릴 수 있습니다.", cause);
    }

    /** 픽셀을 풀기 전에 머리말의 크기로 거른다. 긴 변이 MAX_EDGE 의 두 배 이상이면 건너뛰며 읽어 메모리를 줄인다. */
    private static BufferedImage decode(ImageReader reader, ImageInputStream in) throws IOException {
        reader.setInput(in, true, true);
        int width = reader.getWidth(0);
        int height = reader.getHeight(0);
        if ((long) width * height > MAX_PIXELS) {
            throw new InvalidRequestException("사진이 너무 큽니다. 가로와 세로를 곱해 5천만 화소 이하만 올릴 수 있습니다.");
        }
        int step = Math.max(1, Math.max(width, height) / MAX_EDGE);
        ImageReadParam param = reader.getDefaultReadParam();
        param.setSourceSubsampling(step, step, 0, 0);
        return reader.read(0, param);
    }

    /** EXIF 회전 값(1~8)대로 세우고 긴 변을 MAX_EDGE 이하로 줄여 새 그림에 그린다. */
    private static BufferedImage upright(BufferedImage source, int orientation) {
        int w = source.getWidth();
        int h = source.getHeight();
        AffineTransform transform = switch (orientation) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, w, 0);
            case 3 -> new AffineTransform(-1, 0, 0, -1, w, h);
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, h);
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
            case 6 -> new AffineTransform(0, 1, -1, 0, h, 0);
            case 7 -> new AffineTransform(0, -1, -1, 0, h, w);
            case 8 -> new AffineTransform(0, -1, 1, 0, 0, w);
            default -> new AffineTransform();
        };
        boolean sideways = orientation >= 5;
        int uprightWidth = sideways ? h : w;
        int uprightHeight = sideways ? w : h;
        double scale = Math.min(1.0, (double) MAX_EDGE / Math.max(w, h));
        int targetWidth = Math.max(1, (int) Math.round(uprightWidth * scale));
        int targetHeight = Math.max(1, (int) Math.round(uprightHeight * scale));
        transform.preConcatenate(AffineTransform.getScaleInstance(
            (double) targetWidth / uprightWidth, (double) targetHeight / uprightHeight));

        BufferedImage target = new BufferedImage(targetWidth, targetHeight,
            source.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = target.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(source, transform, null);
        graphics.dispose();
        return target;
    }

    private static SanitizedImage jpeg(BufferedImage image) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ImageWriteParam param = writer.getDefaultWriteParam();
        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        param.setCompressionQuality(JPEG_QUALITY);
        return new SanitizedImage(encode(writer, param, image), "jpg");
    }

    private static SanitizedImage png(BufferedImage image) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("png").next();
        return new SanitizedImage(encode(writer, writer.getDefaultWriteParam(), image), "png");
    }

    private static byte[] encode(ImageWriter writer, ImageWriteParam param, BufferedImage image) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (MemoryCacheImageOutputStream out = new MemoryCacheImageOutputStream(bytes)) {
            writer.setOutput(out);
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        return bytes.toByteArray();
    }

    /** JPEG 의 EXIF 회전 값. 없거나 깨졌으면 1(그대로)이다. */
    private static int exifOrientation(byte[] jpeg) {
        ByteBuffer buffer = ByteBuffer.wrap(jpeg);
        try {
            int position = 2;
            while (buffer.get(position) == (byte) 0xFF) {
                int marker = buffer.get(position + 1) & 0xFF;
                if (marker == 0xFF) {
                    position++;
                    continue;
                }
                if (marker == 0xDA) {
                    return 1;
                }
                int length = buffer.getShort(position + 2) & 0xFFFF;
                if (marker == 0xE1 && "Exif\0\0".equals(
                        new String(jpeg, position + 4, 6, StandardCharsets.ISO_8859_1))) {
                    return tiffOrientation(buffer.slice(position + 10, length - 8));
                }
                position += 2 + length;
            }
        } catch (IndexOutOfBoundsException e) {
            return 1;
        }
        return 1;
    }

    private static int tiffOrientation(ByteBuffer tiff) {
        tiff.order(tiff.get(0) == 'I' ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
        int directory = tiff.getInt(4);
        int entries = tiff.getShort(directory) & 0xFFFF;
        for (int i = 0; i < entries; i++) {
            int entry = directory + 2 + 12 * i;
            if (tiff.getShort(entry) == EXIF_ORIENTATION_TAG) {
                int value = tiff.getShort(entry + 8);
                return value >= 1 && value <= 8 ? value : 1;
            }
        }
        return 1;
    }
}
