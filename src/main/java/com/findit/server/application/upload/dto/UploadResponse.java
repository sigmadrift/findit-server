package com.findit.server.application.upload.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "업로드 결과")
public record UploadResponse(
    @Schema(description = "업로드된 파일의 공개 URL") String url
) {
}
