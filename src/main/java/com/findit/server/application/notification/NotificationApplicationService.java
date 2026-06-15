package com.findit.server.application.notification;

import com.findit.server.application.notification.dto.NotificationResponse;
import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.domain.notification.Notification;
import com.findit.server.domain.notification.NotificationRepository;
import com.findit.server.domain.profile.Profile;
import com.findit.server.domain.profile.ProfileRepository;
import com.findit.server.exception.ForbiddenException;
import com.findit.server.exception.ResourceNotFoundException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationApplicationService {

    private static final Logger log =
        LoggerFactory.getLogger(NotificationApplicationService.class);

    private final NotificationRepository notificationRepository;
    private final ProfileRepository profileRepository;

    /** 신규 습득물을 사용자 관심 키워드와 매칭해 알림을 생성한다(수집 스케줄러가 호출). */
    @Transactional
    public int generateForNewFoundItems(List<FoundItem> newItems) {
        if (newItems == null || newItems.isEmpty()) {
            return 0;
        }
        List<Profile> profiles = profileRepository.findAllWithKeywords();
        if (profiles.isEmpty()) {
            return 0;
        }
        List<Notification> toSave = new ArrayList<>();
        for (Profile profile : profiles) {
            List<String> keywords = splitKeywords(profile.getKeywords());
            for (FoundItem item : newItems) {
                String name = item.getFdPrdtNm();
                if (name == null || name.isBlank()) {
                    continue;
                }
                String haystack = name.toLowerCase();
                for (String kw : keywords) {
                    if (haystack.contains(kw.toLowerCase())) {
                        // 동일 (사용자, 습득물, 키워드) 알림이 이미 있으면 중복 생성하지 않는다(멱등성).
                        if (notificationRepository.existsByUserIdAndItemIdAndKeyword(
                                profile.getId(), item.getAtcId(), kw)) {
                            break;
                        }
                        String title = "'" + kw + "' 키워드의 새 습득물";
                        String message = item.getDepPlace() != null
                            ? name + " · " + item.getDepPlace() : name;
                        toSave.add(Notification.keywordMatch(
                            profile.getId(), kw, title, message, item.getAtcId(), "found"));
                        break; // 한 아이템당 사용자별 1건
                    }
                }
            }
        }
        if (!toSave.isEmpty()) {
            notificationRepository.saveAll(toSave);
            log.info("키워드 알림 {}건 생성", toSave.size());
        }
        return toSave.size();
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> list(String userId, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.clamp(size, 1, 100),
            Sort.by(Sort.Direction.DESC, "createdAt"));
        return notificationRepository.findByUserId(userId, pageable).stream()
            .map(NotificationResponse::fromEntity)
            .toList();
    }

    @Transactional(readOnly = true)
    public long unreadCount(String userId) {
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }

    @Transactional
    public void markRead(String userId, String id) {
        Notification n = notificationRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", id));
        if (!n.isOwnedBy(userId)) {
            throw new ForbiddenException("본인의 알림만 처리할 수 있습니다.");
        }
        n.markRead();
        notificationRepository.save(n);
    }

    @Transactional
    public void markAllRead(String userId) {
        notificationRepository.markAllRead(userId);
    }

    private List<String> splitKeywords(String keywords) {
        if (keywords == null || keywords.isBlank()) {
            return List.of();
        }
        return Arrays.stream(keywords.split("[,\\s]+"))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .distinct()
            .toList();
    }
}
