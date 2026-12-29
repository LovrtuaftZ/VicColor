@echo off
setlocal EnableExtensions
rem Minecraft 1.20.1 has its own wrapper and Java toolchain.
pushd "%~dp0..\forge\mc-1.20.1" || exit /b 1
if defined VICCOLOR_JAVA17_HOME set "JAVA_HOME=%VICCOLOR_JAVA17_HOME%"
for /f "usebackq tokens=1,* delims==" %%A in ("gradle.properties") do (
    if "%%A"=="mod_version" set "release=%%B"
    if "%%A"=="mod_id" set "mod_id=%%B"
)
call gradlew.bat build %*
set "result=%ERRORLEVEL%"
if not "%result%"=="0" (
    popd
    exit /b %result%
)
set "file=build\libs\%mod_id%-%release%-all.jar"
if not exist "%file%" (
    echo Missing "%file%". 1>&2
    popd
    exit /b 1
)
echo Install "%CD%\%file%".
popd
exit /b 0
