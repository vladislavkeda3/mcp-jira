package org.example.client;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.config.JiraProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Component
public class JiraClient {

    private static final Logger log = LoggerFactory.getLogger(JiraClient.class);

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public JiraClient(JiraProperties properties, RestClient.Builder restClientBuilder, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.restClient = restClientBuilder
                .baseUrl(properties.getUrl())
                .defaultHeader("Authorization", "Basic " + properties.getToken())
                .defaultHeader("Content-Type", "application/json")
                .defaultHeader("Accept", "application/json")
                .build();
    }

    public Map<String, Object> get(String path) {
        String body = restClient.get()
                .uri(path)
                .retrieve()
                .body(String.class);
        return parseMap(body);
    }

    public Map<String, Object> get(String path, Map<String, String> queryParams) {
        String body = restClient.get()
                .uri(uriBuilder -> {
                    uriBuilder.path(path);
                    if (queryParams != null) {
                        queryParams.forEach(uriBuilder::queryParam);
                    }
                    return uriBuilder.build();
                })
                .retrieve()
                .body(String.class);
        return parseMap(body);
    }

    public List<Map<String, Object>> getList(String path) {
        String body = restClient.get()
                .uri(path)
                .retrieve()
                .body(String.class);
        return parseList(body);
    }

    public List<Map<String, Object>> getList(String path, Map<String, String> queryParams) {
        String body = restClient.get()
                .uri(uriBuilder -> {
                    uriBuilder.path(path);
                    if (queryParams != null) {
                        queryParams.forEach(uriBuilder::queryParam);
                    }
                    return uriBuilder.build();
                })
                .retrieve()
                .body(String.class);
        return parseList(body);
    }

    public ObjectMapper getObjectMapper() {
        return objectMapper;
    }

    public Map<String, Object> post(String path, Object requestBody) {
        String json = toJson(requestBody);
        String body = restClient.post()
                .uri(path)
                .body(json)
                .retrieve()
                .body(String.class);
        return parseMap(body);
    }

    public Map<String, Object> put(String path, Object requestBody) {
        String json = toJson(requestBody);
        String body = restClient.put()
                .uri(path)
                .body(json)
                .retrieve()
                .body(String.class);
        return parseMap(body);
    }

    public void delete(String path) {
        restClient.delete()
                .uri(path)
                .retrieve()
                .toBodilessEntity();
    }

    private List<Map<String, Object>> parseList(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<Map<String, Object>>>() {
            });
        } catch (Exception e) {
            log.warn("Failed to parse JSON response as list: {}", e.getMessage());
            return List.of();
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseMap(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {
            });
        } catch (Exception e) {
            log.warn("Failed to parse JSON response as map: {}", e.getMessage());
            return Map.of("raw", json);
        }
    }

    private String toJson(Object obj) {
        try {
            if (obj instanceof String s) return s;
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize request body", e);
        }
    }
}
