@echo off
setlocal EnableExtensions
pushd "%~dp0."
set "PROJECT_DIR=%CD%"
popd

if not defined APP_BUILD_NUMBER set "APP_BUILD_NUMBER=0"
if not defined APP_BUILD_CHANNEL set "APP_BUILD_CHANNEL=stable"
if not defined APP_GIT_COMMIT set "APP_GIT_COMMIT=unknown"

if not defined STUDYSPACE_UPDATE_SIGNING_KEY if not defined APP_SIGNING_KEY (
    echo Update manifest signing key is required. Set STUDYSPACE_UPDATE_SIGNING_KEY.
    exit /b 1
)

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

echo Verifying Maven plugin configuration...
powershell -NoProfile -ExecutionPolicy Bypass -File "%PROJECT_DIR%\scripts\verify-maven-config.ps1" -RepoRoot "%PROJECT_DIR%"
if errorlevel 1 exit /b 1

echo Building jars...
call mvn -q clean package -Dstudyspace.build.number=%APP_BUILD_NUMBER% -Dstudyspace.build.channel=%APP_BUILD_CHANNEL% -Dstudyspace.git.commit=%APP_GIT_COMMIT% -Dstudyspace.install.type=windows-installer
if errorlevel 1 exit /b 1

set "APP_VERSION="
for /f "usebackq tokens=1,* delims==" %%A in ("%PROJECT_DIR%\target\classes\version.properties") do if "%%A"=="version" set "APP_VERSION=%%B"
if not defined APP_VERSION set "APP_VERSION=4.0.3"
if defined STUDYSPACE_VERSION if not "%APP_VERSION%"=="%STUDYSPACE_VERSION%" (
    echo Version mismatch: expected %STUDYSPACE_VERSION%, built %APP_VERSION%.
    exit /b 1
)

if not exist "%PROJECT_DIR%\target\study-manager-updater.jar" (
    echo Updater jar was not built.
    exit /b 1
)

set "STAGE=%PROJECT_DIR%\build\package-input"
set "IMAGE_ROOT=%PROJECT_DIR%\build\app-image"
if exist "%STAGE%" rmdir /s /q "%STAGE%"
mkdir "%STAGE%"
copy /y "%PROJECT_DIR%\target\study-manager.jar" "%STAGE%\study-manager.jar" >nul
if errorlevel 1 exit /b 1
copy /y "%PROJECT_DIR%\target\study-manager-updater.jar" "%STAGE%\updater.jar" >nul
if errorlevel 1 exit /b 1
if exist "%IMAGE_ROOT%" rmdir /s /q "%IMAGE_ROOT%"

echo Creating app image...
"%JPACKAGE%" --type app-image --name StudySpace --app-version %APP_VERSION% --vendor "StudySpace" --input "%STAGE%" --main-jar study-manager.jar --main-class com.studyworkspace.app.Main --icon "%PROJECT_DIR%\src\main\resources\icons\app.ico" --dest "%IMAGE_ROOT%" --java-options "-Dfile.encoding=UTF-8" --java-options "-Dsun.stdout.encoding=UTF-8" --java-options "-Dsun.stderr.encoding=UTF-8"
if errorlevel 1 exit /b 1

echo Adding Java launcher to bundled runtime...
if not exist "%IMAGE_ROOT%\StudySpace\runtime\bin" (
    echo Bundled runtime directory is missing.
    exit /b 1
)
copy /y "%JDK_DIR%\bin\java.exe" "%IMAGE_ROOT%\StudySpace\runtime\bin\java.exe" >nul
if errorlevel 1 (
    echo Bundled java.exe is missing from %JDK_DIR%\bin.
    exit /b 1
)
copy /y "%JDK_DIR%\bin\javaw.exe" "%IMAGE_ROOT%\StudySpace\runtime\bin\javaw.exe" >nul
if errorlevel 1 (
    echo Bundled javaw.exe is missing from %JDK_DIR%\bin.
    exit /b 1
)

echo Signing application executable...
powershell -NoProfile -ExecutionPolicy Bypass -File "%PROJECT_DIR%\scripts\sign-windows.ps1" -Files "%IMAGE_ROOT%\StudySpace\StudySpace.exe"
if errorlevel 1 exit /b 1

echo Compiling installer...
"%ISCC%" /Qp /DMyAppVersion=%APP_VERSION% "%PROJECT_DIR%\installer\StudySpace.iss"
if errorlevel 1 exit /b 1

if not exist "%PROJECT_DIR%\dist" mkdir "%PROJECT_DIR%\dist"
move /y "%PROJECT_DIR%\dist\StudySpace_V%APP_VERSION%_Setup.exe" "%PROJECT_DIR%\dist\StudySpace-Setup.exe" >nul
if errorlevel 1 exit /b 1

echo Signing installer...
powershell -NoProfile -ExecutionPolicy Bypass -File "%PROJECT_DIR%\scripts\sign-windows.ps1" -Files "%PROJECT_DIR%\dist\StudySpace-Setup.exe"
if errorlevel 1 exit /b 1

echo Creating update package and manifest...
powershell -NoProfile -ExecutionPolicy Bypass -File "%PROJECT_DIR%\scripts\create-update-package.ps1" -AppImage "%IMAGE_ROOT%" -Version "%APP_VERSION%" -OutDir "%PROJECT_DIR%\dist"
if errorlevel 1 exit /b 1

echo Signing update manifest...
powershell -NoProfile -ExecutionPolicy Bypass -File "%PROJECT_DIR%\scripts\sign-release.ps1" -Manifest "%PROJECT_DIR%\dist\latest.json" -RepoRoot "%PROJECT_DIR%"
if errorlevel 1 exit /b 1

echo Verifying signed update manifest...
powershell -NoProfile -ExecutionPolicy Bypass -File "%PROJECT_DIR%\scripts\verify-release.ps1" -Manifest "%PROJECT_DIR%\dist\latest.json" -ZipPath "%PROJECT_DIR%\dist\StudySpace-Update.zip" -SetupPath "%PROJECT_DIR%\dist\StudySpace-Setup.exe" -RepoRoot "%PROJECT_DIR%"
if errorlevel 1 exit /b 1

echo Built: %PROJECT_DIR%\dist\StudySpace-Setup.exe
echo Built: %PROJECT_DIR%\dist\StudySpace-Update.zip
echo Built: %PROJECT_DIR%\dist\latest.json
