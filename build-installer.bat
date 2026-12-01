@echo off
setlocal EnableExtensions
pushd "%~dp0."
set "PROJECT_DIR=%CD%"
popd
set "APP_VERSION=4.0.0"

set "JDK_DIR="
if defined STUDYSPACE_JDK set "JDK_DIR=%STUDYSPACE_JDK%"
if not defined JDK_DIR if defined JAVA_HOME set "JDK_DIR=%JAVA_HOME%"
if not defined JDK_DIR for /d %%D in ("%ProgramFiles%\Eclipse Adoptium\jdk-25*") do set "JDK_DIR=%%D"
if not defined JDK_DIR (
    echo Cannot find JDK 25+. Set JAVA_HOME or STUDYSPACE_JDK, then run again.
    exit /b 1
)

set "JPACKAGE=%JDK_DIR%\bin\jpackage.exe"
if not exist "%JPACKAGE%" (
    echo jpackage not found: %JPACKAGE%
    exit /b 1
)

set "ISCC="
if exist "%ProgramFiles(x86)%\Inno Setup 6\ISCC.exe" set "ISCC=%ProgramFiles(x86)%\Inno Setup 6\ISCC.exe"
if exist "%ProgramFiles%\Inno Setup 6\ISCC.exe" set "ISCC=%ProgramFiles%\Inno Setup 6\ISCC.exe"
if exist "%LOCALAPPDATA%\Programs\Inno Setup 6\ISCC.exe" set "ISCC=%LOCALAPPDATA%\Programs\Inno Setup 6\ISCC.exe"
if exist "%LOCALAPPDATA%\Programs\Inno Setup 7\ISCC.exe" set "ISCC=%LOCALAPPDATA%\Programs\Inno Setup 7\ISCC.exe"
if not defined ISCC (
    echo Inno Setup 6 or newer not found.
    exit /b 1
)

echo Building jar...
call mvn -q clean package
if errorlevel 1 exit /b 1

set "STAGE=%PROJECT_DIR%\build\package-input"
set "IMAGE_ROOT=%PROJECT_DIR%\build\app-image"
if exist "%STAGE%" rmdir /s /q "%STAGE%"
mkdir "%STAGE%"
copy /y "%PROJECT_DIR%\target\study-manager.jar" "%STAGE%\study-manager.jar" >nul
if errorlevel 1 exit /b 1
if exist "%IMAGE_ROOT%" rmdir /s /q "%IMAGE_ROOT%"

echo Creating app image...
"%JPACKAGE%" --type app-image --name StudySpace --app-version %APP_VERSION% --vendor "StudySpace" --input "%STAGE%" --main-jar study-manager.jar --main-class com.studyworkspace.app.Main --icon "%PROJECT_DIR%\src\main\resources\icons\app.ico" --dest "%IMAGE_ROOT%" --java-options "-Dfile.encoding=UTF-8" --java-options "-Dsun.stdout.encoding=UTF-8" --java-options "-Dsun.stderr.encoding=UTF-8"
if errorlevel 1 exit /b 1

echo Compiling installer...
"%ISCC%" /Qp /DMyAppVersion=%APP_VERSION% "%PROJECT_DIR%\installer\StudySpace.iss"
if errorlevel 1 exit /b 1

echo Built: %PROJECT_DIR%\dist\StudySpace_V%APP_VERSION%_Setup.exe
