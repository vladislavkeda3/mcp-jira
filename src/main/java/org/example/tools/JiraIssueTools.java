package org.example.tools;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.client.JiraClient;
import org.example.client.JiraFieldRegistry;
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
import java.util.Optional;
import java.util.regex.Pattern;

@Component
public class JiraIssueTools {

    private static final Logger log = LoggerFactory.getLogger(JiraIssueTools.class);
    private static final Pattern SPRINT_ATTR_SPLIT = Pattern.compile(",(?=\\w+=)");

    private final JiraClient jiraClient;
    private final ObjectMapper objectMapper;
    private final JiraFieldRegistry jiraFieldRegistry;

    public JiraIssueTools(JiraClient jiraClient, JiraFieldRegistry jiraFieldRegistry) {
        this.jiraClient = jiraClient;
        this.objectMapper = jiraClient.getObjectMapper();
        this.jiraFieldRegistry = jiraFieldRegistry;
    }

    @Tool(name = "jira_get_issue", description = "Get a Jira issue by its key (e.g. PROJ-123). Returns issue details including summary, status, assignee, priority, type, components, labels, affects/fix versions, epic link, sprint, issue links, and description.")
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
                fieldList = List.of("summary", "status", "assignee", "priority", "description", "issuetype", "created", "updated",
                        "components", "labels", "versions", "fixVersions");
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

    @Tool(name = "jira_create_issue", description = "Create a new Jira issue. assignee and priority are optional. " +
            "components, labels, affectsVersions and fixVersions are specified by name. " +
            "epicKey is the key of an existing epic issue (e.g. PROJ-100) to link this issue to. " +
            "sprintId is the numeric sprint id, see jira_get_sprints_from_board.")
    public String jiraCreateIssue(String projectKey, String issueType, String summary,
                                  @Nullable String description, @Nullable String priority, @Nullable String assignee,
                                  @Nullable List<String> components, @Nullable List<String> labels,
                                  @Nullable String epicKey, @Nullable Long sprintId,
                                  @Nullable List<String> affectsVersions, @Nullable List<String> fixVersions) {
        try {
            String epicLinkFieldId = epicKey != null ? resolveEpicLinkFieldId() : null;
            String sprintFieldId = sprintId != null ? resolveSprintFieldId() : null;

            Map<String, Object> fields = new HashMap<>();
            fields.put("project", Map.of("key", projectKey));
            fields.put("issuetype", Map.of("name", issueType));
            fields.put("summary", summary);
            if (description != null) fields.put("description", description);
            if (priority != null) fields.put("priority", Map.of("name", priority));
            if (assignee != null) fields.put("assignee", Map.of("name", assignee));
            if (components != null && !components.isEmpty()) fields.put("components", toNameObjects(components));
            if (labels != null && !labels.isEmpty()) fields.put("labels", labels);
            if (affectsVersions != null && !affectsVersions.isEmpty()) fields.put("versions", toNameObjects(affectsVersions));
            if (fixVersions != null && !fixVersions.isEmpty()) fields.put("fixVersions", toNameObjects(fixVersions));
            if (epicKey != null) fields.put(epicLinkFieldId, epicKey);
            if (sprintId != null) fields.put(sprintFieldId, sprintId);

            Map<String, Object> result = jiraClient.post("/rest/api/2/issue", Map.of("fields", fields));
            Object key = result.get("key");
            return "Created issue: " + key + "\n" + objectMapper.writeValueAsString(result);
        } catch (Exception e) {
            log.error("Failed to create issue in project {}", projectKey, e);
            return "Error: " + e.getMessage();
        }
    }

