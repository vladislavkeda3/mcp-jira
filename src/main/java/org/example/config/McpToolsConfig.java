package org.example.config;

import org.example.tools.JiraAgileTools;
import org.example.tools.JiraAttachmentTools;
import org.example.tools.JiraCommentTools;
import org.example.tools.JiraIssueTools;
import org.example.tools.JiraProjectTools;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class McpToolsConfig {

    @Bean
    public ToolCallbackProvider jiraToolCallbackProvider(
            JiraIssueTools issueTools,
            JiraProjectTools projectTools,
            JiraAgileTools agileTools,
            JiraCommentTools commentTools,
            JiraAttachmentTools attachmentTools) {
        return MethodToolCallbackProvider.builder()
                .toolObjects(issueTools, projectTools, agileTools, commentTools, attachmentTools)
                .build();
    }
}
