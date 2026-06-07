package com.findit.server.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

@Schema(description = "커뮤니티 게시글 작성 요청")
public record CommunityPostCreateRequest(
    @Schema(description = "제목", required = true)
    @NotBlank(message = "제목은 필수입니다")
    @Size(max = 255, message = "제목은 255자를 초과할 수 없습니다")
    String title,

    @Schema(description = "내용", required = true)
    @NotBlank(message = "내용은 필수입니다")
    String content,

    @Schema(description = "태그(공백 구분)")
    @Size(max = 255)
    String tag,

    @Schema(description = "작성자 닉네임")
    @Size(max = 100)
    String authorNickname,

    @Schema(description = "첨부 이미지 공개 URL 목록")
    @Size(max = 10, message = "이미지는 최대 10장까지 첨부할 수 있습니다")
    List<String> imageUrls
) {
}
