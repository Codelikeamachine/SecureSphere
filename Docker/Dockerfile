# Build the frontend separately and package it into Spring Boot's static resources.
FROM node:22-alpine AS frontend-builder

WORKDIR /frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# Build the Spring Boot application.
FROM eclipse-temurin:25-jdk-alpine AS builder

RUN apk add --no-cache maven curl bash

WORKDIR /app

# Copy project files
COPY pom.xml .
COPY mvnw .
COPY mvnw.cmd .
COPY .mvn .mvn
COPY src ./src
COPY --from=frontend-builder /frontend/dist ./src/main/resources/static

RUN mvn -B clean package -DskipTests

# Stage 2: Runtime image
FROM eclipse-temurin:25-jdk-alpine

# Install curl for health checks
RUN apk add --no-cache curl

WORKDIR /app

# Copy the built jar from builder
COPY --from=builder /app/target/securesphere-0.0.1-SNAPSHOT.jar app.jar

# Create logs directory
RUN mkdir -p /app/logs

# Expose port
EXPOSE 8080

# Health check
HEALTHCHECK --interval=30s --timeout=10s --start-period=40s --retries=3 \
    CMD curl -f http://localhost:8080/actuator/health || exit 1

# Run the application
ENTRYPOINT ["java", "-Xmx512m", "-Xms256m", "-jar", "app.jar"]
