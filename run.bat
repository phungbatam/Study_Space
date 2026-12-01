@echo off
setlocal
if defined JAVA_HOME (
  set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
) else (
  set "JAVA_EXE=java.exe"
)
if not exist "%~dp0target\study-manager.jar" (
  echo Built jar not found. Run: mvn clean package
  exit /b 1
)
"%JAVA_EXE%" -jar "%~dp0target\study-manager.jar" %*
endlocal
