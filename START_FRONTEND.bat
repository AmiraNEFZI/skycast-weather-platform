@echo off
REM Start Frontend

cd /d "C:\Users\hitec\OneDrive\Bureau\web_d\skycast-weather-platform\Frontend"

echo Installing dependencies...
call npm install

echo.
echo Starting Frontend...
call npm start

pause
