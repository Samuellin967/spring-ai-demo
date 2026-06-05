#!/usr/bin/env bash
# 构建并运行 Demo。
# 本机默认 java 是 8、且 ~/.mavenrc 固定了 JAVA_HOME 为 8，所以这里显式用 JDK 17 +
# MAVEN_SKIP_RC=1 跳过 .mavenrc，否则会报 "类文件版本 61.0/应为 52.0"。
set -e

export JAVA_HOME="$HOME/.sdkman/candidates/java/17.0.15-amzn"
[ -x "$JAVA_HOME/bin/java" ] || export JAVA_HOME="$HOME/.sdkman/candidates/java/current"
export MAVEN_SKIP_RC=1

MVN="$HOME/.sdkman/candidates/maven/current/bin/mvn"
DIR="$(cd "$(dirname "$0")" && pwd)"

# 本地凭证（.env 不入库），提供 AIGC_API_KEY
if [ -f "$DIR/.env" ]; then source "$DIR/.env"; fi

"$MVN" -f "$DIR/pom.xml" -B clean package -DskipTests

echo ">>> 服务将启动在 http://localhost:8080"
echo ">>> 同步: curl -G http://localhost:8080/chat --data-urlencode \"message=你好\""
echo ">>> 流式: curl -N -G http://localhost:8080/chat/stream --data-urlencode \"message=写首诗\""
"$JAVA_HOME/bin/java" -jar "$DIR"/target/spring-ai-demo-1.0-SNAPSHOT.jar
