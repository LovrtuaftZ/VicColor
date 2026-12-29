@echo off
setlocal EnableExtensions
rem Resolve a per-project JDK without changing the caller's environment.
pushd "%~dp0.." || exit /b 1
if not exist "gradlew.bat" (
    echo Missing Gradle wrapper at the repository root. 1>&2
    popd
    exit /b 1
)
set "module=fabric\mc-26.1.2"
for /f "usebackq tokens=1,* delims==" %%A in ("%module%\gradle.properties") do (
    if "%%A"=="mod_jar_name" set "modname=%%B"
    if "%%A"=="minecraft_version" set "game=%%B"
    if "%%A"=="mod_loader" set "loader=%%B"
    if "%%A"=="mod_version" set "release=%%B"
)
rem Use the existing optional local workspace. Keep paths out of the public project.
set "project_jdk="
for /f "tokens=2 delims=:" %%P in ('chcp') do set "saved_page=%%P"
chcp 65001 >nul
set "local_props=..\粒子模组-local\gradle\local-overrides.properties"
if exist "%local_props%" (
    for /f "usebackq tokens=1,* delims==" %%K in ("%local_props%") do (
        if "%%K"=="org.gradle.java.home" set "project_jdk=%%L"
    )
)
if defined saved_page chcp %saved_page% >nul
if defined project_jdk set "project_jdk=%project_jdk:\\=\%"
if defined project_jdk if exist "%project_jdk%\bin\javac.exe" set "JAVA_HOME=%project_jdk%"
if defined VICCOLOR_JAVA_HOME set "JAVA_HOME=%VICCOLOR_JAVA_HOME%"
echo Building VicColor for Fabric %game% with JDK 25.
call gradlew.bat :fabric:mc-26.1.2:build :common:test %*
set "result=%ERRORLEVEL%"
if not "%result%"=="0" (
    echo Build failed. Check the Gradle output and JDK 25 installation. 1>&2
    popd
    exit /b %result%
)
set "file=%module%\build\libs\%modname%-%game%-%loader%-%release%.jar"
if not exist "%file%" (
    echo Could not find "%file%". 1>&2
    popd
    exit /b 1
)
echo Install "%file%" from the repository root.
popd
exit /b 0
