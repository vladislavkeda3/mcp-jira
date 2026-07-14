package org.example.client;

import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class JiraFieldRegistry {

    private static final String EPIC_LINK_SCHEMA_CUSTOM = "com.pyxis.greenhopper.jira:gh-epic-link";
    private static final String SPRINT_SCHEMA_CUSTOM = "com.pyxis.greenhopper.jira:gh-sprint";

    private final JiraClient jiraClient;

    private volatile Map<String, String> fieldIdsBySchemaCustom;

    public JiraFieldRegistry(JiraClient jiraClient) {
        this.jiraClient = jiraClient;
    }

    public Optional<String> getEpicLinkFieldId() {
        return Optional.ofNullable(getFieldIdsBySchemaCustom().get(EPIC_LINK_SCHEMA_CUSTOM));
    }

    public Optional<String> getSprintFieldId() {
        return Optional.ofNullable(getFieldIdsBySchemaCustom().get(SPRINT_SCHEMA_CUSTOM));
    }

    private Map<String, String> getFieldIdsBySchemaCustom() {
        Map<String, String> result = fieldIdsBySchemaCustom;
        if (result == null) {
            synchronized (this) {
                result = fieldIdsBySchemaCustom;
                if (result == null) {
                    // Not cached on failure: an exception here (e.g. HTTP error) propagates to the
                    // caller and the next call will retry the lookup from scratch.
                    result = loadFieldIdsBySchemaCustom();
                    fieldIdsBySchemaCustom = result;
                }
            }
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> loadFieldIdsBySchemaCustom() {
        List<Map<String, Object>> fields = jiraClient.getList("/rest/api/2/field");
        Map<String, String> map = new HashMap<>();
        for (Map<String, Object> field : fields) {
            Object schemaObj = field.get("schema");
            if (schemaObj instanceof Map<?, ?> schema) {
                Object custom = schema.get("custom");
                Object id = field.get("id");
                if (custom instanceof String customStr && id instanceof String idStr) {
                    map.put(customStr, idStr);
                }
            }
        }
        return map;
    }
}
