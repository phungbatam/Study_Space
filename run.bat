@echo off
setlocal EnableExtensions
cd /d "%~dp0"

set "JAR=target\study-manager.jar"

if defined JAVA_HOME (
  if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
)
if not defined JAVA_EXE set "JAVA_EXE=java.exe"

"%JAVA_EXE%" -version >nul 2>nul
if errorlevel 1 (
  echo Java not found. Set JAVA_HOME or add java.exe to PATH.
  exit /b 1
)

where mvn >nul 2>nul
if errorlevel 1 (
  if not exist "%JAR%" (
    echo Maven was not found and %JAR% does not exist.
    echo Install Maven or build the jar with: mvn clean package
    exit /b 1
  )
  echo Maven was not found. Running the existing jar.
) else (
  echo Building StudySpace...
  call mvn -B -DskipTests package
  if errorlevel 1 (
    echo Build failed.
    exit /b 1
  )
)

if not exist "%JAR%" (
  echo Built jar not found: %JAR%
  exit /b 1
)

"%JAVA_EXE%" -jar "%JAR%" %*
set "EXIT_CODE=%ERRORLEVEL%"
endlocal & exit /b %EXIT_CODE%
