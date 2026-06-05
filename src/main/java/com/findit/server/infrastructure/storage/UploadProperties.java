package com.findit.server.infrastructure.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.upload")
public class UploadProperties {

    /** 업로드 파일을 저장할 로컬 디렉토리. */
    private String dir = "./uploads";

    /** 정적 서빙 시 공개 URL prefix (예: /uploads). */
    private String publicBase = "/uploads";

    public String getDir() {
        return dir;
    }

    public void setDir(String dir) {
        this.dir = dir;
    }

    public String getPublicBase() {
        return publicBase;
    }

    public void setPublicBase(String publicBase) {
        this.publicBase = publicBase;
    }
}
