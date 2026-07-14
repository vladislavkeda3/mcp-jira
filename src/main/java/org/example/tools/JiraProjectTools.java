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
public class JiraProjectTools {

    private static final Logger log = LoggerFactory.getLogger(JiraProjectTools.class);
    private final JiraClient jiraClient;

    public JiraProjectTools(JiraClient jiraClient) {
        this.jiraClient = jiraClient;
    }

    @Tool(name = "jira_get_all_projects", description = "Get all Jira projects accessible to the current user.")
    public String jiraGetAllProjects() {
        try {
            List<Map<String, Object>> projects = jiraClient.getList("/rest/api/2/project");
            StringBuilder sb = new StringBuilder("Projects (" + projects.size() + "):\n");
            for (Map<String, Object> p : projects) {
                sb.append("  ").append(p.get("key")).append(": ").append(p.get("name")).append("\n");
            }
            return sb.toString();
        } catch (Exception e) {
            log.error("Failed to get projects", e);
            return "Error: " + e.getMessage();
        }
    }

    @Tool(name = "jira_get_project_versions", description = "Get all versions for a Jira project.")
    public String jiraGetProjectVersions(String projectKey) {
        try {
            List<Map<String, Object>> versions = jiraClient.getList("/rest/api/2/project/" + projectKey + "/versions");
            StringBuilder sb = new StringBuilder("Versions for " + projectKey + " (" + versions.size() + "):\n");
            for (Map<String, Object> v : versions) {
                sb.append("  ").append(v.get("name"));
                if (v.get("released") != null) sb.append(" [released=").append(v.get("released")).append("]");
                sb.append("\n");
            }
            return sb.toString();
        } catch (Exception e) {
            log.error("Failed to get versions for project {}", projectKey, e);
            return "Error: " + e.getMessage();
        }
    }

    @Tool(name = "jira_get_project_components", description = "Get all components for a Jira project.")
    public String jiraGetProjectComponents(String projectKey) {
        try {
            List<Map<String, Object>> components = jiraClient.getList("/rest/api/2/project/" + projectKey + "/components");
            StringBuilder sb = new StringBuilder("Components for " + projectKey + " (" + components.size() + "):\n");
            for (Map<String, Object> c : components) {
                sb.append("  ").append(c.get("name")).append("\n");
            }
            return sb.toString();
        } catch (Exception e) {
            log.error("Failed to get components for project {}", projectKey, e);
            return "Error: " + e.getMessage();
        }
    }

    @Tool(name = "jira_create_version", description = "Create a new version in a Jira project. releaseDate is optional, format: YYYY-MM-DD.")
    public String jiraCreateVersion(String projectKey, String name, @Nullable String description, @Nullable String releaseDate) {
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("project", projectKey);
            body.put("name", name);
            if (description != null) body.put("description", description);
            if (releaseDate != null) body.put("releaseDate", releaseDate);

            Map<String, Object> result = jiraClient.post("/rest/api/2/version", body);
            return "Created version: " + result.get("name") + " (ID: " + result.get("id") + ") in project " + projectKey;
        } catch (Exception e) {
            log.error("Failed to create version in project {}", projectKey, e);
            return "Error: " + e.getMessage();
        }
    }
}
