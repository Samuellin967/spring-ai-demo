package com.sankuai.ai.springaidemo.memory;

import org.springframework.ai.chat.client.ChatClient;

import java.util.ArrayList;
import java.util.List;

/**
 * 对话摘要缓存（对应原文 ConversationSummaryBufferMemory）。
 * 维护"运行摘要 + 最近几轮原文"；当上下文超过 maxChars 时，用 LLM 把旧摘要与最近几轮
 * 合并成新摘要、清空原文，从而压缩历史而非直接丢弃，早期信息以摘要形式保留。
 */
public class SummaryBufferMemory {

    private final ChatClient chatClient;
    private final int maxChars;
    private String summary = "";
    private final List<String> recentTurns = new ArrayList<>();

    public SummaryBufferMemory(ChatClient chatClient, int maxChars) {
        this.chatClient = chatClient;
        this.maxChars = maxChars;
    }

    /** 保存一轮对话；若上下文超长，则把已有内容压缩进摘要 */
    public void save(String user, String assistant) {
        recentTurns.add("Human: " + user + "\nAI: " + assistant);
        if (context().length() > maxChars) {
            summary = summarize(summary, String.join("\n", recentTurns));
            recentTurns.clear();
        }
    }

    /** 当前可用上下文 = 摘要 + 最近几轮原文 */
    public String context() {
        return "摘要: " + summary + "\n最近对话:\n" + String.join("\n", recentTurns);
    }

    private String summarize(String oldSummary, String newTurns) {
        return chatClient.prompt()
                .user(u -> u.text("""
                                请把已有摘要和新增对话合并成一段简洁的中文摘要，保留关键信息（人名、偏好、事实）。
                                已有摘要：{summary}
                                新增对话：{turns}
                                """)
                        .param("summary", oldSummary.isEmpty() ? "（无）" : oldSummary)
                        .param("turns", newTurns))
                .call()
                .content();
    }
}
