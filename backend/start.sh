#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
if ! command -v java >/dev/null 2>&1; then
  echo "未找到 Java。请先安装 JDK 17 或更高版本。"
  exit 1
fi
if [ ! -f target/yuedong-server.jar ]; then
  echo "正在编译后端..."
  if [ -x ./mvnw ]; then
    ./mvnw -DskipTests package
  else
    mvn -DskipTests package
  fi
fi
echo "跃动后端启动中，监听 0.0.0.0:${YUEDONG_PORT:-8080}"
exec java -jar target/yuedong-server.jar
