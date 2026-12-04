@echo off
setlocal EnableExtensions
cd /d "%~dp0"

set "VERSION=%~1"
if not defined VERSION set "VERSION=v4.0.6"
if /i not "%VERSION:~0,1%"=="v" set "VERSION=v%VERSION%"

set "TARGET=%~2"
if not defined TARGET set "TARGET=origin/main"
set "RELEASE_TAG=%VERSION%"

echo === StudySpace release tag ===
echo Version : %VERSION%
echo Target  : %TARGET%
echo.

where git >nul 2>nul
if errorlevel 1 (
    echo [ERROR] git not found in PATH.
    goto :fail
)

git fetch origin --tags --prune
if errorlevel 1 (
    echo [ERROR] git fetch failed.
    goto :fail
)

git rev-parse --verify "%TARGET%" >nul 2>nul
if errorlevel 1 (
    echo [ERROR] Target ref "%TARGET%" was not found.
    goto :fail
)

for /f %%H in ('git rev-parse --short "%TARGET%"') do set "COMMIT=%%H"

set "TAG_EXISTS=0"
git ls-remote --exit-code --tags origin "refs/tags/%VERSION%" >nul 2>nul
if not errorlevel 1 set "TAG_EXISTS=1"

if "%TAG_EXISTS%"=="1" (
    call :verify_existing_tag
    if errorlevel 1 goto :fail
    goto :check_release
)

git rev-parse -q --verify "refs/tags/%VERSION%" >nul 2>nul
if not errorlevel 1 (
    call :verify_local_tag
    if errorlevel 1 goto :fail
    echo Local tag already exists at %COMMIT%; pushing it.
) else (
    git tag "%VERSION%" "%TARGET%"
    if errorlevel 1 (
        echo [ERROR] Could not create tag.
        goto :fail
    )
)

echo.
echo This will push tag %VERSION% to origin and start the release workflow.
set /p "CONFIRM=Continue? [Y/N]: "
if /i not "%CONFIRM%"=="Y" (
    echo Cancelled.
    goto :end
)

git push origin "%VERSION%"
if errorlevel 1 (
    echo [ERROR] git push failed.
    goto :fail
)

:check_release
echo.
echo Checking GitHub release %VERSION% ...
powershell -NoProfile -ExecutionPolicy Bypass -Command "$tag=$env:RELEASE_TAG; $deadline=(Get-Date).AddMinutes(10); $required=@('latest.json','SHA256SUMS.txt','StudySpace-Setup.exe','StudySpace-Update.zip'); while((Get-Date) -lt $deadline){ try { $release=Invoke-RestMethod -Uri ('https://api.github.com/repos/phungbatam/Study_Space/releases/tags/'+$tag) -Headers @{'User-Agent'='StudySpace-release-bat'}; if(-not $release.draft){ $names=@($release.assets | ForEach-Object { $_.name }); $missing=@($required | Where-Object { $names -notcontains $_ }); if($missing.Count -eq 0){ Write-Host ('[OK] Release '+$tag+' is live: '+$release.html_url); exit 0 } else { Write-Host ('Waiting for assets: '+($missing -join ', ')) } } } catch {} Write-Host ('Waiting for release '+$tag+' ...'); Start-Sleep -Seconds 10 }; Write-Host ('[WARN] Timed out waiting for release '+$tag+'.'); exit 2"

if errorlevel 1 (
    echo.
    echo [WARN] Chua xac nhan duoc release %VERSION%.
    echo Actions : https://github.com/phungbatam/Study_Space/actions
    echo Releases: https://github.com/phungbatam/Study_Space/releases
    goto :end
)

echo.
echo [OK] Release %VERSION% da san sang.
echo Releases: https://github.com/phungbatam/Study_Space/releases/tag/%VERSION%
goto :end

:verify_existing_tag
for /f %%H in ('git rev-list -n 1 "%VERSION%"') do set "TAG_SHA=%%H"
for /f %%H in ('git rev-parse "%TARGET%"') do set "TARGET_SHA=%%H"
echo Tag %VERSION% already exists on origin; skipping tag push.
if /i not "%TAG_SHA%"=="%TARGET_SHA%" (
    echo [WARN] Tag points to a different commit than %TARGET%.
    echo [WARN] Existing release tags are never moved or overwritten.
)
exit /b 0

:verify_local_tag
for /f %%H in ('git rev-list -n 1 "%VERSION%"') do set "TAG_SHA=%%H"
for /f %%H in ('git rev-parse "%TARGET%"') do set "TARGET_SHA=%%H"
if /i not "%TAG_SHA%"=="%TARGET_SHA%" (
    echo [ERROR] Local tag %VERSION% already exists and points to another commit.
    echo Delete it first: git tag -d %VERSION%
    exit /b 1
)
exit /b 0

:fail
echo.
echo [FAILED]

:end
echo.
pause
endlocal
