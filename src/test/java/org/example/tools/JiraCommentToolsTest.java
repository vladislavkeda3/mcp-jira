package org.example.tools;

import org.example.client.JiraClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JiraCommentToolsTest {

    private JiraClient jiraClient;
    private JiraCommentTools tools;

    @BeforeEach
    void setUp() {
        jiraClient = mock(JiraClient.class);
        tools = new JiraCommentTools(jiraClient);
    }

    private void stubIssueLinks(List<Map<String, Object>> links) {
        when(jiraClient.get("/rest/api/2/issue/PROJ-1", Map.of("fields", "issuelinks")))
                .thenReturn(Map.of("key", "PROJ-1", "fields", Map.of("issuelinks", links)));
    }

    @Test
    void getIssueLinksFormatsOutwardAndInwardLinks() {
        stubIssueLinks(List.of(
                Map.of(
                        "type", Map.of("name", "Blocks", "inward", "is blocked by", "outward", "blocks"),
                        "outwardIssue", Map.of("key", "PROJ-7",
                                "fields", Map.of("summary", "Fix login", "status", Map.of("name", "In Progress")))),
                Map.of(
                        "type", Map.of("name", "Blocks", "inward", "is blocked by", "outward", "blocks"),
                        "inwardIssue", Map.of("key", "PROJ-3",
                                "fields", Map.of("summary", "DB migration", "status", Map.of("name", "Done"))))));

        String result = tools.jiraGetIssueLinks("PROJ-1");

        assertThat(result)
                .contains("Issue links for PROJ-1 (2):")
                .contains("[outward] blocks PROJ-7: Fix login (In Progress)")
                .contains("[inward] is blocked by PROJ-3: DB migration (Done)");
    }

    @Test
    void getIssueLinksReportsEmptyCase() {
        stubIssueLinks(List.of());

        assertThat(tools.jiraGetIssueLinks("PROJ-1")).isEqualTo("No issue links for PROJ-1");
    }

    @Test
    void getIssueLinksReturnsErrorOnFailure() {
        when(jiraClient.get(anyString(), anyMap()))
                .thenThrow(new RuntimeException("404 Not Found"));

        assertThat(tools.jiraGetIssueLinks("PROJ-1"))
                .startsWith("Error:")
                .contains("404");
    }
}
