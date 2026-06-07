package com.findit.server.domain.community;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Arrays;
import java.util.List;

/**
 * {@code List<String>} ↔ 줄바꿈 구분 단일 TEXT 컬럼 변환기.
 * 이미지 URL 목록을 별도 테이블 없이 한 컬럼에 저장하는 데 사용.
 */
@Converter
public class StringListConverter implements AttributeConverter<List<String>, String> {

    private static final String DELIMITER = "\n";

    @Override
    public String convertToDatabaseColumn(List<String> attribute) {
        if (attribute == null || attribute.isEmpty()) {
            return null;
        }
        return String.join(DELIMITER, attribute.stream()
            .filter(s -> s != null && !s.isBlank())
            .map(String::trim)
            .toList());
    }

    @Override
    public List<String> convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isBlank()) {
            return List.of();
        }
        return Arrays.stream(dbData.split(DELIMITER))
            .filter(s -> s != null && !s.isBlank())
            .map(String::trim)
            .toList();
    }
}
