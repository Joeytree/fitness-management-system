#!/usr/bin/env bash
# 安全启动后端：先判端口，再用「副本 jar」运行，避免 mvn package 覆盖正在运行的 jar
set -e
cd "$(dirname "$0")/.."

PORT=8081
if netstat -ano | grep -q ":$PORT .*LISTENING"; then
  echo "端口 $PORT 已被占用，先停止现有实例再启动（不要重复执行启动命令）"
  exit 1
fi

JAR=target/fitness-backend-1.0.0.jar
if [ ! -f "$JAR" ]; then
  echo "jar 不存在，先构建…"
  "D:/IDEA/IntelliJ IDEA Community Edition 2025.2.1/plugins/maven/lib/maven3/bin/mvn.cmd" -q -DskipTests package
fi

RUN_DIR=target/run
mkdir -p "$RUN_DIR"
cp -f "$JAR" "$RUN_DIR/fitness-backend.jar"   # 运行副本：后续构建不会写到它
echo "启动 $RUN_DIR/fitness-backend.jar (port $PORT)"
exec "D:/JavaJDK/bin/java.exe" -jar "$RUN_DIR/fitness-backend.jar" --server.port=$PORT
