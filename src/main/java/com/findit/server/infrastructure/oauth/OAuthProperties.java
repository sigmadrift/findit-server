package com.findit.server.infrastructure.oauth;

import java.util.EnumMap;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * 제공자별 클라이언트 자격 증명. {@code oauth.clients.google.client-id} 처럼 쓴다.
 * 값이 비어 있는 제공자는 꺼지고, 서버는 그대로 뜬다.
 */
@ConfigurationProperties(prefix = "oauth")
public class OAuthProperties {

    public record Client(String clientId, String clientSecret) {
    }

    private Map<OAuthProvider, Client> clients = new EnumMap<>(OAuthProvider.class);

    public Map<OAuthProvider, Client> getClients() {
        return clients;
    }

    public void setClients(Map<OAuthProvider, Client> clients) {
        this.clients = clients;
    }

    /** 켜진 제공자의 자격 증명. 꺼져 있으면 null. */
    Client enabledClient(OAuthProvider provider) {
        Client client = clients.get(provider);
        if (client == null || !StringUtils.hasText(client.clientId())) {
            return null;
        }
        if (provider.requiresClientSecret && !StringUtils.hasText(client.clientSecret())) {
            return null;
        }
        return client;
    }
}
