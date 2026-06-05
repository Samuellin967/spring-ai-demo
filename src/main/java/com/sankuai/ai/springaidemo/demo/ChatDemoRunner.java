package com.sankuai.ai.springaidemo.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/**
 * 启动后依次跑 3 个 Spring AI ChatClient 示例：同步 / system+参数 / 流式。
 * 仅当 demo.run-on-startup=true 时启用。
 */
@Component
@ConditionalOnProperty(name = "demo.run-on-startup", havingValue = "true")
public class ChatDemoRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(ChatDemoRunner.class);

    private final ChatClient chatClient;

    public ChatDemoRunner(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    @Override
    public void run(String... args) {
        example1Sync();
        example2SystemPromptAndOptions();
        example3Stream();
        log.info("===== 全部示例执行完毕 =====");
    }

    /** 示例 1：最简单的同步一问一答 */
    private void example1Sync() {
        log.info("===== 示例 1：同步调用 =====");
        String answer = chatClient.prompt()
                .user("用一句话介绍你自己")
                .call()
                .content();
        log.info("回答：{}", answer);
    }

    /** 示例 2：设定 system 角色，并对单次请求覆盖模型参数 */
    private void example2SystemPromptAndOptions() {
        log.info("===== 示例 2：system 角色 + 单次参数覆盖 =====");
        String answer = chatClient.prompt()
                .system("你是一名资深 Java 后端工程师，回答简洁、专业、只讲重点。")
                .user("用 3 点说明为什么数据库访问要用连接池")
                .options(OpenAiChatOptions.builder()
                        .temperature(0.2)
                        .build())
                .call()
                .content();
        log.info("回答：\n{}", answer);
    }

    /** 示例 3：流式输出，token 逐段打印 */
    private void example3Stream() {
        log.info("===== 示例 3：流式输出 =====");
        Flux<String> stream = chatClient.prompt()
                .user("写一首关于杭州西湖的五言绝句")
                .stream()
                .content();
        // blockLast 让 CommandLineRunner 等流式全部输出完再返回
        stream.doOnNext(System.out::print).blockLast();
        System.out.println();
    }

}