    @Tool(name = "jira_update_issue", description = "Update an existing Jira issue. Only non-null fields will be updated. " +
            "components, labels, affectsVersions and fixVersions REPLACE the existing list on the issue (they do not append). " +
            "epicKey is the key of an existing epic issue (e.g. PROJ-100) to link this issue to. " +
            "sprintId is the numeric sprint id, see jira_get_sprints_from_board.")
    public String jiraUpdateIssue(String issueKey, @Nullable String summary, @Nullable String description,
                                  @Nullable String priority, @Nullable String assignee,
                                  @Nullable List<String> components, @Nullable List<String> labels,
                                  @Nullable String epicKey, @Nullable Long sprintId,
                                  @Nullable List<String> affectsVersions, @Nullable List<String> fixVersions) {
        try {
            String epicLinkFieldId = epicKey != null ? resolveEpicLinkFieldId() : null;
            String sprintFieldId = sprintId != null ? resolveSprintFieldId() : null;

            Map<String, Object> fields = new HashMap<>();
            if (summary != null) fields.put("summary", summary);
            if (description != null) fields.put("description", description);
            if (priority != null) fields.put("priority", Map.of("name", priority));
            if (assignee != null) fields.put("assignee", Map.of("name", assignee));
            if (components != null && !components.isEmpty()) fields.put("components", toNameObjects(components));
            if (labels != null && !labels.isEmpty()) fields.put("labels", labels);
            if (affectsVersions != null && !affectsVersions.isEmpty()) fields.put("versions", toNameObjects(affectsVersions));
            if (fixVersions != null && !fixVersions.isEmpty()) fields.put("fixVersions", toNameObjects(fixVersions));
            if (epicKey != null) fields.put(epicLinkFieldId, epicKey);
            if (sprintId != null) fields.put(sprintFieldId, sprintId);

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

            Map<String, Object> issuetype = (Map<String, Object>) fields.get("issuetype");
            String issueTypeName = issuetype != null ? (String) issuetype.getOrDefault("name", "-") : "-";
            String componentsStr = joinNames(fields.get("components"));
            String labelsStr = joinNames(fields.get("labels"));
            String affectsVersionsStr = joinNames(fields.get("versions"));
            String fixVersionsStr = joinNames(fields.get("fixVersions"));
            String epicLinkStr = "-";
            String sprintStr = "-";
            try {
                Optional<String> epicLinkFieldId = jiraFieldRegistry.getEpicLinkFieldId();
                if (epicLinkFieldId.isPresent()) {
                    Object epicLinkValue = fields.get(epicLinkFieldId.get());
                    if (epicLinkValue != null) epicLinkStr = epicLinkValue.toString();
                }
                Optional<String> sprintFieldId = jiraFieldRegistry.getSprintFieldId();
                if (sprintFieldId.isPresent()) {
                    Object sprintValue = fields.get(sprintFieldId.get());
                    if (sprintValue != null) sprintStr = formatSprints(sprintValue);
                }
            } catch (Exception e) {
                // Field registry discovery failure must not break jira_get_issue rendering.
                log.warn("Failed to resolve Epic Link/Sprint field ids: {}", e.getMessage());
            }
            String linksStr = formatLinksBrief(fields.get("issuelinks"));

            return "Issue: " + key + "\n" +
                    "Summary: " + summary + "\n" +
                    "Status: " + statusName + "\n" +
                    "Assignee: " + assigneeName + "\n" +
                    "Priority: " + priorityName + "\n" +
                    "Type: " + issueTypeName + "\n" +
                    "Components: " + componentsStr + "\n" +
                    "Labels: " + labelsStr + "\n" +
                    "Affects Versions: " + affectsVersionsStr + "\n" +
                    "Fix Versions: " + fixVersionsStr + "\n" +
                    "Epic Link: " + epicLinkStr + "\n" +
                    "Sprint: " + sprintStr + "\n" +
                    "Links: " + linksStr + "\n" +
                    "Description: " + (description != null ? description : "") + "\n";
        } catch (Exception e) {
            return "Issue data: " + issue;
        }
    }

