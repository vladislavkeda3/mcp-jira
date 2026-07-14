package org.example.tools;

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
public class JiraCommentTools {

    private static final Logger log = LoggerFactory.getLogger(JiraCommentTools.class);
    private final JiraClient jiraClient;

    public JiraCommentTools(JiraClient jiraClient) {
        this.jiraClient = jiraClient;
    }

    @Tool(name = "jira_add_comment", description = "Add a comment to a Jira issue.")
    public String jiraAddComment(String issueKey, String body) {
        try {
            Map<String, Object> result = jiraClient.post("/rest/api/2/issue/" + issueKey + "/comment",
                    Map.of("body", body));
            return "Added comment ID " + result.get("id") + " to issue " + issueKey;
        } catch (Exception e) {
            log.error("Failed to add comment to {}", issueKey, e);
            return "Error: " + e.getMessage();
        }
    }

    @Tool(name = "jira_edit_comment", description = "Edit an existing comment on a Jira issue.")
    public String jiraEditComment(String issueKey, String commentId, String body) {
        try {
            Map<String, Object> result = jiraClient.put("/rest/api/2/issue/" + issueKey + "/comment/" + commentId,
                    Map.of("body", body));
            return "Updated comment " + commentId + " on issue " + issueKey;
        } catch (Exception e) {
            log.error("Failed to edit comment {} on {}", commentId, issueKey, e);
            return "Error: " + e.getMessage();
        }
    }

    @Tool(name = "jira_get_worklog", description = "Get the worklog entries for a Jira issue.")
    public String jiraGetWorklog(String issueKey) {
        try {
            Map<String, Object> result = jiraClient.get("/rest/api/2/issue/" + issueKey + "/worklog");
            return formatWorklog(issueKey, result);
        } catch (Exception e) {
            log.error("Failed to get worklog for {}", issueKey, e);
            return "Error: " + e.getMessage();
        }
    }

