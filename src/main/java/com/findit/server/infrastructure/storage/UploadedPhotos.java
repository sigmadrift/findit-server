package com.findit.server.infrastructure.storage;

import com.findit.server.exception.InvalidRequestException;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 글과 프로필이 가리키는 업로드 사진의 수명. 주소는 사용자가 보낸 문자열이라 믿지 않는다.
 * 올린 사람은 주소 안의 사용자 ID 로 안다. 그 ID 는 저장할 때 서버가 넣는다.
 */
@Component
@RequiredArgsConstructor
public class UploadedPhotos {

    private static final Logger log = LoggerFactory.getLogger(UploadedPhotos.class);

    private final LocalFileStorageService storage;
    private final JdbcTemplate jdbc;

    /**
     * 남이 올린 사진의 주소가 있으면 거절한다.
     * 받아 주면 올린 사람이 글을 지워도 그 주소를 쓰는 글이 남아 사진이 지워지지 않는다.
     */
    public void requireOwn(String userId, Collection<String> urls) {
        for (String url : urls) {
            if (storage.ownerOf(url).filter(owner -> !owner.equals(userId)).isPresent()) {
                throw new InvalidRequestException("직접 올린 사진만 쓸 수 있습니다.");
            }
        }
    }

    /**
     * 지금 트랜잭션이 커밋된 뒤 userId 가 올린 사진 가운데 어느 글과 프로필도 쓰지 않는 것을 지운다.
     * 커밋 뒤에 확인하므로, 같은 사진을 쓰는 글 둘을 동시에 지워도 나중에 끝난 쪽이 지운다.
     */
    public void discardUnused(String userId, Collection<String> urls) {
        List<String> own = urls.stream()
            .filter(url -> storage.ownerOf(url).filter(owner -> owner.equals(userId)).isPresent())
            .distinct()
            .toList();
        if (own.isEmpty()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                own.forEach(UploadedPhotos.this::deleteIfUnused);
            }
        });
    }

    private void deleteIfUnused(String url) {
        try {
            if (!isUsed(url)) {
                storage.delete(url);
            }
        } catch (Exception e) {
            log.error("쓰지 않는 사진을 지우지 못했습니다. 주소로 계속 열리므로 직접 지워야 합니다: {}", url, e);
        }
    }

    private boolean isUsed(String url) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
            SELECT EXISTS (SELECT 1 FROM community WHERE ? = ANY (string_to_array(image_urls, chr(10))))
                OR EXISTS (SELECT 1 FROM profiles WHERE avatar_url = ?)
            """, Boolean.class, url, url));
    }
}
