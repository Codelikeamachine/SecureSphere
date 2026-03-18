@echo off
echo ========================================
echo  Vulnerability Tracker - Start Application
echo ========================================
echo.
echo Building and starting the application...
echo.

REM Check if Maven is installed
where mvn >nul 2>nul
if errorlevel 1 (
    echo Maven not found. Please install Maven or use ./mvnw instead
    exit /b 1
)

REM Build with Maven (includes frontend build)
echo [1/2] Building backend with integrated frontend build...
call mvn clean package -DskipTests

if errorlevel 1 (
    echo Build failed!
    exit /b 1
)

echo.
echo [2/2] Starting application...
echo.
echo ========================================
echo  Application is starting on http://localhost:8080
echo ========================================
echo.

REM Start the application
java -jar target/vulnerability-tracker-0.0.1-SNAPSHOT.jar

pause

