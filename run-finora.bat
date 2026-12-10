@echo off
setlocal
cd /d "%~dp0"
set "APP_JAR=target\finora-1.0.0.jar"
if not exist "%APP_JAR%" set "APP_JAR=dist\finora-1.0.0-login-page.jar"
if not exist "%APP_JAR%" set "APP_JAR=dist\finora-1.0.0.jar"
if not exist "%APP_JAR%" (
  echo Finora JAR was not found. Build it first with: mvn clean package
  pause
  exit /b 1
)
java -jar "%APP_JAR%"
if errorlevel 1 pause
