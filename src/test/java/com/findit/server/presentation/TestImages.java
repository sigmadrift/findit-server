package com.findit.server.presentation;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;

/** 시험용 사진을 코드로 만든다. 위치는 지어낸 좌표다. */
public final class TestImages {

    private static final byte[] EXIF_HEADER = "Exif\0\0".getBytes(StandardCharsets.ISO_8859_1);

    private TestImages() {
    }

    /** 왼쪽 위 사분면이 빨강, 오른쪽 위가 초록, 왼쪽 아래가 파랑, 오른쪽 아래가 흰색인 그림. */
    public static BufferedImage quadrants(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        Color[] colors = {Color.RED, Color.GREEN, Color.BLUE, Color.WHITE};
        for (int i = 0; i < colors.length; i++) {
            graphics.setColor(colors[i]);
            graphics.fillRect(i % 2 * width / 2, i / 2 * height / 2, width / 2, height / 2);
        }
        graphics.dispose();
        return image;
    }

    public static byte[] encode(BufferedImage image, String format) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (!ImageIO.write(image, format, out)) {
            throw new IllegalArgumentException(format);
        }
        return out.toByteArray();
    }

    public static byte[] png() throws IOException {
        return encode(quadrants(8, 8), "png");
    }

    /** 회전 값과 가짜 GPS 좌표(북위 12도 34분 56초)가 든 EXIF 를 붙인 JPEG. */
    public static byte[] jpegWithExif(BufferedImage image, int orientation) throws IOException {
        int gpsDirectory = 8 + 2 + 2 * 12 + 4;
        int latitude = gpsDirectory + 2 + 2 * 12 + 4;
        ByteBuffer tiff = ByteBuffer.allocate(latitude + 3 * 8);
        tiff.put("MM".getBytes(StandardCharsets.US_ASCII)).putShort((short) 42).putInt(8);
        tiff.putShort((short) 2);
        tiff.putShort((short) 0x0112).putShort((short) 3).putInt(1).putShort((short) orientation).putShort((short) 0);
        tiff.putShort((short) 0x8825).putShort((short) 4).putInt(1).putInt(gpsDirectory);
        tiff.putInt(0);
        tiff.putShort((short) 2);
        tiff.putShort((short) 1).putShort((short) 2).putInt(2).put(new byte[] {'N', 0, 0, 0});
        tiff.putShort((short) 2).putShort((short) 5).putInt(3).putInt(latitude);
        tiff.putInt(0);
        for (int value : new int[] {12, 34, 56}) {
            tiff.putInt(value).putInt(1);
        }
        byte[] jpeg = encode(image, "jpeg");
        ByteBuffer out = ByteBuffer.allocate(jpeg.length + 4 + EXIF_HEADER.length + tiff.capacity());
        out.put(jpeg, 0, 2);
        out.putShort((short) 0xFFE1).putShort((short) (2 + EXIF_HEADER.length + tiff.capacity()));
        out.put(EXIF_HEADER).put(tiff.array());
        out.put(jpeg, 2, jpeg.length - 2);
        return out.array();
    }
}
