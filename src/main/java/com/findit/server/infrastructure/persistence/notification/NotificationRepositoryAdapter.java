package com.findit.server.infrastructure.persistence.notification;

import com.findit.server.domain.notification.Notification;
import com.findit.server.domain.notification.NotificationRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class NotificationRepositoryAdapter implements NotificationRepository {

    private final NotificationJpaRepository jpaRepository;

    @Override
    public Optional<Notification> findById(String id) {
        return jpaRepository.findById(id);
    }

    @Override
    public List<Notification> findByUserId(String userId, Pageable pageable) {
        return jpaRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
    }

    @Override
    public long countByUserIdAndReadFalse(String userId) {
        return jpaRepository.countByUserIdAndReadFalse(userId);
    }

    @Override
    public boolean existsByUserIdAndItemIdAndKeyword(String userId, String itemId, String keyword) {
        return jpaRepository.existsByUserIdAndItemIdAndKeyword(userId, itemId, keyword);
    }

    @Override
    public Notification save(Notification notification) {
        return jpaRepository.save(notification);
    }

    @Override
    public List<Notification> saveAll(List<Notification> notifications) {
        return jpaRepository.saveAll(notifications);
    }

    @Override
    public int markAllRead(String userId) {
        return jpaRepository.markAllRead(userId);
    }
}
