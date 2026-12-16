package com.findit.server.infrastructure.storage;

import com.findit.server.exception.InvalidRequestException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.FileSystemUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

/**
 * 업로드 파일을 서버 로컬 디스크에 저장하고 공개 URL을 반환한다.
 */
@Service
@RequiredArgsConstructor
public class LocalFileStorageService {

    private static final Set<String> ALLOWED_EXT = Set.of("jpg", "jpeg", "png", "gif", "webp");
    private static final long MAX_SIZE_BYTES = 5L * 1024 * 1024; // 5MB
    private static final List<String> CATEGORIES = List.of("avatars", "community");

    private final UploadProperties properties;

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

    private String store(String category, String userId, MultipartFile file) {
        validate(file);
        String ext = resolveExtension(file.getOriginalFilename());
        String filename = UUID.randomUUID() + "." + ext;
        String relativePath = category + "/" + userId + "/" + filename;

        try {
            Path target = Paths.get(properties.getDir()).resolve(relativePath).normalize();
            Files.createDirectories(target.getParent());
            try (var in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new InvalidRequestException("파일 저장에 실패했습니다: " + e.getMessage());
        }

        String base = properties.getPublicBase();
        if (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + "/" + relativePath;
    }

    private void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidRequestException("업로드할 파일이 비어 있습니다.");
        }
        if (file.getSize() > MAX_SIZE_BYTES) {
            throw new InvalidRequestException("파일 크기는 5MB를 초과할 수 없습니다.");
        }
    }

    private String resolveExtension(String originalFilename) {
        String ext = StringUtils.getFilenameExtension(
            originalFilename == null ? "" : originalFilename);
        if (ext == null) {
            throw new InvalidRequestException("파일 확장자를 확인할 수 없습니다.");
        }
        ext = ext.toLowerCase();
        if (!ALLOWED_EXT.contains(ext)) {
            throw new InvalidRequestException("이미지 파일(jpg, png, gif, webp)만 업로드할 수 있습니다.");
        }
        return ext;
    }
}
