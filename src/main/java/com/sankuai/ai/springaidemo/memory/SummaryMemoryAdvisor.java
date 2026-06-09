package com.sankuai.ai.springaidemo.memory;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.AdvisorChain;
import org.springframework.ai.chat.client.advisor.api.BaseAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 自定义 Advisor：对话摘要记忆。请求前把"摘要+最近对话"作为 SystemMessage 注入，请求后把
 * 本轮追加进缓冲，缓冲超长时用 LLM 压成摘要。挂到 ChatClient 上即自动生效，调用方无需手动拼上下文。
 *
 * 摘要用独立的 summarizer ChatClient 发起，且不给它挂本 advisor，避免"摘要请求又触发本 advisor"的递归。
 */
public class SummaryMemoryAdvisor implements BaseAdvisor {

    private static final String PENDING_USER = "summaryAdvisor.pendingUser";

    private final ChatClient summarizer;
    private final int maxChars;

    private final Map<String, String> summaryByCid = new ConcurrentHashMap<>();
    private final Map<String, List<String>> recentByCid = new ConcurrentHashMap<>();

    public SummaryMemoryAdvisor(ChatClient summarizer, int maxChars) {
        this.summarizer = summarizer;
        this.maxChars = maxChars;
    }

    @Override
    public ChatClientRequest before(ChatClientRequest request, AdvisorChain chain) {
        String cid = conversationId(request.context());
        String userText = request.prompt().getUserMessage().getText();

        // 把本轮用户输入暂存进 context，供 after 取用（context 会从 request 透传到 response）
        ChatClientRequest.Builder builder = request.mutate().context(PENDING_USER, userText);

        String memory = buildContext(cid);
        if (!memory.isBlank()) {
            List<Message> messages = new ArrayList<>();
            messages.add(new SystemMessage("以下是之前对话的记忆，回答时参考：\n" + memory));
            messages.addAll(request.prompt().getInstructions());
            builder.prompt(new Prompt(messages, request.prompt().getOptions()));
        }
        return builder.build();
    }

    @Override
    public ChatClientResponse after(ChatClientResponse response, AdvisorChain chain) {
        if (response.chatResponse() == null || response.chatResponse().getResult() == null) {
            return response;
        }
        String cid = conversationId(response.context());
        String userText = (String) response.context().getOrDefault(PENDING_USER, "");
        String assistantText = response.chatResponse().getResult().getOutput().getText();

        recentByCid.computeIfAbsent(cid, k -> new ArrayList<>())
                .add("Human: " + userText + "\nAI: " + assistantText);

        if (buildContext(cid).length() > maxChars) {
            String merged = summarize(summaryByCid.getOrDefault(cid, ""),
                    String.join("\n", recentByCid.get(cid)));
            summaryByCid.put(cid, merged);
            recentByCid.get(cid).clear();
        }
        return response;
    }

    @Override
    public int getOrder() {
        return 0;
    }

    private String conversationId(Map<String, Object> context) {
        Object cid = context.get(ChatMemory.CONVERSATION_ID);
        return cid != null ? cid.toString() : "default";
    }

    private String buildContext(String cid) {
        String summary = summaryByCid.getOrDefault(cid, "");
        List<String> recent = recentByCid.getOrDefault(cid, List.of());
        if (summary.isEmpty() && recent.isEmpty()) {
            return "";
        }
        return "摘要: " + summary + "\n最近对话:\n" + String.join("\n", recent);
    }

    private String summarize(String oldSummary, String newTurns) {
        return summarizer.prompt()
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
