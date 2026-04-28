package org.example.tools;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.client.JiraClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class JiraAgileTools {

    private static final Logger log = LoggerFactory.getLogger(JiraAgileTools.class);
    private final JiraClient jiraClient;

    public JiraAgileTools(JiraClient jiraClient) {
        this.jiraClient = jiraClient;
    }

    @Tool(name = "jira_get_agile_boards", description = "Get Jira agile boards. projectKey is optional to filter by project.")
    public String jiraGetAgileBoards(@Nullable String projectKey) {
        try {
            Map<String, String> params = new HashMap<>();
            if (projectKey != null) params.put("projectKeyOrId", projectKey);
            Map<String, Object> result = jiraClient.get("/rest/agile/1.0/board", params);
            return formatBoards(result);
        } catch (Exception e) {
            log.error("Failed to get agile boards", e);
            return "Error: " + e.getMessage();
        }
    }

    @Tool(name = "jira_get_sprints_from_board", description = "Get sprints for a board. state can be 'active', 'future', 'closed', or null for all.")
    public String jiraGetSprintsFromBoard(String boardId, @Nullable String state) {
        try {
            Map<String, String> params = new HashMap<>();
            if (state != null) params.put("state", state);
            Map<String, Object> result = jiraClient.get("/rest/agile/1.0/board/" + boardId + "/sprint", params);
            return formatSprints(result);
        } catch (Exception e) {
            log.error("Failed to get sprints for board {}", boardId, e);
            return "Error: " + e.getMessage();
        }
    }

    @Tool(name = "jira_get_sprint_issues", description = "Get issues in a specific sprint.")
    public String jiraGetSprintIssues(String sprintId, @Nullable Integer maxResults) {
        try {
            Map<String, String> params = new HashMap<>();
            params.put("maxResults", String.valueOf(maxResults != null ? maxResults : 50));
            Map<String, Object> result = jiraClient.get("/rest/agile/1.0/sprint/" + sprintId + "/issue", params);
            return formatIssueList(result);
        } catch (Exception e) {
            log.error("Failed to get issues for sprint {}", sprintId, e);
            return "Error: " + e.getMessage();
        }
    }

    @Tool(name = "jira_get_board_issues", description = "Get issues on a specific agile board.")
    public String jiraGetBoardIssues(String boardId, @Nullable Integer maxResults) {
        try {
            Map<String, String> params = new HashMap<>();
            params.put("maxResults", String.valueOf(maxResults != null ? maxResults : 50));
            Map<String, Object> result = jiraClient.get("/rest/agile/1.0/board/" + boardId + "/issue", params);
            return formatIssueList(result);
        } catch (Exception e) {
            log.error("Failed to get issues for board {}", boardId, e);
            return "Error: " + e.getMessage();
        }
    }

    @SuppressWarnings("unchecked")
    private String formatBoards(Map<String, Object> result) {
        try {
            List<Map<String, Object>> values = (List<Map<String, Object>>) result.getOrDefault("values", List.of());
            StringBuilder sb = new StringBuilder("Boards (" + values.size() + "):\n");
            for (Map<String, Object> board : values) {
                sb.append("  ID: ").append(board.get("id"))
                  .append(", Name: ").append(board.get("name"))
                  .append(", Type: ").append(board.get("type")).append("\n");
            }
            return sb.toString();
        } catch (Exception e) {
            return "Boards: " + result;
        }
    }

    @SuppressWarnings("unchecked")
    private String formatSprints(Map<String, Object> result) {
        try {
            List<Map<String, Object>> values = (List<Map<String, Object>>) result.getOrDefault("values", List.of());
            StringBuilder sb = new StringBuilder("Sprints (" + values.size() + "):\n");
            for (Map<String, Object> sprint : values) {
                sb.append("  ID: ").append(sprint.get("id"))
                  .append(", Name: ").append(sprint.get("name"))
                  .append(", State: ").append(sprint.get("state")).append("\n");
            }
            return sb.toString();
        } catch (Exception e) {
            return "Sprints: " + result;
        }
    }

    @SuppressWarnings("unchecked")
    private String formatIssueList(Map<String, Object> result) {
        try {
            int total = ((Number) result.getOrDefault("total", 0)).intValue();
            List<Map<String, Object>> issues = (List<Map<String, Object>>) result.getOrDefault("issues", List.of());
            StringBuilder sb = new StringBuilder("Issues: " + total + " total (showing " + issues.size() + "):\n");
            for (Map<String, Object> issue : issues) {
                String key = (String) issue.getOrDefault("key", "N/A");
                Map<String, Object> fields = (Map<String, Object>) issue.getOrDefault("fields", Map.of());
                String summary = (String) fields.getOrDefault("summary", "N/A");
                sb.append("  ").append(key).append(": ").append(summary).append("\n");
            }
            return sb.toString();
        } catch (Exception e) {
            return "Issues: " + result;
        }
    }
}
