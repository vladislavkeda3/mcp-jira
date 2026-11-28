# mcp-jira

MCP (Model Context Protocol) server for **Jira Server / Data Center**.  
Exposes 27 tools that let AI assistants (Claude, Cursor, etc.) read and write Jira data via JSON-RPC over STDIO.

---

## Features

### Issues

| Tool                      | Description                                                                                  |
|---------------------------|------------------------------------------------------------------------------------------------|
| `jira_get_issue`          | Get a single issue by key, including type, components, labels, versions, epic link and sprint |
| `jira_search`             | Search issues with JQL                                                                          |
| `jira_get_project_issues` | List all issues in a project                                                                    |
| `jira_create_issue`       | Create a new issue, optionally with components, labels, epic link, sprint and versions         |
| `jira_update_issue`       | Update issue fields, optionally replacing components, labels, epic link, sprint and versions   |
| `jira_delete_issue`       | Delete an issue                                                                                 |
| `jira_get_transitions`    | Get available transitions for an issue                                                          |
| `jira_transition_issue`   | Move issue to a new status                                                                      |
| `jira_search_fields`      | Search for available Jira fields                                                                |

### Projects

| Tool                          | Description                  |
|-------------------------------|------------------------------|
| `jira_get_all_projects`       | List all accessible projects |
| `jira_get_project_versions`   | Get versions of a project    |
| `jira_get_project_components` | Get components of a project  |
| `jira_create_version`         | Create a new project version |

### Agile

| Tool                          | Description              |
|-------------------------------|--------------------------|
| `jira_get_agile_boards`       | List all agile boards    |
| `jira_get_sprints_from_board` | List sprints for a board |
| `jira_get_sprint_issues`      | Get issues in a sprint   |
| `jira_get_board_issues`       | Get issues on a board    |

### Comments & Worklogs

| Tool                      | Description                    |
|---------------------------|--------------------------------|
| `jira_get_comments`       | Get comments on an issue       |
| `jira_add_comment`        | Add a comment to an issue      |
| `jira_edit_comment`       | Edit an existing comment       |
| `jira_get_worklog`        | Get worklogs for an issue      |
| `jira_add_worklog`        | Log work on an issue           |
| `jira_get_link_types`     | Get available issue link types |
| `jira_create_issue_link`  | Link two issues                |
| `jira_get_issue_links`    | Get all links for an issue     |
| `jira_get_user_profile`   | Get a user's profile           |
| `jira_get_issue_watchers` | Get watchers of an issue       |

---

### Attachments

- `jira_list_attachments(issueKey)` lists attachments and their IDs.
- `jira_upload_attachment(issueKey, filename, contentBase64)` adds one file to an issue and returns the attachment metadata.
- `jira_download_attachment(attachmentId)` returns the filename, MIME type, size, and `contentBase64`.

Use standard Base64 without line breaks for file contents. The limit is 10 MiB
per decoded file in either direction. Uploads also require Jira's Create
Attachments permission and are subject to the Jira instance's attachment limit.
The MCP client decodes downloaded bytes and saves them to its chosen location.

## Prerequisites

- Java 21+ (for local run)
- Maven 3.9+ (for local build)
- Docker (for containerized run)
- Jira Server or Data Center instance with REST API access

---

## Configuration

The server reads connection settings from environment variables:

| Variable     | Required | Description                                                                                                                        |
|--------------|----------|------------------------------------------------------------------------------------------------------------------------------------|
| `JIRA_URL`   | Yes      | Base URL of your Jira instance, e.g. `https://jira.example.com`                                                                    |
| `JIRA_TOKEN` | Yes      | Basic auth token — the raw value sent as `Authorization: Basic <token>`. Where `<token>` is `base64(<jira_login>:<jira_password>)` |

> **Note:** The token is used **as-is** without additional base64 encoding. For Jira Server/Data Center PAT, just paste
> the token value directly.

---

## Build & Run

### a. Local

```bash
# Build
mvn package -DskipTests

# Run
export JIRA_URL=https://jira.example.com
export JIRA_TOKEN=your_personal_access_token
java -jar target/mcp-jira-1.0.jar
```

### b. Docker

```bash
# Build image
docker build -t mcp-jira .

# Run
docker run --rm -i \
  -e JIRA_URL=https://jira.example.com \
  -e JIRA_TOKEN=your_personal_access_token \
  mcp-jira
```

> The `-i` flag is required to keep stdin open for STDIO transport.

### c. Docker Compose

```yaml
# docker-compose.yml
version: "3.9"
services:
  mcp-jira:
    build: .
    stdin_open: true
    environment:
      JIRA_URL: https://jira.example.com
      JIRA_TOKEN: your_personal_access_token
```

```bash
docker compose run --rm mcp-jira
```

---

## MCP Client Configuration

