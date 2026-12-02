
package com.beautyshop.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class CouchDbConfig {

    @Bean
    public RestClient couchDbRestClient(
            @Value("${couchdb.url}") String url,
            @Value("${couchdb.username}") String username,
            @Value("${couchdb.password}") String password) {

        if (url == null || url.isBlank()) {
            throw new IllegalStateException("COUCHDB_URL chưa được cấu hình.");
        }
        if (username == null || username.isBlank()) {
            throw new IllegalStateException("COUCHDB_USERNAME chưa được cấu hình.");
        }
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("COUCHDB_PASSWORD chưa được cấu hình.");
        }

        return RestClient.builder()
                .baseUrl(url)
                .defaultHeaders(headers ->
                        headers.setBasicAuth(username, password)
                )
                .build();
    }
}