    private String resolveEpicLinkFieldId() {
        return jiraFieldRegistry.getEpicLinkFieldId()
                .orElseThrow(() -> new IllegalStateException("Epic Link field not found on this Jira instance (is Jira Software installed?)"));
    }

    private String resolveSprintFieldId() {
        return jiraFieldRegistry.getSprintFieldId()
                .orElseThrow(() -> new IllegalStateException("Sprint field not found on this Jira instance (is Jira Software installed?)"));
    }

    private List<Map<String, String>> toNameObjects(List<String> names) {
        List<Map<String, String>> result = new ArrayList<>();
        for (String name : names) {
            result.add(Map.of("name", name));
        }
        return result;
    }

    /**
     * Renders a list of {name: ...} maps, or a list of plain strings, as "a, b". Returns "-" if
     * the value is missing/empty.
     */
    private String joinNames(Object value) {
        if (!(value instanceof List<?> list) || list.isEmpty()) {
            return "-";
        }
        List<String> names = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> m) {
                Object name = m.get("name");
                if (name != null) names.add(name.toString());
            } else if (item != null) {
                names.add(item.toString());
            }
        }
        return names.isEmpty() ? "-" : String.join(", ", names);
    }

    /**
     * Renders the Greenhopper sprint custom field value. On Jira Server/DC this is a list of
     * toString blobs like {@code com.atlassian.greenhopper.service.sprint.Sprint@6dd7f1[id=42,
     * rapidViewId=7,state=ACTIVE,name=Sprint 7,startDate=...]}; on newer Data Center versions the
     * list elements can be plain Maps with real JSON attributes instead.
     */
    private String formatSprints(Object value) {
        if (!(value instanceof List<?> list) || list.isEmpty()) {
            return "-";
        }
        List<String> parts = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> m) {
                parts.add(m.get("name") + " (id=" + m.get("id") + ", " + m.get("state") + ")");
            } else if (item != null) {
                String s = item.toString();
                int bracket = s.indexOf('[');
                if (bracket >= 0 && s.endsWith("]")) {
                    String attrsPart = s.substring(bracket + 1, s.length() - 1);
                    Map<String, String> attrs = new HashMap<>();
                    for (String attr : SPRINT_ATTR_SPLIT.split(attrsPart)) {
                        int eq = attr.indexOf('=');
                        if (eq > 0) {
                            attrs.put(attr.substring(0, eq).trim(), attr.substring(eq + 1).trim());
                        }
                    }
                    parts.add(attrs.getOrDefault("name", "N/A") + " (id=" + attrs.getOrDefault("id", "N/A") +
                            ", " + attrs.getOrDefault("state", "N/A") + ")");
                } else {
                    parts.add(s);
                }
            }
        }
        return parts.isEmpty() ? "-" : String.join("; ", parts);
    }

    /**
     * Renders fields.issuelinks as brief "verb KEY" entries, e.g. "blocks PROJ-7".
     */
    @SuppressWarnings("unchecked")
    private String formatLinksBrief(Object value) {
        if (!(value instanceof List<?> list) || list.isEmpty()) {
            return "-";
        }
        List<String> parts = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> link) {
                Map<String, Object> type = (Map<String, Object>) link.get("type");
                Map<String, Object> outwardIssue = (Map<String, Object>) link.get("outwardIssue");
                Map<String, Object> inwardIssue = (Map<String, Object>) link.get("inwardIssue");
                Map<String, Object> issueRef = outwardIssue != null ? outwardIssue : inwardIssue;
                String verb = "-";
                if (type != null) {
                    Object v = outwardIssue != null ? type.get("outward") : type.get("inward");
                    if (v != null) verb = v.toString();
                }
                String linkedKey = issueRef != null ? (String) issueRef.getOrDefault("key", "N/A") : "N/A";
                parts.add(verb + " " + linkedKey);
            }
        }
        return parts.isEmpty() ? "-" : String.join("; ", parts);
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
