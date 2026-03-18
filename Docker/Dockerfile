# Multi-stage build: Build backend with integrated frontend

# Stage 1: Build the application and frontend
FROM eclipse-temurin:17-jdk-alpine AS builder

RUN apk add --no-cache maven curl bash

WORKDIR /app

# Copy project files
COPY ../pom.xml .
COPY ../mvnw .
COPY mvnw.cmd .
COPY ../.mvn .mvn
COPY ../src ./src
COPY ../frontend ./frontend

# Build with Maven (includes frontend build via frontend-maven-plugin)
RUN mvn clean package -DskipTests

# Stage 2: Runtime image
FROM eclipse-temurin:17-jdk-alpine

# Install curl for health checks
RUN apk add --no-cache curl

WORKDIR /app

# Copy the built jar from builder
COPY --from=builder /app/target/vulnerability-tracker-0.0.1-SNAPSHOT.jar app.jar

# Create logs directory
RUN mkdir -p /app/logs

# Expose port
EXPOSE 8080

# Health check
HEALTHCHECK --interval=30s --timeout=10s --start-period=40s --retries=3 \
    CMD curl -f http://localhost:8080/actuator/health || exit 1

# Run the application
ENTRYPOINT ["java", "-Xmx512m", "-Xms256m", "-jar", "app.jar"]

