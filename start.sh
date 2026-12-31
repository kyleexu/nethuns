#!/bin/bash

# Nethuns VPS 部署脚本
# 生产环境由 systemd 的 nethuns.service 运行 jar，本机不要启动后端。

set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT"

echo "=== Nethuns 后端部署 ==="

if [ -f ".env" ]; then
    echo "已检测到 .env"
else
    echo "警告：未找到 .env"
    echo "   1. cp .env.example .env"
    echo "   2. 填入 FUTU_APP_KEY 和 FUTU_PRIVATE_KEY_FILE"
    echo "   公共行情可以不配 Binance 签名密钥"
fi

if [ -z "${FUTU_APP_KEY:-}" ] || [ -z "${FUTU_PRIVATE_KEY_FILE:-}" ]; then
    if [ -f ".env" ]; then
        echo "Futu 配置以 systemd EnvironmentFile 和 .env 为准"
    fi
fi

if ! command -v systemctl >/dev/null 2>&1 || ! systemctl cat nethuns.service >/dev/null 2>&1; then
    echo "当前机器没有 nethuns.service。"
    echo "本机不启动后端，前端继续连 VPS。"
    echo "如需只打包：mvn -pl app -am -DskipTests package"
    exit 1
fi

echo "正在打包 app/target/app-1.0-SNAPSHOT.jar ..."
mvn -q -pl app -am -DskipTests package

echo "正在重启 nethuns.service ..."
sudo systemctl restart nethuns

for i in 1 2 3 4 5 6 7 8 9 10; do
    if curl -fsS http://127.0.0.1:8080/actuator/health; then
        echo
        echo "部署完成"
        exit 0
    fi
    sleep 2
done

echo "健康检查失败"
sudo systemctl status nethuns --no-pager -l | tail -40
exit 1
