package org.example.tools;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.client.JiraClient;
import org.example.client.JiraFieldRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JiraIssueToolsTest {

    private static final String EPIC_LINK_FIELD_ID = "customfield_10102";
    private static final String SPRINT_FIELD_ID = "customfield_10103";

    private JiraClient jiraClient;
    private JiraFieldRegistry fieldRegistry;
    private JiraIssueTools tools;

    @BeforeEach
    void setUp() {
        jiraClient = mock(JiraClient.class);
        when(jiraClient.getObjectMapper()).thenReturn(new ObjectMapper());
        fieldRegistry = mock(JiraFieldRegistry.class);
        when(fieldRegistry.getEpicLinkFieldId()).thenReturn(Optional.of(EPIC_LINK_FIELD_ID));
        when(fieldRegistry.getSprintFieldId()).thenReturn(Optional.of(SPRINT_FIELD_ID));
        tools = new JiraIssueTools(jiraClient, fieldRegistry);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> capturePostedFields() {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(jiraClient).post(eq("/rest/api/2/issue"), captor.capture());
        Map<String, Object> body = (Map<String, Object>) captor.getValue();
        return (Map<String, Object>) body.get("fields");
    }

    // --- jira_create_issue ---

    @Test
    void createIssueBuildsPayloadWithAllNewFields() {
        when(jiraClient.post(anyString(), any())).thenReturn(Map.of("key", "PROJ-1"));

        String result = tools.jiraCreateIssue("PROJ", "Task", "Test summary",
                "desc", "High", "vkeda",
                List.of("Backend", "API"), List.of("urgent", "refactor"),
                "PROJ-100", 42L,
                List.of("1.0"), List.of("1.1"));

        assertThat(result).startsWith("Created issue: PROJ-1");
        Map<String, Object> fields = capturePostedFields();
        assertThat(fields)
                .containsEntry("project", Map.of("key", "PROJ"))
                .containsEntry("issuetype", Map.of("name", "Task"))
                .containsEntry("summary", "Test summary")
                .containsEntry("components", List.of(Map.of("name", "Backend"), Map.of("name", "API")))
                .containsEntry("labels", List.of("urgent", "refactor"))
                .containsEntry("versions", List.of(Map.of("name", "1.0")))
                .containsEntry("fixVersions", List.of(Map.of("name", "1.1")))
                .containsEntry(EPIC_LINK_FIELD_ID, "PROJ-100")
                .containsEntry(SPRINT_FIELD_ID, 42L);
    }

    @Test
    void createIssueOmitsAbsentOptionalFields() {
        when(jiraClient.post(anyString(), any())).thenReturn(Map.of("key", "PROJ-2"));

        tools.jiraCreateIssue("PROJ", "Bug", "Minimal",
                null, null, null, null, List.of(), null, null, null, null);

        Map<String, Object> fields = capturePostedFields();
        assertThat(fields).containsOnlyKeys("project", "issuetype", "summary");
    }

    @Test
    void createIssueFailsFastWhenEpicLinkFieldMissing() {
        when(fieldRegistry.getEpicLinkFieldId()).thenReturn(Optional.empty());

        String result = tools.jiraCreateIssue("PROJ", "Task", "S",
                null, null, null, null, null, "PROJ-100", null, null, null);

        assertThat(result).startsWith("Error:").contains("Epic Link field not found");
        verify(jiraClient, never()).post(anyString(), any());
    }

    @Test
    void createIssueFailsFastWhenSprintFieldMissing() {
        when(fieldRegistry.getSprintFieldId()).thenReturn(Optional.empty());

        String result = tools.jiraCreateIssue("PROJ", "Task", "S",
                null, null, null, null, null, null, 42L, null, null);

        assertThat(result).startsWith("Error:").contains("Sprint field not found");
        verify(jiraClient, never()).post(anyString(), any());
    }

    // --- jira_update_issue ---

    @Test
    @SuppressWarnings("unchecked")
    void updateIssueSendsOnlyProvidedFields() {
        String result = tools.jiraUpdateIssue("PROJ-1", null, null, null, null,
                List.of("Backend"), List.of("urgent"), "PROJ-100", 42L, null, List.of("1.1"));

        assertThat(result).isEqualTo("Updated issue: PROJ-1");
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(jiraClient).put(eq("/rest/api/2/issue/PROJ-1"), captor.capture());
        Map<String, Object> fields = (Map<String, Object>) ((Map<String, Object>) captor.getValue()).get("fields");
        assertThat(fields)
                .containsOnlyKeys("components", "labels", EPIC_LINK_FIELD_ID, SPRINT_FIELD_ID, "fixVersions")
                .containsEntry("components", List.of(Map.of("name", "Backend")))
                .containsEntry(EPIC_LINK_FIELD_ID, "PROJ-100")
                .containsEntry(SPRINT_FIELD_ID, 42L);
    }

    @Test
    void updateIssueWithoutFieldsReturnsError() {
        String result = tools.jiraUpdateIssue("PROJ-1", null, null, null, null,
                null, null, null, null, null, null);

        assertThat(result).isEqualTo("Error: No fields provided to update");
        verify(jiraClient, never()).put(anyString(), any());
    }

    // --- jira_get_issue formatting ---

    private static Map<String, Object> fullIssue() {
        Map<String, Object> fields = new HashMap<>();
        fields.put("summary", "Test summary");
        fields.put("status", Map.of("name", "In Progress"));
        fields.put("assignee", Map.of("displayName", "Vladislav Keda"));
        fields.put("priority", Map.of("name", "High"));
        fields.put("issuetype", Map.of("name", "Task"));
        fields.put("description", "Some description");
        fields.put("components", List.of(Map.of("name", "Backend"), Map.of("name", "API")));
        fields.put("labels", List.of("urgent", "refactor"));
        fields.put("versions", List.of(Map.of("name", "1.0")));
        fields.put("fixVersions", List.of(Map.of("name", "1.1")));
        fields.put(EPIC_LINK_FIELD_ID, "PROJ-100");
        fields.put(SPRINT_FIELD_ID, List.of(
                "com.atlassian.greenhopper.service.sprint.Sprint@6dd7f1[id=42,rapidViewId=7,state=ACTIVE,name=Sprint 7,startDate=2026-07-01T10:00:00.000+03:00,endDate=2026-07-15T10:00:00.000+03:00]"));
        fields.put("issuelinks", List.of(Map.of(
                "type", Map.of("name", "Blocks", "inward", "is blocked by", "outward", "blocks"),
                "outwardIssue", Map.of("key", "PROJ-7", "fields", Map.of("summary", "Fix login", "status", Map.of("name", "Open")))
        )));
        Map<String, Object> issue = new HashMap<>();
        issue.put("key", "PROJ-1");
        issue.put("fields", fields);
        return issue;
    }

    @Test
    void getIssueRendersAllExtendedFields() {
        when(jiraClient.get("/rest/api/2/issue/PROJ-1")).thenReturn(fullIssue());

        String result = tools.jiraGetIssue("PROJ-1");

        assertThat(result)
                .contains("Issue: PROJ-1")
                .contains("Type: Task")
                .contains("Components: Backend, API")
                .contains("Labels: urgent, refactor")
                .contains("Affects Versions: 1.0")
                .contains("Fix Versions: 1.1")
                .contains("Epic Link: PROJ-100")
                .contains("Sprint: Sprint 7 (id=42, ACTIVE)")
                .contains("Links: blocks PROJ-7")
                .contains("Description: Some description");
    }

    @Test
    void getIssueRendersSprintFromMapShape() {
        Map<String, Object> issue = fullIssue();
        @SuppressWarnings("unchecked")
        Map<String, Object> fields = (Map<String, Object>) issue.get("fields");
        fields.put(SPRINT_FIELD_ID, List.of(Map.of("id", 43, "name", "Sprint 8", "state", "FUTURE")));
        when(jiraClient.get("/rest/api/2/issue/PROJ-1")).thenReturn(issue);

        String result = tools.jiraGetIssue("PROJ-1");

        assertThat(result).contains("Sprint: Sprint 8 (id=43, FUTURE)");
    }

    @Test
    void getIssueRendersDashesForMissingFields() {
        when(jiraClient.get("/rest/api/2/issue/PROJ-1")).thenReturn(Map.of(
                "key", "PROJ-1",
                "fields", Map.of("summary", "Bare issue")));

        String result = tools.jiraGetIssue("PROJ-1");

        assertThat(result)
                .contains("Components: -")
                .contains("Labels: -")
                .contains("Affects Versions: -")
                .contains("Fix Versions: -")
                .contains("Epic Link: -")
                .contains("Sprint: -")
                .contains("Links: -");
    }

    @Test
    void getIssueSurvivesFieldRegistryFailure() {
        when(fieldRegistry.getEpicLinkFieldId()).thenThrow(new RuntimeException("Jira is down"));
        when(jiraClient.get("/rest/api/2/issue/PROJ-1")).thenReturn(fullIssue());

        String result = tools.jiraGetIssue("PROJ-1");

        assertThat(result)
                .contains("Issue: PROJ-1")
                .contains("Epic Link: -")
                .contains("Sprint: -")
                .doesNotStartWith("Error:");
    }
}
