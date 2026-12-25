@echo off
setlocal
cd /d "%~dp0"

where java >nul 2>nul
if errorlevel 1 (
  echo 未找到 Java。请先安装 JDK 17 或更高版本，并确认 java 命令可用。
  pause
  exit /b 1
)

if not exist "target\yuedong-server.jar" (
  echo 正在编译后端，首次运行需要下载依赖，请保持网络畅通...
  if exist "mvnw.cmd" (
    call mvnw.cmd -DskipTests package
  ) else (
    call mvn -DskipTests package
  )
  if errorlevel 1 (
    echo 编译失败。请确认已安装 JDK 17+，并且可以访问 Maven 仓库。
    pause
    exit /b 1
  )
)

echo 跃动后端启动中。
echo 监听地址：0.0.0.0:8080
echo 请让手机和这台电脑连接同一个 Wi-Fi，并在 App 里填写这台电脑的局域网 IP。
java -jar target\yuedong-server.jar
pause
