#!/bin/bash

echo "========================================"
echo " Vulnerability Tracker - Start Application"
echo "========================================"
echo ""
echo "Building and starting the application..."
echo ""

# Check if Maven is installed
if ! command -v mvn &> /dev/null; then
    echo "Maven not found. Please install Maven or use ./mvnw instead"
    exit 1
fi

# Build with Maven (includes frontend build)
echo "[1/2] Building backend with integrated frontend build..."
mvn clean package -DskipTests

if [ $? -ne 0 ]; then
    echo "Build failed!"
    exit 1
fi

echo ""
echo "[2/2] Starting application..."
echo ""
echo "========================================"
echo " Application is starting on http://localhost:8080"
echo "========================================"
echo ""

# Start the application
java -jar target/vulnerability-tracker-0.0.1-SNAPSHOT.jar

