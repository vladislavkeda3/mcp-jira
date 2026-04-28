package org.example.tools;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.client.JiraClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class JiraIssueTools {

    private static final Logger log = LoggerFactory.getLogger(JiraIssueTools.class);
    private final JiraClient jiraClient;
    private final ObjectMapper objectMapper;

    public JiraIssueTools(JiraClient jiraClient) {
        this.jiraClient = jiraClient;
        this.objectMapper = jiraClient.getObjectMapper();
    }

    @Tool(name = "jira_get_issue", description = "Get a Jira issue by its key (e.g. PROJ-123). Returns issue details including summary, status, assignee, priority, and description.")
    public String jiraGetIssue(String issueKey) {
        try {
            Map<String, Object> issue = jiraClient.get("/rest/api/2/issue/" + issueKey);
            return formatIssue(issue);
        } catch (HttpClientErrorException e) {
            return "Error: " + e.getMessage();
        } catch (Exception e) {
            log.error("Failed to get issue {}", issueKey, e);
            return "Error: " + e.getMessage();
        }
    }

    @Tool(name = "jira_search", description = "Search Jira issues using JQL (Jira Query Language). fields param is optional comma-separated list of fields to return.")
    public String jiraSearch(String jql, @Nullable Integer maxResults, @Nullable String fields) {
        try {
            List<String> fieldList = new ArrayList<>();
            if (fields != null && !fields.isBlank()) {
                for (String f : fields.split(",")) {
                    fieldList.add(f.trim());
                }
            } else {
                fieldList = List.of("summary", "status", "assignee", "priority", "description", "issuetype", "created", "updated");
            }

            Map<String, Object> body = new HashMap<>();
            body.put("jql", jql);
            body.put("maxResults", maxResults != null ? maxResults : 50);
            body.put("fields", fieldList);

            Map<String, Object> result = jiraClient.post("/rest/api/2/search", body);
            return formatSearchResults(result);
        } catch (Exception e) {
            log.error("Failed to search issues with JQL: {}", jql, e);
            return "Error: " + e.getMessage();
        }
    }

    @Tool(name = "jira_get_project_issues", description = "Get issues for a specific Jira project, ordered by creation date descending.")
    public String jiraGetProjectIssues(String projectKey, @Nullable Integer maxResults) {
        return jiraSearch("project = \"" + projectKey + "\" ORDER BY created DESC", maxResults, null);
    }

    @Tool(name = "jira_create_issue", description = "Create a new Jira issue. assignee and priority are optional.")
    public String jiraCreateIssue(String projectKey, String issueType, String summary,
                                   @Nullable String description, @Nullable String priority, @Nullable String assignee) {
        try {
            Map<String, Object> fields = new HashMap<>();
            fields.put("project", Map.of("key", projectKey));
            fields.put("issuetype", Map.of("name", issueType));
            fields.put("summary", summary);
            if (description != null) fields.put("description", description);
            if (priority != null) fields.put("priority", Map.of("name", priority));
            if (assignee != null) fields.put("assignee", Map.of("name", assignee));

            Map<String, Object> result = jiraClient.post("/rest/api/2/issue", Map.of("fields", fields));
            Object key = result.get("key");
            return "Created issue: " + key + "\n" + objectMapper.writeValueAsString(result);
        } catch (Exception e) {
            log.error("Failed to create issue in project {}", projectKey, e);
            return "Error: " + e.getMessage();
        }
    }

    @Tool(name = "jira_update_issue", description = "Update an existing Jira issue. Only non-null fields will be updated.")
    public String jiraUpdateIssue(String issueKey, @Nullable String summary, @Nullable String description,
                                   @Nullable String priority, @Nullable String assignee) {
        try {
            Map<String, Object> fields = new HashMap<>();
            if (summary != null) fields.put("summary", summary);
            if (description != null) fields.put("description", description);
            if (priority != null) fields.put("priority", Map.of("name", priority));
            if (assignee != null) fields.put("assignee", Map.of("name", assignee));

            if (fields.isEmpty()) return "Error: No fields provided to update";

            jiraClient.put("/rest/api/2/issue/" + issueKey, Map.of("fields", fields));
            return "Updated issue: " + issueKey;
        } catch (Exception e) {
            log.error("Failed to update issue {}", issueKey, e);
            return "Error: " + e.getMessage();
        }
    }

    @Tool(name = "jira_delete_issue", description = "Delete a Jira issue by its key.")
    public String jiraDeleteIssue(String issueKey) {
        try {
            jiraClient.delete("/rest/api/2/issue/" + issueKey);
            return "Deleted issue: " + issueKey;
        } catch (Exception e) {
            log.error("Failed to delete issue {}", issueKey, e);
            return "Error: " + e.getMessage();
        }
    }

    @Tool(name = "jira_get_transitions", description = "Get available status transitions for a Jira issue.")
    public String jiraGetTransitions(String issueKey) {
        try {
            Map<String, Object> result = jiraClient.get("/rest/api/2/issue/" + issueKey + "/transitions");
            Object transitions = result.get("transitions");
            if (transitions instanceof List<?> list) {
                StringBuilder sb = new StringBuilder("Transitions for " + issueKey + ":\n");
                for (Object t : list) {
                    if (t instanceof Map<?, ?> m) {
                        sb.append("  ID: ").append(m.get("id"))
                          .append(", Name: ").append(m.get("name")).append("\n");
                    }
                }
                return sb.toString();
            }
            return objectMapper.writeValueAsString(result);
        } catch (Exception e) {
            log.error("Failed to get transitions for {}", issueKey, e);
            return "Error: " + e.getMessage();
        }
    }

    @Tool(name = "jira_transition_issue", description = "Move a Jira issue to a new status using a transition ID. comment is optional.")
    public String jiraTransitionIssue(String issueKey, String transitionId, @Nullable String comment) {
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("transition", Map.of("id", transitionId));
            if (comment != null) {
                body.put("update", Map.of("comment", List.of(Map.of("add", Map.of("body", comment)))));
            }
            jiraClient.post("/rest/api/2/issue/" + issueKey + "/transitions", body);
            return "Transitioned issue " + issueKey + " to transition ID " + transitionId;
        } catch (Exception e) {
            log.error("Failed to transition issue {}", issueKey, e);
            return "Error: " + e.getMessage();
        }
    }

    @Tool(name = "jira_search_fields", description = "Get all available Jira field definitions.")
    @SuppressWarnings("unchecked")
    public String jiraSearchFields() {
        try {
            List<Map<String, Object>> fields = jiraClient.getList("/rest/api/2/field");
            StringBuilder sb = new StringBuilder("Fields (" + fields.size() + "):\n");
            for (Map<String, Object> field : fields) {
                String id = (String) field.getOrDefault("id", "N/A");
                String name = (String) field.getOrDefault("name", "N/A");
                boolean custom = Boolean.TRUE.equals(field.get("custom"));
                Map<String, Object> schema = (Map<String, Object>) field.get("schema");
                String type = schema != null ? (String) schema.getOrDefault("type", "N/A") : "N/A";
                sb.append("  id=").append(id)
                  .append(", name=").append(name)
                  .append(", type=").append(type)
                  .append(", custom=").append(custom).append("\n");
            }
            return sb.toString();
        } catch (Exception e) {
            log.error("Failed to get fields", e);
            return "Error: " + e.getMessage();
        }
    }

    @SuppressWarnings("unchecked")
    private String formatIssue(Map<String, Object> issue) {
        try {
            String key = (String) issue.getOrDefault("key", "N/A");
            Map<String, Object> fields = (Map<String, Object>) issue.getOrDefault("fields", Map.of());
            String summary = (String) fields.getOrDefault("summary", "N/A");
            Map<String, Object> status = (Map<String, Object>) fields.getOrDefault("status", Map.of());
            String statusName = (String) status.getOrDefault("name", "N/A");
            Map<String, Object> assignee = (Map<String, Object>) fields.get("assignee");
            String assigneeName = assignee != null ? (String) assignee.getOrDefault("displayName", "Unassigned") : "Unassigned";
            Map<String, Object> priority = (Map<String, Object>) fields.get("priority");
            String priorityName = priority != null ? (String) priority.getOrDefault("name", "N/A") : "N/A";
            String description = (String) fields.getOrDefault("description", "");

            return "Issue: " + key + "\n" +
                   "Summary: " + summary + "\n" +
                   "Status: " + statusName + "\n" +
                   "Assignee: " + assigneeName + "\n" +
                   "Priority: " + priorityName + "\n" +
                   "Description: " + (description != null ? description : "") + "\n";
        } catch (Exception e) {
            return "Issue data: " + issue;
        }
    }

    @SuppressWarnings("unchecked")
    private String formatSearchResults(Map<String, Object> result) {
        try {
            int total = ((Number) result.getOrDefault("total", 0)).intValue();
            List<Map<String, Object>> issues = (List<Map<String, Object>>) result.getOrDefault("issues", List.of());
            StringBuilder sb = new StringBuilder("Found " + total + " issues (showing " + issues.size() + "):\n\n");
            for (Map<String, Object> issue : issues) {
                sb.append(formatIssue(issue)).append("\n");
            }
            return sb.toString();
        } catch (Exception e) {
            return "Search results: " + result;
        }
    }
}
