@echo off
chcp 65001 >nul
setlocal EnableExtensions

cd /d "%~dp0\..\fabric\mc-1.20.1"

if not exist "gradlew.bat" (
    echo [错误] 未找到 fabric\mc-1.20.1\gradlew.bat
    pause
    exit /b 1
)

echo ========================================
echo  VicColor 1.20.1 Fabric - 编译
echo  工作目录=%CD%
echo ========================================
echo.

call gradlew.bat build
set "EXIT_CODE=%ERRORLEVEL%"

echo.
if not "%EXIT_CODE%"=="0" (
    echo [失败] gradlew build 退出码 %EXIT_CODE%
    pause
    exit /b %EXIT_CODE%
)

echo [成功] JAR 位于 build\libs\
for %%F in ("build\libs\VicColor-*.jar") do (
    echo %%~nxF | findstr /i "sources" >nul
    if errorlevel 1 echo   %%~fF
)
pause
exit /b 0
