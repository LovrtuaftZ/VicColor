@echo off
setlocal EnableExtensions
rem Minecraft 1.20.1 has its own wrapper and Java toolchain.
pushd "%~dp0..\fabric\mc-1.20.1" || exit /b 1
if defined VICCOLOR_JAVA17_HOME set "JAVA_HOME=%VICCOLOR_JAVA17_HOME%"
for /f "usebackq tokens=1,* delims==" %%A in ("gradle.properties") do (
    if "%%A"=="mod_version" set "release=%%B"
    if "%%A"=="mod_jar_name" set "modname=%%B"
    if "%%A"=="minecraft_version" set "game=%%B"
    if "%%A"=="mod_loader" set "loader=%%B"
)
call gradlew.bat build %*
set "result=%ERRORLEVEL%"
if not "%result%"=="0" (
    popd
    exit /b %result%
)
set "file=build\libs\%modname%-%game%-%loader%-%release%.jar"
if not exist "%file%" (
    echo Missing "%file%". 1>&2
    popd
    exit /b 1
)
echo Install "%CD%\%file%".
popd
exit /b 0
