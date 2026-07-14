package org.example.client;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JiraFieldRegistryTest {

    private static final String FIELDS_PATH = "/rest/api/2/field";

    private JiraClient jiraClient;
    private JiraFieldRegistry registry;

    @BeforeEach
    void setUp() {
        jiraClient = mock(JiraClient.class);
        registry = new JiraFieldRegistry(jiraClient);
    }

    private static List<Map<String, Object>> fieldsResponse() {
        return List.of(
                Map.of("id", "summary", "name", "Summary"),
                Map.of("id", "customfield_10102", "name", "Epic Link",
                        "schema", Map.of("custom", "com.pyxis.greenhopper.jira:gh-epic-link")),
                Map.of("id", "customfield_10103", "name", "Sprint",
                        "schema", Map.of("custom", "com.pyxis.greenhopper.jira:gh-sprint"))
        );
    }

    @Test
    void discoversEpicLinkAndSprintFieldIds() {
        when(jiraClient.getList(FIELDS_PATH)).thenReturn(fieldsResponse());

        assertThat(registry.getEpicLinkFieldId()).contains("customfield_10102");
        assertThat(registry.getSprintFieldId()).contains("customfield_10103");
    }

    @Test
    void returnsEmptyWhenFieldsAbsentOnInstance() {
        when(jiraClient.getList(FIELDS_PATH)).thenReturn(List.of(
                Map.of("id", "summary", "name", "Summary")
        ));

        assertThat(registry.getEpicLinkFieldId()).isEmpty();
        assertThat(registry.getSprintFieldId()).isEmpty();
    }

    @Test
    void cachesSuccessfulDiscovery() {
        when(jiraClient.getList(FIELDS_PATH)).thenReturn(fieldsResponse());

        registry.getEpicLinkFieldId();
        registry.getSprintFieldId();
        registry.getEpicLinkFieldId();

        verify(jiraClient, times(1)).getList(FIELDS_PATH);
    }

    @Test
    void doesNotCacheFailureAndRetriesOnNextCall() {
        when(jiraClient.getList(FIELDS_PATH))
                .thenThrow(new RuntimeException("503 Service Unavailable"))
                .thenReturn(fieldsResponse());

        assertThatThrownBy(() -> registry.getEpicLinkFieldId())
                .hasMessageContaining("503");

        assertThat(registry.getEpicLinkFieldId()).contains("customfield_10102");
        verify(jiraClient, times(2)).getList(FIELDS_PATH);
    }
}
