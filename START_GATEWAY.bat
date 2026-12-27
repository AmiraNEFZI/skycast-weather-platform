@echo off
REM Start Gateway with Java 17

cd /d "C:\Users\hitec\OneDrive\Bureau\web_d\skycast-weather-platform\Backend\Getway\Getway"

echo [1/2] Building Gateway...
call mvn clean package -DskipTests

if %ERRORLEVEL% NEQ 0 (
    echo Build failed!
    pause
    exit /b 1
)

echo.
echo [2/2] Starting Gateway with Java 17...
"C:\Program Files\Java\jdk-17\bin\java.exe" -jar target\Getway-0.0.1-SNAPSHOT.jar

pause
