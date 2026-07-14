package org.example;

import org.example.config.JiraProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(JiraProperties.class)
public class McpJiraApplication {
    public static void main(String[] args) {
        SpringApplication.run(McpJiraApplication.class, args);
    }
}
