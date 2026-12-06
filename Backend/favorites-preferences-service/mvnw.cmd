@echo off
setlocal

set "MVNW_SCRIPT=%~dp0.mvn\wrapper\maven-wrapper.ps1"
if not exist "%MVNW_SCRIPT%" (
  echo Maven wrapper script not found: "%MVNW_SCRIPT%" 1>&2
  exit /b 1
)

powershell.exe -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%MVNW_SCRIPT%" %*
exit /b %ERRORLEVEL%
