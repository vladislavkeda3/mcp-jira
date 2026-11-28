package org.example.tools;

import com.fasterxml.jackson.databind.JsonNode;
import org.example.client.JiraClient;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.Base64;
import java.util.Map;

@Component
public class JiraAttachmentTools {

    private static final int MAX_BYTES = 10 * 1024 * 1024;
    private final JiraClient jiraClient;

    public JiraAttachmentTools(JiraClient jiraClient) {
        this.jiraClient = jiraClient;
    }

    @Tool(name = "jira_list_attachments", description = "List attachments on a Jira issue, including IDs for download.")
    public JsonNode jiraListAttachments(String issueKey) {
        validateIssueKey(issueKey);
        var issue = jiraClient.get("/rest/api/2/issue/" + issueKey, Map.of("fields", "attachment"));
        var attachments = jiraClient.getObjectMapper().valueToTree(issue).path("fields").path("attachment");
        return attachments.isArray() ? attachments : jiraClient.getObjectMapper().createArrayNode();
    }

    @Tool(name = "jira_upload_attachment", description = "Upload a file to a Jira issue. Maximum decoded size is 10 MiB.")
    public JsonNode jiraUploadAttachment(String issueKey, String filename,
            @ToolParam(description = "Standard Base64-encoded file bytes without line breaks") String contentBase64) {
        validateIssueKey(issueKey);
        if (filename.isBlank() || filename.equals(".") || filename.equals("..")
                || filename.contains("/") || filename.contains("\\")
                || filename.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Provide a plain filename");
        }
        if (contentBase64.length() > 4 * ((MAX_BYTES + 2) / 3)) {
            throw new IllegalArgumentException("Attachment exceeds the 10 MiB limit");
        }
        byte[] bytes = Base64.getDecoder().decode(contentBase64);
        if (bytes.length > MAX_BYTES) {
            throw new IllegalArgumentException("Attachment exceeds the 10 MiB limit");
        }
        return jiraClient.uploadAttachment(issueKey, filename, bytes);
    }

    @Tool(name = "jira_download_attachment", description = "Download a Jira attachment by numeric ID. Returns filename, MIME type and Base64 file bytes up to 10 MiB.")
    public Map<String, Object> jiraDownloadAttachment(String attachmentId) {
        if (!attachmentId.matches("[0-9]+")) {
            throw new IllegalArgumentException("Attachment ID must be numeric");
        }
        var metadata = jiraClient.get("/rest/api/2/attachment/" + attachmentId);
        if (!(metadata.get("content") instanceof String contentUrl) || contentUrl.isBlank()) {
            throw new IllegalStateException("Jira did not return an attachment content URL");
        }
        if (metadata.get("size") instanceof Number size && size.longValue() > MAX_BYTES) {
            throw new IllegalArgumentException("Attachment exceeds the 10 MiB limit");
        }
        byte[] bytes = jiraClient.downloadAttachmentContent(contentUrl, MAX_BYTES);
        return Map.of("id", attachmentId,
                "filename", metadata.getOrDefault("filename", attachmentId),
                "mimeType", metadata.getOrDefault("mimeType", "application/octet-stream"),
                "size", bytes.length,
                "contentBase64", Base64.getEncoder().encodeToString(bytes));
    }

    private static void validateIssueKey(String issueKey) {
        if (!issueKey.matches("[A-Za-z0-9_]+-[0-9]+|[0-9]+")) {
            throw new IllegalArgumentException("Provide a Jira issue key or numeric ID");
        }
    }
}
