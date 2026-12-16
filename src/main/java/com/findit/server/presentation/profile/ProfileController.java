package com.findit.server.presentation.profile;

import com.findit.server.application.common.ApiResponse;
import com.findit.server.application.profile.ProfileApplicationService;
import com.findit.server.application.profile.dto.NicknameAvailabilityResponse;
import com.findit.server.application.profile.dto.ProfileResponse;
import com.findit.server.application.profile.dto.ProfileUpsertRequest;
import com.findit.server.application.profile.dto.PublicProfileResponse;
import com.findit.server.exception.UnauthorizedException;
import io.micrometer.core.annotation.Timed;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/profiles")
@RequiredArgsConstructor
@Tag(name = "Profiles", description = "프로필 API")
@Validated
@Timed(value = "api.profiles", description = "Profiles API timer")
public class ProfileController {

    private final ProfileApplicationService profileService;

    @GetMapping("/nickname-available")
    @Operation(summary = "닉네임 중복 확인",
        description = "다른 사용자가 쓰고 있지 않으면 available=true 입니다. 로그인했으면 본인의 닉네임은 사용 가능으로 봅니다.")
    public ResponseEntity<ApiResponse<NicknameAvailabilityResponse>> checkNickname(
            @AuthenticationPrincipal String userId,
            @RequestParam @NotBlank String nickname) {
        return ResponseEntity.ok(ApiResponse.success(profileService.checkNickname(nickname, userId)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "공개 프로필 조회", description = "ID(=사용자 ID)로 닉네임과 아바타를 조회합니다.")
    public ResponseEntity<ApiResponse<PublicProfileResponse>> getById(@PathVariable String id) {
        return ResponseEntity.ok(ApiResponse.success(profileService.getById(id)));
    }

    @PostMapping
    @Operation(summary = "프로필 생성/수정(upsert)", description = "본인 프로필을 생성하거나 갱신합니다.")
    public ResponseEntity<ApiResponse<ProfileResponse>> upsert(
            @AuthenticationPrincipal String userId,
            @RequestBody @Valid ProfileUpsertRequest request) {
        if (userId == null) {
            throw new UnauthorizedException("로그인이 필요합니다.");
        }
        ProfileResponse result = profileService.upsert(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("저장 성공", result));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "프로필 수정", description = "본인 프로필을 부분 수정합니다.")
    public ResponseEntity<ApiResponse<ProfileResponse>> update(
            @AuthenticationPrincipal String userId,
            @PathVariable String id,
            @RequestBody @Valid ProfileUpsertRequest request) {
        requireSelf(userId, id);
        return ResponseEntity.ok(ApiResponse.success("수정 성공", profileService.update(userId, request)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "프로필 삭제", description = "본인 프로필을 삭제합니다.")
    public ResponseEntity<ApiResponse<Void>> delete(
            @AuthenticationPrincipal String userId,
            @PathVariable String id) {
        requireSelf(userId, id);
        profileService.delete(userId);
        return ResponseEntity.ok(ApiResponse.success("삭제 성공", null));
    }

    private void requireSelf(String userId, String pathId) {
        if (userId == null || !userId.equals(pathId)) {
            throw new UnauthorizedException("본인 프로필만 변경할 수 있습니다.");
        }
    }
}
