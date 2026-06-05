# spring-ai-demo

Spring AI 学习 Demo：用 **Spring Boot 3 + Spring AI 1.0**，通过美团 AIGC 网关的 OpenAI 兼容端点调用 **deepseek-v4-pro**。启动后是一个常驻 Web 服务，提供 `/chat` 接口。

## 技术栈
- JDK 17、Spring Boot 3.4.5、Spring AI 1.0.0（`spring-ai-starter-model-openai`）
- Web 服务（Tomcat），默认端口 `8080`

## 启动
```bash
./run.sh
```
脚本用 JDK 17 构建并启动（见下方「踩坑」），服务常驻在 `http://localhost:8080`，`Ctrl+C` 停止。也可手动：
```bash
export JAVA_HOME="$HOME/.sdkman/candidates/java/17.0.15-amzn"
export MAVEN_SKIP_RC=1
~/.sdkman/candidates/maven/current/bin/mvn -f pom.xml clean package -DskipTests
"$JAVA_HOME/bin/java" -jar target/spring-ai-demo-1.0-SNAPSHOT.jar
```
在 IntelliJ 里：把 Project SDK 设为 17，直接运行 `SpringAiDemoApplication`。

## 接口
| 方法 | 接口 | 说明 |
|------|------|------|
| GET | `/chat?message=...` | 同步问答，返回完整答案 |
| GET | `/chat/stream?message=...` | 流式问答（SSE），逐段返回 |

调用示例：
```bash
# 同步
curl -G http://localhost:8080/chat --data-urlencode "message=用一句话介绍你自己"

# 流式（-N 关闭缓冲，才能看到逐段输出）
curl -N -G http://localhost:8080/chat/stream --data-urlencode "message=写一首关于西湖的五言绝句"
```
浏览器直接访问也行：`http://localhost:8080/chat?message=你好`（中文会自动编码）。

## 关键配置（`application.yml`）
| 配置 | 值 | 说明 |
|------|----|------|
| `base-url` | `https://aigc.sankuai.com` | AIGC 网关 |
| `chat.completions-path` | `/v1/openai/native/chat/completions` | OpenAI 兼容路径 |
| `api-key` | **appid**（非 appkey） | 该端点 `Authorization: Bearer <appid>`；appkey 在此端点不使用 |
| `model` | `deepseek-v4-pro` | 推理模型 |
| `chat.options.max-tokens` | `2048` | **推理模型**会先消耗 token 思考，额度太小会导致正文为空 |

**凭证不入库**：`application.yml` 用 `${AIGC_API_KEY}` 读取，仓库里不含 appid。运行前需提供：
- `./run.sh`：复制 `.env.example` 为 `.env` 并填入 appid（`.env` 已 gitignore），脚本会自动加载。
- IntelliJ：在运行配置的 Environment variables 里加 `AIGC_API_KEY=<你的appid>`。
- 手动：`export AIGC_API_KEY=<你的appid>` 后再启动。

## 启动时自动跑示例（可选）
`ChatDemoRunner` 里有 3 个由浅入深的 `ChatClient` 用法示例（同步 / system+参数 / 流式），默认**关闭**。
想在启动时自动跑一遍看日志：
```bash
"$JAVA_HOME/bin/java" -jar target/spring-ai-demo-1.0-SNAPSHOT.jar --demo.run-on-startup=true
```

## 踩坑
- **必须 JDK 17**：Spring Boot 3 是 Java 17 字节码，用 Java 8 跑会报 `类文件版本 61.0`。
- 本机默认 `java` 是 8，且 `~/.mavenrc` 把 `JAVA_HOME` 固定成 8。直接 `mvn` 会用 8 编译失败，所以构建时加 `MAVEN_SKIP_RC=1` 跳过 `.mavenrc`（`run.sh` 已处理）。
- deepseek-v4-pro 还会返回 `reasoning_content`（思维链），标准 Spring AI `ChatClient.content()` 只取最终 `content`，不含思维链。