### a. Claude Desktop — local JAR

Edit `~/Library/Application Support/Claude/claude_desktop_config.json` (macOS) or
`%APPDATA%\Claude\claude_desktop_config.json` (Windows):

```json
{
  "mcpServers": {
    "jira": {
      "command": "java",
      "args": [
        "-jar",
        "/path/to/mcp-jira-1.0.jar"
      ],
      "env": {
        "JIRA_URL": "https://jira.example.com",
        "JIRA_TOKEN": "your_personal_access_token"
      }
    }
  }
}
```

### b. Claude Desktop — Docker

```json
{
  "mcpServers": {
    "jira": {
      "command": "docker",
      "args": [
        "run",
        "-i",
        "--rm",
        "-e",
        "JIRA_URL",
        "-e",
        "JIRA_TOKEN",
        "mcp-jira"
      ],
      "env": {
        "JIRA_URL": "https://jira.example.com",
        "JIRA_TOKEN": "your_personal_access_token"
      },
      "transport": "stdio"
    }
  }
}
```

### c. IntelliJ IDEA / Cursor / VS Code MCP extension

Add to your MCP settings file (format may vary by client):

```json
{
  "servers": {
    "jira": {
      "command": "java",
      "args": [
        "-jar",
        "/path/to/mcp-jira-1.0.jar"
      ],
      "env": {
        "JIRA_URL": "https://jira.example.com",
        "JIRA_TOKEN": "your_personal_access_token"
      },
      "transport": "stdio"
    }
  }
}
```

---

## Available Tools

| Tool                          | Group               | Description                            |
|-------------------------------|---------------------|----------------------------------------|
| `jira_get_issue`              | Issues              | Get a single issue by key, including type, components, labels, versions, epic link and sprint |
| `jira_search`                 | Issues              | Search issues with JQL                 |
| `jira_get_project_issues`     | Issues              | List all issues in a project           |
| `jira_create_issue`           | Issues              | Create a new issue, optionally with components, labels, epic link, sprint and versions |
| `jira_update_issue`           | Issues              | Update issue fields, optionally replacing components, labels, epic link, sprint and versions |
| `jira_delete_issue`           | Issues              | Delete an issue                        |
| `jira_get_transitions`        | Issues              | Get available transitions for an issue |
| `jira_transition_issue`       | Issues              | Move issue to a new status             |
| `jira_search_fields`          | Issues              | Search for available Jira fields       |
| `jira_get_all_projects`       | Projects            | List all accessible projects           |
| `jira_get_project_versions`   | Projects            | Get versions of a project              |
| `jira_get_project_components` | Projects            | Get components of a project            |
| `jira_create_version`         | Projects            | Create a new project version           |
| `jira_get_agile_boards`       | Agile               | List all agile boards                  |
| `jira_get_sprints_from_board` | Agile               | List sprints for a board               |
| `jira_get_sprint_issues`      | Agile               | Get issues in a sprint                 |
| `jira_get_board_issues`       | Agile               | Get issues on a board                  |
| `jira_get_comments`           | Comments & Worklogs | Get comments on an issue               |
| `jira_add_comment`            | Comments & Worklogs | Add a comment to an issue              |
| `jira_edit_comment`           | Comments & Worklogs | Edit an existing comment               |
| `jira_get_worklog`            | Comments & Worklogs | Get worklogs for an issue              |
| `jira_add_worklog`            | Comments & Worklogs | Log work on an issue                   |
| `jira_get_link_types`         | Comments & Worklogs | Get available issue link types         |
| `jira_create_issue_link`      | Comments & Worklogs | Link two issues                        |
| `jira_get_issue_links`        | Comments & Worklogs | Get all links for an issue              |
| `jira_get_user_profile`       | Comments & Worklogs | Get a user's profile                   |
| `jira_get_issue_watchers`     | Comments & Worklogs | Get watchers of an issue               |

---

## Troubleshooting

**`JIRA_URL` or `JIRA_TOKEN` not set**  
The server will fail to connect. Ensure both environment variables are exported before starting.

**Connection refused / timeout**  
Check that `JIRA_URL` is reachable from the machine running the server. For Docker, make sure the container has network
access to your Jira host (use `--network host` or configure DNS/proxy if needed).

**No tools discovered by the MCP client**  
Ensure the client launches the server with `-i` (interactive stdin). Without stdin open, the STDIO transport cannot
initialize.

**`spring-boot-starter-web` conflict with `web-application-type=none`**  
This is expected — the web starter provides HTTP client libraries but the embedded server is disabled via
`spring.main.web-application-type=none`.

**Docker: `mcp-jira-1.0.jar` not found during build**  
Ensure `pom.xml` version matches `1.0`. Run `mvn package -DskipTests` locally first to verify the artifact name.
