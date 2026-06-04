package com.findit.server.application.profile;

import com.findit.server.application.profile.dto.ProfileResponse;
import com.findit.server.application.profile.dto.ProfileUpsertRequest;
import com.findit.server.domain.profile.Profile;
import com.findit.server.domain.profile.ProfileRepository;
import com.findit.server.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProfileApplicationService {

    private final ProfileRepository profileRepository;

    @Transactional(readOnly = true)
    public ProfileResponse getById(String id) {
        Profile profile = profileRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Profile", "id", id));
        return ProfileResponse.fromEntity(profile);
    }

    /** 닉네임으로 조회. 없으면 null(중복 확인용 - 200 응답에 data=null). */
    @Transactional(readOnly = true)
    public ProfileResponse getByNicknameOrNull(String nickname) {
        return profileRepository.findByNickname(nickname)
            .map(ProfileResponse::fromEntity)
            .orElse(null);
    }

    /** 본인(userId) 프로필을 생성하거나(없으면) 부분 업데이트한다. */
    @Transactional
    public ProfileResponse upsert(String userId, ProfileUpsertRequest request) {
        Profile profile = profileRepository.findById(userId)
            .map(existing -> {
                existing.update(request.email(), request.nickname(), request.state(),
                    request.city(), request.keywords(), request.avatarUrl());
                return existing;
            })
            .orElseGet(() -> Profile.create(userId, request.email(), request.nickname(),
                request.state(), request.city(),
                request.keywords() != null ? request.keywords() : "", request.avatarUrl()));
        return ProfileResponse.fromEntity(profileRepository.save(profile));
    }

    /** 본인(userId) 프로필 부분 업데이트. */
    @Transactional
    public ProfileResponse update(String userId, ProfileUpsertRequest request) {
        Profile profile = profileRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("Profile", "id", userId));
        profile.update(request.email(), request.nickname(), request.state(),
            request.city(), request.keywords(), request.avatarUrl());
        return ProfileResponse.fromEntity(profileRepository.save(profile));
    }

    @Transactional
    public void delete(String userId) {
        if (profileRepository.findById(userId).isEmpty()) {
            throw new ResourceNotFoundException("Profile", "id", userId);
        }
        profileRepository.deleteById(userId);
    }
}
