@echo off
chcp 65001 >nul
setlocal EnableExtensions

rem Build VicColor Fabric MC 26.1.2 from repository root
cd /d "%~dp0\.."

if not exist "gradlew.bat" (
    echo [错误] 未找到 gradlew.bat，请确认仓库根目录正确。
    pause
    exit /b 1
)


if not exist "%JAVA_HOME%\bin\java.exe" (
    echo [错误] 未找到 Java：%JAVA_HOME%\bin\java.exe
    echo 请安装 JDK 25，或先设置 JAVA_HOME 再运行本脚本。
    pause
    exit /b 1
)

echo ========================================
echo  VicColor 26.1.2 Fabric - 编译
echo  JAVA_HOME=%JAVA_HOME%
echo  工作目录=%CD%
echo ========================================
echo.

call gradlew.bat :fabric:mc-26.1.2:build
set "EXIT_CODE=%ERRORLEVEL%"

echo.
if not "%EXIT_CODE%"=="0" (
    echo [失败] gradlew build 退出码 %EXIT_CODE%，请查看上方日志。
    pause
    exit /b %EXIT_CODE%
)

echo [成功] 可安装的 JAR 位于 fabric\mc-26.1.2\build\libs\ ：
for %%F in ("fabric\mc-26.1.2\build\libs\VicColor-*.jar") do (
    echo %%~nxF | findstr /i "sources" >nul
    if errorlevel 1 echo   %%~fF
)
echo.
echo 将上述 JAR 复制到游戏 mods 文件夹即可测试。
pause
exit /b 0
