@echo off
REM Start Eureka with Java 17

cd /d "C:\Users\hitec\OneDrive\Bureau\web_d\skycast-weather-platform\Backend\eureka"

echo [1/2] Building Eureka...
call mvn clean package -DskipTests

if %ERRORLEVEL% NEQ 0 (
    echo Build failed!
    pause
    exit /b 1
)

echo.
echo [2/2] Starting Eureka with Java 17...
"C:\Program Files\Java\jdk-17\bin\java.exe" -jar target\eureka-0.0.1-SNAPSHOT.jar

pause
