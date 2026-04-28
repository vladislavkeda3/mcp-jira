# Stage 1: Build
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn dependency:go-offline -q
COPY src ./src
RUN mvn package -DskipTests -q

# Stage 2: Runtime
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

COPY --from=build /build/target/mcp-jira-1.0.jar app.jar

# STDIO transport: no ports are exposed; the container communicates via stdin/stdout.
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
