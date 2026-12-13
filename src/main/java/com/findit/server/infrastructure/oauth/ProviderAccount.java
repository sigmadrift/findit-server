package com.findit.server.infrastructure.oauth;

/**
 * 제공자가 알려 준 계정.
 *
 * @param providerUserId 제공자 안의 고유 ID(구글 sub, 카카오 회원번호). 없으면 null
 * @param verifiedEmail  제공자가 검증했다고 한 이메일. 검증되지 않았거나 없으면 null
 */
public record ProviderAccount(String providerUserId, String verifiedEmail) {
}
