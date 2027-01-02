package com.findit.server.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "커뮤니티 댓글 작성 요청")
public record CommentCreateRequest(
    @Schema(description = "내용", required = true)
    @NotBlank(message = "댓글 내용은 필수입니다")
    @Size(max = 1000, message = "댓글은 1000자를 초과할 수 없습니다")
    String content,

    @Schema(description = "비밀 댓글. 댓글 작성자, 글 작성자, 관리자와, 답글이면 답을 받는 사람(parentId 댓글의 작성자)만 내용을 읽는다. 생략하면 false")
    boolean secret,

    @Schema(description = "답할 댓글 ID. 같은 글의 댓글이어야 한다. 답글의 ID 면 그 답글의 뿌리 댓글에 붙는다. 답글이 아니면 생략한다")
    String parentId
) {
}
