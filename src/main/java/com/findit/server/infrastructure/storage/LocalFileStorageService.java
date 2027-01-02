package com.findit.server.infrastructure.storage;

import com.findit.server.exception.InvalidRequestException;
import com.findit.server.infrastructure.storage.ImageSanitizer.SanitizedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.util.FileSystemUtils;
import org.springframework.web.multipart.MultipartFile;

/**
 * 업로드 사진을 메타데이터를 뗀 뒤 서버 로컬 디스크에 저장하고 공개 URL을 반환한다.
 */
@Service
public class LocalFileStorageService {

    private static final long MAX_SIZE_BYTES = 5L * 1024 * 1024; // 5MB
    private static final List<String> CATEGORIES = List.of("avatars", "community");

    private final UploadProperties properties;
    private final String publicBase;
    private final Pattern issuedUrl;

    public LocalFileStorageService(UploadProperties properties) {
        this.properties = properties;
        String base = properties.getPublicBase();
        this.publicBase = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
        String uuid = "[0-9a-f-]{36}";
        this.issuedUrl = Pattern.compile(Pattern.quote(publicBase)
            + "/(?<path>(?:" + String.join("|", CATEGORIES) + ")/(?<owner>" + uuid + ")/" + uuid + "\\.[a-z]{3,4})");
    }

    /**
     * 아바타 이미지를 저장하고 공개 URL을 반환한다.
     *
     * @param userId 소유자 ID (디렉토리 분리에 사용)
     * @param file   업로드된 이미지
     * @return 공개 URL (예: /uploads/avatars/{userId}/{uuid}.png)
     */
    public String storeAvatar(String userId, MultipartFile file) {
        return store("avatars", userId, file);
    }

    /**
     * 커뮤니티 게시글 이미지를 저장하고 공개 URL을 반환한다.
     *
     * @return 공개 URL (예: /uploads/community/{userId}/{uuid}.png)
     */
    public String storeCommunityImage(String userId, MultipartFile file) {
        return store("community", userId, file);
    }

    /**
     * 사용자가 올린 파일(아바타, 글 사진)을 모두 지운다. 없으면 아무것도 하지 않으므로 다시 불러도 된다.
     * 지우지 못하면 예외를 던져 탈퇴 트랜잭션을 되돌린다. 사용자가 다시 시도하면 남은 것부터 지운다.
     */
    public void deleteUserFiles(String userId) {
        Path root = Paths.get(properties.getDir()).toAbsolutePath().normalize();
        for (String category : CATEGORIES) {
            Path dir = root.resolve(category).resolve(userId).normalize();
            if (!dir.getParent().equals(root.resolve(category))) {
                throw new IllegalArgumentException("사용자 ID 가 올바르지 않습니다.");
            }
            try {
                FileSystemUtils.deleteRecursively(dir);
            } catch (IOException e) {
                throw new UncheckedIOException("업로드 파일을 지우지 못했습니다.", e);
            }
        }
    }

    /** 이 서버가 내준 업로드 주소이면 올린 사용자의 ID. 남의 호스트, 상위 폴더로 나가는 주소처럼 형태가 다르면 비어 있다. */
    public Optional<String> ownerOf(String publicUrl) {
        Matcher matcher = issuedUrl.matcher(publicUrl == null ? "" : publicUrl);
        return matcher.matches() ? Optional.of(matcher.group("owner")) : Optional.empty();
    }

    /** 이 서버가 내준 업로드 주소의 파일을 지운다. 이미 없으면 아무것도 하지 않는다. */
    public void delete(String publicUrl) throws IOException {
        Matcher matcher = issuedUrl.matcher(publicUrl);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("업로드 주소가 아닙니다.");
        }
        Files.deleteIfExists(Paths.get(properties.getDir()).resolve(matcher.group("path")));
    }

    private String store(String category, String userId, MultipartFile file) {
        validate(file);
        try {
            SanitizedImage image = ImageSanitizer.sanitize(file.getBytes());
            String relativePath = category + "/" + userId + "/" + UUID.randomUUID() + "." + image.extension();
            Path target = Paths.get(properties.getDir()).resolve(relativePath).normalize();
            Files.createDirectories(target.getParent());
            Files.write(target, image.bytes());
            return publicBase + "/" + relativePath;
        } catch (IOException e) {
            throw new InvalidRequestException("파일 저장에 실패했습니다: " + e.getMessage());
        }
    }

    private void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidRequestException("업로드할 파일이 비어 있습니다.");
        }
        if (file.getSize() > MAX_SIZE_BYTES) {
            throw new InvalidRequestException("파일 크기는 5MB를 초과할 수 없습니다.");
        }
    }
}
