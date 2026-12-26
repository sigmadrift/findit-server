package com.findit.server.application.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.domain.notification.NotificationRepository;
import com.findit.server.domain.profile.Nickname;
import com.findit.server.domain.profile.Profile;
import com.findit.server.domain.profile.ProfileRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationApplicationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;
    @Mock
    private ProfileRepository profileRepository;
    @InjectMocks
    private NotificationApplicationService service;

    @Test
    void 키워드가_매칭되면_알림을_생성한다() {
        Profile profile =
            Profile.create("user-1", "a@a.com", Nickname.parse("닉네임"), "서울", "강남", "지갑, 휴대폰", null);
        when(profileRepository.findAllWithKeywords()).thenReturn(List.of(profile));
        FoundItem item = mock(FoundItem.class);
        when(item.getFdPrdtNm()).thenReturn("검정색 가죽 지갑");
        when(item.getDepPlace()).thenReturn("강남파출소");
        when(item.getAtcId()).thenReturn("ATC1");

        int created = service.generateForNewFoundItems(List.of(item));

        assertEquals(1, created);
        verify(notificationRepository).saveAll(argThat(
            list -> list.size() == 1 && "지갑".equals(list.get(0).getKeyword())
                && "user-1".equals(list.get(0).getUserId())));
    }

    @Test
    void 매칭되는_키워드가_없으면_알림을_만들지_않는다() {
        Profile profile =
            Profile.create("user-1", "a@a.com", Nickname.parse("닉네임"), "서울", "강남", "우산", null);
        when(profileRepository.findAllWithKeywords()).thenReturn(List.of(profile));
        FoundItem item = mock(FoundItem.class);
        when(item.getFdPrdtNm()).thenReturn("검정색 가죽 지갑");

        int created = service.generateForNewFoundItems(List.of(item));

        assertEquals(0, created);
        verify(notificationRepository, never()).saveAll(any());
    }

    @Test
    void 이미_같은_알림이_있으면_중복_생성하지_않는다() {
        Profile profile =
            Profile.create("user-1", "a@a.com", Nickname.parse("닉네임"), "서울", "강남", "지갑", null);
        when(profileRepository.findAllWithKeywords()).thenReturn(List.of(profile));
        FoundItem item = mock(FoundItem.class);
        when(item.getFdPrdtNm()).thenReturn("검정색 가죽 지갑");
        when(item.getAtcId()).thenReturn("ATC1");
        when(notificationRepository.existsByUserIdAndItemIdAndKeyword("user-1", "ATC1", "지갑"))
            .thenReturn(true);

        int created = service.generateForNewFoundItems(List.of(item));

        assertEquals(0, created);
        verify(notificationRepository, never()).saveAll(any());
    }
}
