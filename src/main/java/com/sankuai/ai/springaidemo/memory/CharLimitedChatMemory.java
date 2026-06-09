package com.sankuai.ai.springaidemo.memory;

import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 按字符总数裁剪的对话记忆：每次新增消息后，若累计字符超过 maxChars，从最早的消息开始丢弃。
 * 对应原文的 ConversationTokenBufferMemory（这里用字符数演示，生产应改用模型 tokenizer 算 token）。
 */
public class CharLimitedChatMemory implements ChatMemory {

    private final int maxChars;
    private final Map<String, List<Message>> store = new ConcurrentHashMap<>();

    public CharLimitedChatMemory(int maxChars) {
        this.maxChars = maxChars;
    }

    @Override
    public void add(String conversationId, List<Message> messages) {
        List<Message> history = store.computeIfAbsent(conversationId, k -> new ArrayList<>());
        history.addAll(messages);
        while (totalChars(history) > maxChars && history.size() > 1) {
            history.remove(0);
        }
    }

    @Override
    public List<Message> get(String conversationId) {
        return store.getOrDefault(conversationId, List.of());
    }

    @Override
    public void clear(String conversationId) {
        store.remove(conversationId);
    }

    private int totalChars(List<Message> history) {
        return history.stream().mapToInt(m -> m.getText().length()).sum();
    }
}
