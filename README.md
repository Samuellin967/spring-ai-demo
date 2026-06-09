# spring-ai-demo

Spring AI 学习 Demo：用 **Spring Boot 3 + Spring AI 1.0**，通过美团 AIGC 网关的 OpenAI 兼容端点调用 **deepseek-v4-pro**。涵盖 prompt 工程与对话记忆两类示例，常驻 Web 服务，按 `/chat?type=N` 触发。

## 技术栈
- JDK 17、Spring Boot 3.4.5、Spring AI 1.0.0（`spring-ai-starter-model-openai`）
- Web 服务（Tomcat），默认端口 `8080`

## 项目结构
```
springaidemo/
├── SpringAiDemoApplication.java
├── config/ChatClientConfig.java       # 由自动装配的 ChatClient.Builder 构建 ChatClient bean
├── web/ChatController.java            # /chat?type=1-8（switch 路由）+ /chat/stream
├── prompt/
│   └── PromptDemoService.java         # prompt 工程示例
└── memory/
    ├── MemoryDemoService.java         # 对话记忆示例
    ├── CharLimitedChatMemory.java     # 按字符裁剪的自定义 ChatMemory
    ├── SummaryBufferMemory.java       # 手写的摘要缓存
    └── SummaryMemoryAdvisor.java      # 摘要记忆的自定义 Advisor
```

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
在 IntelliJ 里：Project SDK 设为 17，运行配置的 Environment variables 加 `AIGC_API_KEY=<你的appid>`，运行 `SpringAiDemoApplication`。

## 接口
| 方法 | 接口 | 说明 |
|------|------|------|
| GET | `/chat?type=N` | 同步触发第 N 个示例（N=1~8），返回结果 |
| GET | `/chat/stream?message=...` | 流式问答（SSE），逐段返回 |

`type` 与示例的对应：

| type | 方法 | 演示内容 |
|------|------|----------|
| 1 | prompt.example1 | 翻译润色：把文本改写成指定风格 |
| 2 | prompt.example2 | 从评价抽取结构化 JSON（强约束 prompt + `UserMessage` 绕模板）|
| 3 | prompt.example3 | 同上，另一条评价（feedback/project）|
| 4 | memory.example4 | 多轮记忆：`MessageWindowChatMemory` + `MessageChatMemoryAdvisor` |
| 5 | memory.example5 | 手动预置历史 + Advisor 注入 |
| 6 | memory.example6 | 按字符裁剪记忆（自定义 `CharLimitedChatMemory`）|
| 7 | memory.example7 | 摘要缓存（手写 `SummaryBufferMemory`）|
| 8 | memory.example8 | 摘要记忆 Advisor（`SummaryMemoryAdvisor`）|

调用示例：
```bash
curl "http://localhost:8080/chat?type=2"
curl -N -G http://localhost:8080/chat/stream --data-urlencode "message=写一首关于西湖的五言绝句"
```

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
- IntelliJ / 手动：设环境变量 `AIGC_API_KEY=<你的appid>`。

## 踩坑
- **必须 JDK 17**：Spring Boot 3 是 Java 17 字节码，用 Java 8 跑会报 `类文件版本 61.0`。
- 本机默认 `java` 是 8、`~/.mavenrc` 把 `JAVA_HOME` 固定成 8。直接 `mvn` 会用 8 编译失败，所以构建加 `MAVEN_SKIP_RC=1` 跳过 `.mavenrc`（`run.sh` 已处理）。
- **prompt 里的字面量 `{}`**（如 JSON 示例）会和 Spring AI 模板引擎（StringTemplate，`{}` 是占位符）冲突、抛 `template string is not valid`。解法：用 `UserMessage` / 纯字符串绕过模板，或用 `.entity()` 结构化输出（见 example2）。
- **SSE 响应默认不带 charset**：`/chat/stream` 直接在浏览器（中文 locale）打开会乱码；controller 里显式 `response.setContentType("text/event-stream;charset=UTF-8")`。数据本身是对的，用 EventSource 消费则始终按 UTF-8。
- deepseek-v4-pro 会返回 `reasoning_content`（思维链），标准 `ChatClient.content()` 只取最终 `content`，不含思维链。
