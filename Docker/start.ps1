# Vulnerability Tracker - PowerShell Start Script
Write-Host "========================================" -ForegroundColor Cyan
Write-Host " Vulnerability Tracker - Start Application" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

# Check if Maven is installed
$mvnExists = $null -ne (Get-Command mvn -ErrorAction SilentlyContinue)

if (-not $mvnExists) {
    Write-Host "Maven not found in PATH. Attempting to use ./mvnw..." -ForegroundColor Yellow
    $mvnCmd = ".\mvnw"
} else {
    $mvnCmd = "mvn"
}

Write-Host "[1/2] Building backend with integrated frontend build..." -ForegroundColor Green
Write-Host ""

# Build with Maven (includes frontend build)
& $mvnCmd clean package -DskipTests

if ($LASTEXITCODE -ne 0) {
    Write-Host "Build failed!" -ForegroundColor Red
    exit 1
}

Write-Host ""
Write-Host "[2/2] Starting application..." -ForegroundColor Green
Write-Host ""
Write-Host "========================================" -ForegroundColor Cyan
Write-Host " Application is starting on http://localhost:8080" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

# Start the application
java -jar target\vulnerability-tracker-0.0.1-SNAPSHOT.jar

Read-Host "Press Enter to exit"

