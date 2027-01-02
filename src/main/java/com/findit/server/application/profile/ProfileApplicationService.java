package com.findit.server.application.profile;

import com.findit.server.application.profile.dto.NicknameAvailabilityResponse;
import com.findit.server.application.profile.dto.ProfileResponse;
import com.findit.server.application.profile.dto.ProfileUpsertRequest;
import com.findit.server.application.profile.dto.PublicProfileResponse;
import com.findit.server.domain.profile.Nickname;
import com.findit.server.domain.profile.Profile;
import com.findit.server.domain.profile.ProfileRepository;
import com.findit.server.exception.ForbiddenException;
import com.findit.server.exception.InvalidRequestException;
import com.findit.server.exception.ResourceNotFoundException;
import com.findit.server.infrastructure.storage.UploadedPhotos;
import java.util.Collections;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProfileApplicationService {

    private final ProfileRepository profileRepository;
    private final UploadedPhotos uploadedPhotos;

    @Transactional(readOnly = true)
    public PublicProfileResponse getById(String id) {
        Profile profile = profileRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Profile", "id", id));
        return PublicProfileResponse.fromEntity(profile);
    }

    private static final String TAKEN = "이미 쓰고 있는 닉네임입니다.";

    /** 이 닉네임을 쓸 수 있는지. userId 는 로그인한 사용자이고 게스트면 null 이다. */
    @Transactional(readOnly = true)
    public NicknameAvailabilityResponse checkNickname(String nickname, String userId) {
        String reason = Nickname.rejection(nickname)
            .orElseGet(() -> isTaken(Nickname.parse(nickname), userId) ? TAKEN : null);
        return new NicknameAvailabilityResponse(reason == null, reason);
    }

    /**
     * userId 가 쓸 닉네임. 규칙에 어긋나거나 남이 쓰고 있으면 거절한다.
     * 값이 없으면 null 을 준다(닉네임을 바꾸지 않거나 아직 정하지 않음). 가입 전이면 userId 는 null 이다.
     */
    @Transactional(readOnly = true)
    public Nickname claimNickname(String raw, String userId) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        Nickname nickname = Nickname.parse(raw);
        if (isTaken(nickname, userId)) {
            throw new InvalidRequestException(TAKEN);
        }
        return nickname;
    }

    private boolean isTaken(Nickname nickname, String userId) {
        return profileRepository.isNicknameKeyTakenByOther(nickname.key(), userId);
    }

    /** 글과 댓글에 남길 작성자 닉네임. 닉네임을 정하지 않은 사용자는 쓸 수 없다. */
    @Transactional(readOnly = true)
    public String requireNickname(String userId) {
        return profileRepository.findById(userId)
            .map(Profile::getNickname)
            .filter(nickname -> !nickname.isBlank())
            .orElseThrow(() -> new ForbiddenException("닉네임을 정한 뒤 글과 댓글을 쓸 수 있습니다."));
    }

    /** 본인(userId) 프로필을 생성하거나(없으면) 부분 업데이트한다. */
    @Transactional
    public ProfileResponse upsert(String userId, ProfileUpsertRequest request) {
        Nickname nickname = claimNickname(request.nickname(), userId);
        uploadedPhotos.requireOwn(userId, Collections.singletonList(request.avatarUrl()));
        Profile profile = profileRepository.findById(userId)
            .map(existing -> {
                discardAvatar(existing);
                existing.update(request.email(), nickname, request.state(),
                    request.city(), request.keywords(), request.avatarUrl());
                return existing;
            })
            .orElseGet(() -> Profile.create(userId, request.email(), nickname,
                request.state(), request.city(),
                request.keywords() != null ? request.keywords() : "", request.avatarUrl()));
        return ProfileResponse.fromEntity(profileRepository.save(profile));
    }

    /** 본인(userId) 프로필 부분 업데이트. */
    @Transactional
    public ProfileResponse update(String userId, ProfileUpsertRequest request) {
        Profile profile = profileRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("Profile", "id", userId));
        uploadedPhotos.requireOwn(userId, Collections.singletonList(request.avatarUrl()));
        discardAvatar(profile);
        profile.update(request.email(), claimNickname(request.nickname(), userId), request.state(),
            request.city(), request.keywords(), request.avatarUrl());
        return ProfileResponse.fromEntity(profileRepository.save(profile));
    }

    @Transactional
    public void delete(String userId) {
        Profile profile = profileRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("Profile", "id", userId));
        discardAvatar(profile);
        profileRepository.deleteById(userId);
    }

    /** 커밋된 뒤 이 프로필이 더는 쓰지 않으면 지금 아바타 파일을 지운다. */
    private void discardAvatar(Profile profile) {
        uploadedPhotos.discardUnused(profile.getId(), Collections.singletonList(profile.getAvatarUrl()));
    }
}
