package com.findit.server.presentation.upload;

import com.findit.server.application.common.ApiResponse;
import com.findit.server.application.upload.dto.UploadResponse;
import com.findit.server.infrastructure.storage.LocalFileStorageService;
import io.micrometer.core.annotation.Timed;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/uploads")
@RequiredArgsConstructor
@Tag(name = "Uploads", description = "파일 업로드 API")
@Timed(value = "api.uploads", description = "Uploads API timer")
public class UploadController {

    private final LocalFileStorageService fileStorageService;

    @PostMapping(value = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "아바타 업로드", description = "프로필 이미지(JPG, PNG, GIF, 5MB 이하)를 올리고 공개 URL을 반환합니다. 촬영 위치 같은 메타데이터는 지우고 저장합니다.")
    public ResponseEntity<ApiResponse<UploadResponse>> uploadAvatar(
            @AuthenticationPrincipal String userId,
            @RequestParam("file") MultipartFile file) {
        String url = fileStorageService.storeAvatar(userId, file);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success("업로드 성공", new UploadResponse(url)));
    }

    @PostMapping(value = "/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "이미지 업로드", description = "커뮤니티 게시글용 이미지(JPG, PNG, GIF, 5MB 이하)를 올리고 공개 URL을 반환합니다. 촬영 위치 같은 메타데이터는 지우고 저장합니다.")
    public ResponseEntity<ApiResponse<UploadResponse>> uploadImage(
            @AuthenticationPrincipal String userId,
            @RequestParam("file") MultipartFile file) {
        String url = fileStorageService.storeCommunityImage(userId, file);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success("업로드 성공", new UploadResponse(url)));
    }
}
