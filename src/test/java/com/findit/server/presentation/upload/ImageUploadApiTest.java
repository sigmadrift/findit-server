package com.findit.server.presentation.upload;

import static com.findit.server.presentation.TestImages.encode;
import static com.findit.server.presentation.TestImages.jpegWithExif;
import static com.findit.server.presentation.TestImages.quadrants;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.findit.server.infrastructure.storage.UploadProperties;
import com.findit.server.presentation.TestAccounts;
import com.findit.server.presentation.TestAccounts.Account;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.CRC32;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** 올린 사진을 공개 주소로 다시 받아 메타데이터가 없고 바르게 서 있는지 본다. */
@SpringBootTest(properties = "security.api.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ImageUploadApiTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    UploadProperties uploads;

    Account account;

    @BeforeEach
    void account() throws Exception {
        account = TestAccounts.signUp(mvc, json, TestAccounts.uniqueNickname("올린이"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/uploads/image", "/api/uploads/avatar"})
    void 촬영_위치가_든_JPEG_를_올리면_저장된_파일에는_메타데이터가_없다(String path) throws Exception {
        byte[] original = jpegWithExif(quadrants(64, 32), 1);
        assertThat(contains(original, "Exif")).isTrue();

        byte[] stored = fetch(upload(path, "photo.jpg", original));

        assertThat(contains(stored, "Exif")).isFalse();
        assertThat(jpegMarkersBeforePixels(stored))
            .as("JFIF 머리말(E0) 말고는 APP1~APP15 와 주석(FE)이 없다")
            .doesNotContain(0xFE)
            .noneMatch(marker -> marker >= 0xE1 && marker <= 0xEF);
    }

    /** 네 모서리 색을 왼쪽 위, 오른쪽 위, 왼쪽 아래, 오른쪽 아래 순서로 본다. 기대값은 EXIF 규격의 회전 정의다. */
    @ParameterizedTest
    @CsvSource({
        "1, 400, 200, RED GREEN BLUE WHITE",
        "2, 400, 200, GREEN RED WHITE BLUE",
        "3, 400, 200, WHITE BLUE GREEN RED",
        "4, 400, 200, BLUE WHITE RED GREEN",
        "5, 200, 400, RED BLUE GREEN WHITE",
        "6, 200, 400, BLUE RED WHITE GREEN",
        "7, 200, 400, WHITE GREEN BLUE RED",
        "8, 200, 400, GREEN WHITE RED BLUE",
    })
    void 회전_정보대로_세워서_저장한다(int orientation, int width, int height, String corners) throws Exception {
        BufferedImage stored = image(fetch(upload("/api/uploads/image", "photo.jpg",
            jpegWithExif(quadrants(400, 200), orientation))));

        assertThat(stored.getWidth()).isEqualTo(width);
        assertThat(stored.getHeight()).isEqualTo(height);
        assertThat(corners(stored)).containsExactly(corners.split(" "));
    }

    @Test
    void 큰_사진은_긴_변을_2048_로_줄이고_회전도_지킨다() throws Exception {
        BufferedImage stored = image(fetch(upload("/api/uploads/image", "photo.jpg",
            jpegWithExif(quadrants(6000, 3000), 6))));

        assertThat(stored.getWidth()).isEqualTo(1024);
        assertThat(stored.getHeight()).isEqualTo(2048);
        assertThat(corners(stored)).containsExactly("BLUE", "RED", "WHITE", "GREEN");
    }

    @Test
    void 투명한_PNG_는_투명을_지키고_텍스트_메타데이터는_버린다() throws Exception {
        BufferedImage transparent = new BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB);
        transparent.setRGB(5, 5, Color.RED.getRGB());
        byte[] original = withTextChunk(encode(transparent, "png"), "Location\0somewhere secret");

        String url = upload("/api/uploads/image", "photo.png", original);
        byte[] stored = fetch(url);

        assertThat(url).endsWith(".png");
        assertThat(contains(stored, "somewhere secret")).isFalse();
        assertThat(image(stored).getRGB(5, 5)).isEqualTo(Color.RED.getRGB());
        assertThat(image(stored).getRGB(0, 0) >>> 24).isZero();
    }

    @Test
    void GIF_는_PNG_로_저장하고_확장자는_내용으로_정한다() throws Exception {
        assertThat(upload("/api/uploads/image", "photo.gif", encode(quadrants(8, 8), "gif"))).endsWith(".png");
        assertThat(upload("/api/uploads/image", "photo.png", encode(quadrants(8, 8), "jpeg"))).endsWith(".jpg");
        assertThat(upload("/api/uploads/image", "이름만 있는 파일", encode(quadrants(8, 8), "jpeg"))).endsWith(".jpg");
    }

    @Test
    void 사진이_아닌_파일은_거절하고_저장하지_않는다() throws Exception {
        byte[] webp = "RIFF\0\0\0\0WEBPVP8 ".getBytes(StandardCharsets.ISO_8859_1);
        byte[] cutPng = Arrays.copyOf(TestPng.declaring(8, 8), 40);
        for (byte[] bytes : List.of("그냥 글".getBytes(StandardCharsets.UTF_8),
                "<svg xmlns='http://www.w3.org/2000/svg'/>".getBytes(StandardCharsets.UTF_8),
                webp, cutPng, encode(quadrants(8, 8), "bmp"))) {
            send("/api/uploads/image", "photo.jpg", bytes).andExpect(status().isBadRequest());
        }
        assertThat(storedFiles()).isEmpty();
    }

    @Test
    void 화소가_지나치게_많은_사진은_거절한다() throws Exception {
        for (byte[] bomb : List.of(TestPng.declaring(10_000, 5_001), TestPng.declaring(Integer.MAX_VALUE, Integer.MAX_VALUE))) {
            send("/api/uploads/image", "photo.png", bomb).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", startsWith("사진이 너무 큽니다")));
        }
        assertThat(storedFiles()).isEmpty();
    }

    @Test
    void 파일이_5MB_를_넘으면_거절한다() throws Exception {
        byte[] original = Arrays.copyOf(encode(quadrants(8, 8), "png"), 5 * 1024 * 1024 + 1);
        send("/api/uploads/image", "photo.png", original).andExpect(status().isBadRequest());
        send("/api/uploads/image", "photo.png", Arrays.copyOf(original, 5 * 1024 * 1024)).andExpect(status().isCreated());
    }

    private ResultActions send(String path, String filename, byte[] bytes) throws Exception {
        return mvc.perform(multipart(path).file(new MockMultipartFile("file", filename, "image/jpeg", bytes))
            .header("Authorization", account.bearer()));
    }

    private String upload(String path, String filename, byte[] bytes) throws Exception {
        return json.readTree(send(path, filename, bytes).andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).at("/data/url").asText();
    }

    private byte[] fetch(String url) throws Exception {
        return mvc.perform(get(url)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
    }

    private List<Path> storedFiles() throws Exception {
        Path folder = Path.of(uploads.getDir(), "community", account.id());
        if (!Files.exists(folder)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files.toList();
        }
    }

    private static BufferedImage image(byte[] bytes) throws Exception {
        return ImageIO.read(new ByteArrayInputStream(bytes));
    }

    private static boolean contains(byte[] bytes, String text) {
        return new String(bytes, StandardCharsets.ISO_8859_1).contains(text);
    }

    private static List<Integer> jpegMarkersBeforePixels(byte[] jpeg) {
        List<Integer> markers = new ArrayList<>();
        ByteBuffer buffer = ByteBuffer.wrap(jpeg);
        for (int at = 2; (buffer.get(at + 1) & 0xFF) != 0xDA; at += 2 + (buffer.getShort(at + 2) & 0xFFFF)) {
            markers.add(buffer.get(at + 1) & 0xFF);
        }
        assertThat(markers).as("표식을 실제로 읽었다").contains(0xDB);
        return markers;
    }

    private static List<String> corners(BufferedImage image) {
        int right = image.getWidth() - 1;
        int bottom = image.getHeight() - 1;
        return Stream.of(image.getRGB(0, 0), image.getRGB(right, 0), image.getRGB(0, bottom), image.getRGB(right, bottom))
            .map(ImageUploadApiTest::colorName).toList();
    }

    private static String colorName(int rgb) {
        Color color = new Color(rgb);
        boolean red = color.getRed() > 200;
        boolean green = color.getGreen() > 200;
        boolean blue = color.getBlue() > 200;
        if (red && green && blue) {
            return "WHITE";
        }
        return red && !green && !blue ? "RED" : green && !red && !blue ? "GREEN" : blue && !red && !green ? "BLUE"
            : color.toString();
    }

    private static byte[] withTextChunk(byte[] png, String text) {
        byte[] chunk = TestPng.chunk("tEXt", text.getBytes(StandardCharsets.ISO_8859_1));
        int afterHeader = 8 + 25;
        return ByteBuffer.allocate(png.length + chunk.length)
            .put(png, 0, afterHeader).put(chunk).put(png, afterHeader, png.length - afterHeader).array();
    }

    /** 머리말에 적힌 크기만 크고 내용은 거의 없는 PNG 를 만든다. */
    private static final class TestPng {

        static byte[] declaring(int width, int height) {
            byte[] header = ByteBuffer.allocate(13).putInt(width).putInt(height)
                .put(new byte[] {8, 2, 0, 0, 0}).array();
            byte[] signature = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
            return concat(signature, chunk("IHDR", header), chunk("IDAT", new byte[] {0x78, (byte) 0x9C, 3, 0, 0, 0, 0, 1}),
                chunk("IEND", new byte[0]));
        }

        static byte[] chunk(String type, byte[] data) {
            byte[] body = concat(type.getBytes(StandardCharsets.US_ASCII), data);
            CRC32 crc = new CRC32();
            crc.update(body);
            return ByteBuffer.allocate(8 + body.length).putInt(data.length).put(body).putInt((int) crc.getValue()).array();
        }

        private static byte[] concat(byte[]... parts) {
            ByteBuffer out = ByteBuffer.allocate(Arrays.stream(parts).mapToInt(p -> p.length).sum());
            Arrays.stream(parts).forEach(out::put);
            return out.array();
        }
    }
}