    @Tool(name = "jira_add_worklog", description = "Add a worklog entry to a Jira issue. started is optional (format: 2024-01-15T09:00:00.000+0000), comment is optional.")
    public String jiraAddWorklog(String issueKey, String timeSpent, @Nullable String comment, @Nullable String started) {
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("timeSpent", timeSpent);
            if (comment != null) body.put("comment", comment);
            if (started != null) body.put("started", started);

            Map<String, Object> result = jiraClient.post("/rest/api/2/issue/" + issueKey + "/worklog", body);
            return "Added worklog to " + issueKey + ": " + timeSpent + " (ID: " + result.get("id") + ")";
        } catch (Exception e) {
            log.error("Failed to add worklog to {}", issueKey, e);
            return "Error: " + e.getMessage();
        }
    }

    @Tool(name = "jira_get_comments", description = "Get all comments for a Jira issue.")
    @SuppressWarnings("unchecked")
    public String jiraGetComments(String issueKey) {
        try {
            Map<String, Object> result = jiraClient.get("/rest/api/2/issue/" + issueKey + "/comment");
            List<Map<String, Object>> comments = (List<Map<String, Object>>) result.getOrDefault("comments", List.of());
            int total = ((Number) result.getOrDefault("total", 0)).intValue();
            StringBuilder sb = new StringBuilder("Comments for " + issueKey + " (" + total + "):\n");
            for (Map<String, Object> c : comments) {
                Map<String, Object> author = (Map<String, Object>) c.getOrDefault("author", Map.of());
                String authorName = (String) author.getOrDefault("displayName", author.getOrDefault("name", "N/A"));
                String created = (String) c.getOrDefault("created", "N/A");
                String body = (String) c.getOrDefault("body", "");
                sb.append("  [" + created + "] " + authorName + ": " + body + "\n");
            }
            return sb.toString();
        } catch (Exception e) {
            log.error("Failed to get comments for {}", issueKey, e);
            return "Error: " + e.getMessage();
        }
    }

    @Tool(name = "jira_get_link_types", description = "Get all available issue link types in Jira.")
    public String jiraGetLinkTypes() {
        try {
            Map<String, Object> result = jiraClient.get("/rest/api/2/issueLinkType");
            Object linkTypes = result.get("issueLinkTypes");
            if (linkTypes instanceof List<?> list) {
                StringBuilder sb = new StringBuilder("Issue Link Types:\n");
                for (Object lt : list) {
                    if (lt instanceof Map<?, ?> m) {
                        sb.append("  Name: ").append(m.get("name"))
                                .append(", Inward: ").append(m.get("inward"))
                                .append(", Outward: ").append(m.get("outward")).append("\n");
                    }
                }
                return sb.toString();
            }
            return "Link types: " + result;
        } catch (Exception e) {
            log.error("Failed to get link types", e);
            return "Error: " + e.getMessage();
        }
    }

    @Tool(name = "jira_create_issue_link", description = "Create a link between two Jira issues. comment is optional.")
    public String jiraCreateIssueLink(String linkType, String inwardIssueKey, String outwardIssueKey, @Nullable String comment) {
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("type", Map.of("name", linkType));
            body.put("inwardIssue", Map.of("key", inwardIssueKey));
            body.put("outwardIssue", Map.of("key", outwardIssueKey));
            if (comment != null) {
                body.put("comment", Map.of("body", comment));
            }
            jiraClient.post("/rest/api/2/issueLink", body);
            return "Created link '" + linkType + "' between " + inwardIssueKey + " and " + outwardIssueKey;
        } catch (Exception e) {
            log.error("Failed to create issue link", e);
            return "Error: " + e.getMessage();
        }
    }

    @Tool(name = "jira_get_issue_links", description = "Get all issue links for a Jira issue, showing link direction, type, linked issue key, summary and status.")
    @SuppressWarnings("unchecked")
    public String jiraGetIssueLinks(String issueKey) {
        try {
            Map<String, Object> result = jiraClient.get("/rest/api/2/issue/" + issueKey, Map.of("fields", "issuelinks"));
            Map<String, Object> fields = (Map<String, Object>) result.getOrDefault("fields", Map.of());
            List<Map<String, Object>> links = (List<Map<String, Object>>) fields.getOrDefault("issuelinks", List.of());
            if (links.isEmpty()) {
                return "No issue links for " + issueKey;
            }
            StringBuilder sb = new StringBuilder("Issue links for " + issueKey + " (" + links.size() + "):\n");
            for (Map<String, Object> link : links) {
                Map<String, Object> type = (Map<String, Object>) link.getOrDefault("type", Map.of());
                Map<String, Object> outwardIssue = (Map<String, Object>) link.get("outwardIssue");
                Map<String, Object> inwardIssue = (Map<String, Object>) link.get("inwardIssue");
                boolean outward = outwardIssue != null;
                Map<String, Object> linkedIssue = outward ? outwardIssue : inwardIssue;
                String verb = (String) type.getOrDefault(outward ? "outward" : "inward", "N/A");
                String linkedKey = linkedIssue != null ? (String) linkedIssue.getOrDefault("key", "N/A") : "N/A";
                Map<String, Object> linkedFields = linkedIssue != null
                        ? (Map<String, Object>) linkedIssue.getOrDefault("fields", Map.of()) : Map.of();
                String summary = (String) linkedFields.getOrDefault("summary", "N/A");
                Map<String, Object> status = (Map<String, Object>) linkedFields.getOrDefault("status", Map.of());
                String statusName = (String) status.getOrDefault("name", "N/A");
                sb.append("  [").append(outward ? "outward" : "inward").append("] ")
                        .append(verb).append(" ").append(linkedKey).append(": ")
                        .append(summary).append(" (").append(statusName).append(")\n");
            }
            return sb.toString();
        } catch (Exception e) {
            log.error("Failed to get issue links for {}", issueKey, e);
            return "Error: " + e.getMessage();
        }
    }

    @Tool(name = "jira_get_user_profile", description = "Get Jira user profile by username (Jira Server/DC).")
    public String jiraGetUserProfile(String username) {
        try {
            Map<String, String> params = new HashMap<>();
            params.put("username", username);
            Map<String, Object> result = jiraClient.get("/rest/api/2/user", params);
            return formatUser(result);
        } catch (Exception e) {
            log.error("Failed to get user profile", e);
            return "Error: " + e.getMessage();
        }
    }

    @Tool(name = "jira_get_issue_watchers", description = "Get the list of watchers for a Jira issue.")
    public String jiraGetIssueWatchers(String issueKey) {
        try {
            Map<String, Object> result = jiraClient.get("/rest/api/2/issue/" + issueKey + "/watchers");
            return formatWatchers(issueKey, result);
        } catch (Exception e) {
            log.error("Failed to get watchers for {}", issueKey, e);
            return "Error: " + e.getMessage();
        }
    }

    @SuppressWarnings("unchecked")
    private String formatWorklog(String issueKey, Map<String, Object> result) {
        try {
            int total = ((Number) result.getOrDefault("total", 0)).intValue();
            List<Map<String, Object>> worklogs = (List<Map<String, Object>>) result.getOrDefault("worklogs", List.of());
            StringBuilder sb = new StringBuilder("Worklog for " + issueKey + " (" + total + " entries):\n");
            for (Map<String, Object> wl : worklogs) {
                Map<String, Object> author = (Map<String, Object>) wl.getOrDefault("author", Map.of());
                sb.append("  Author: ").append(author.getOrDefault("displayName", "N/A"))
                        .append(", Time: ").append(wl.get("timeSpent"))
                        .append(", Started: ").append(wl.get("started")).append("\n");
            }
            return sb.toString();
        } catch (Exception e) {
            return "Worklog: " + result;
        }
    }

    private String formatUser(Map<String, Object> user) {
        return "User: " + user.getOrDefault("displayName", "N/A") +
                "\nEmail: " + user.getOrDefault("emailAddress", "N/A") +
                "\nActive: " + user.getOrDefault("active", "N/A") +
                "\nAccount ID: " + user.getOrDefault("accountId", user.getOrDefault("name", "N/A")) + "\n";
    }

    @SuppressWarnings("unchecked")
    private String formatWatchers(String issueKey, Map<String, Object> result) {
        try {
            int watchCount = ((Number) result.getOrDefault("watchCount", 0)).intValue();
            List<Map<String, Object>> watchers = (List<Map<String, Object>>) result.getOrDefault("watchers", List.of());
            StringBuilder sb = new StringBuilder("Watchers for " + issueKey + " (" + watchCount + "):\n");
            for (Map<String, Object> w : watchers) {
                sb.append("  ").append(w.getOrDefault("displayName", w.getOrDefault("name", "N/A"))).append("\n");
            }
            return sb.toString();
        } catch (Exception e) {
            return "Watchers: " + result;
        }
    }
}
