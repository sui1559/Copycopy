@echo off
setlocal
set "JAR=%~dp0build\compose\jars\CopyCopy-windows-x64-1.0.0.jar"
if not exist "%JAR%" (
    echo [ERROR] App jar not found: %JAR%
    echo Build it first:  gradlew.bat packageUberJarForCurrentOS
    pause
    exit /b 1
)
where java >nul 2>nul
if %errorlevel% neq 0 (
    echo [ERROR] Java not found. Please install JDK 17 or newer.
    pause
    exit /b 1
)
start "CopyCopy" java -jar "%JAR%"
exit /b 0
