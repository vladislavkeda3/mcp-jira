package org.example.client;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import org.example.config.JiraProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Component
public class JiraClient {

    private static final Logger log = LoggerFactory.getLogger(JiraClient.class);

    private final RestClient restClient;
    private final RestClient attachmentClient;
    private final URI jiraUri;
    private final ObjectMapper objectMapper;

    public JiraClient(JiraProperties properties, RestClient.Builder restClientBuilder, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.restClient = restClientBuilder
                .baseUrl(properties.getUrl())
                .defaultHeader("Authorization", "Basic " + properties.getToken())
                .defaultHeader("Content-Type", "application/json")
                .defaultHeader("Accept", "application/json")
                .build();
        this.jiraUri = URI.create(properties.getUrl());
        var attachmentFactory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build());
        attachmentFactory.setReadTimeout(Duration.ofSeconds(60));
        this.attachmentClient = restClient.mutate().requestFactory(attachmentFactory).build();
    }

    public JsonNode uploadAttachment(String issueKey, String filename, byte[] bytes) {
        var parts = new LinkedMultiValueMap<String, Object>();
        parts.add("file", new ByteArrayResource(bytes) {
            @Override
            public String getFilename() {
                return filename;
            }
        });
        return attachmentClient.post()
                .uri("/rest/api/2/issue/{issueKey}/attachments", issueKey)
                .header("X-Atlassian-Token", "no-check")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(parts)
                .retrieve()
                .onStatus(status -> !status.is2xxSuccessful(), (request, response) -> {
                    throw new IllegalStateException("Jira upload returned HTTP " + response.getStatusCode().value());
                })
                .body(JsonNode.class);
    }

    public byte[] downloadAttachmentContent(String contentUrl, int maxBytes) {
        URI contentUri = jiraUri.resolve(contentUrl);
        if (!jiraUri.getScheme().equalsIgnoreCase(contentUri.getScheme())
                || !jiraUri.getHost().equalsIgnoreCase(contentUri.getHost())
                || effectivePort(jiraUri) != effectivePort(contentUri)
                || contentUri.getUserInfo() != null) {
            throw new IllegalStateException("Attachment URL must use the configured Jira origin");
        }
        return attachmentClient.get()
                .uri(contentUri)
                .accept(MediaType.ALL)
                .exchange((request, response) -> {
                    if (!response.getStatusCode().is2xxSuccessful()) {
                        throw new IllegalStateException("Jira download returned HTTP " + response.getStatusCode().value());
                    }
                    if (response.getHeaders().getContentLength() > maxBytes) {
                        throw new IllegalArgumentException("Attachment exceeds the MCP size limit");
                    }
                    byte[] bytes = response.getBody().readNBytes(maxBytes + 1);
                    if (bytes.length > maxBytes) {
                        throw new IllegalArgumentException("Attachment exceeds the MCP size limit");
                    }
                    return bytes;
                });
    }

    private static int effectivePort(URI uri) {
        if (uri.getPort() >= 0) {
            return uri.getPort();
        }
        return "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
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
