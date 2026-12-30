@echo off
setlocal
chcp 65001 >nul

where gradle >nul 2>nul
if errorlevel 1 (
    echo [错误] 未找到 gradle 命令。
    echo 请用 Android Studio 打开本项目构建，或安装 Gradle 8.9 后重试。
    pause
    exit /b 1
)

if not defined ANDROID_HOME (
    echo [错误] 未设置 ANDROID_HOME。
    echo 请先安装 Android Studio 并配置 Android SDK。
    pause
    exit /b 1
)

call gradle :app:assembleDebug
if errorlevel 1 (
    echo [错误] 构建失败，请查看上方日志。
    pause
    exit /b 1
)

echo.
echo 构建成功，APK 位于:
echo app\build\outputs\apk\debug\app-debug.apk
pause
