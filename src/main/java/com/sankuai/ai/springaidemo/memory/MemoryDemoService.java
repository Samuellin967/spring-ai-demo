package com.sankuai.ai.springaidemo.memory;

import java.util.stream.Collectors;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Service;

/**
 * 对话记忆示例：滑窗（example4）、手动预置（example5）、按字符裁剪（example6）、
 * 摘要缓存 service（example7）、摘要 Advisor（example8）。
 */
@Service
public class MemoryDemoService {

    private final ChatClient chatClient;

    public MemoryDemoService(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    /**
     * 示例 4：多轮对话记忆。用 MessageWindowChatMemory（最多 100 条）+ MessageChatMemoryAdvisor
     * 按 conversationId 保存对话历史，让模型在后续轮次记得之前说过的内容：
     * 先说"我是 lx"，中间问"1+1"，最后再问"我叫什么名字"，模型仍能答出 lx。
     */
    public String example4() {
        ChatMemory memory = MessageWindowChatMemory.builder().maxMessages(100).build();

        MessageChatMemoryAdvisor advisor = MessageChatMemoryAdvisor.builder(memory).build();

        String conversationId = "pipilu";

        long start = System.currentTimeMillis();
        String r1 = chatClient.prompt()
                .advisors(a -> a.advisors(advisor)
                        .param(ChatMemory.CONVERSATION_ID, conversationId))
                .user("你好我是lx")
                .call()
                .content();

        String r2 = chatClient.prompt()
                .advisors(a -> a.advisors(advisor)
                        .param(ChatMemory.CONVERSATION_ID, conversationId))
                .user("1+1等于多少？")
                .call()
                .content();

        String r3 = chatClient.prompt()
                .advisors(a -> a.advisors(advisor)
                        .param(ChatMemory.CONVERSATION_ID, conversationId))
                .user("我叫什么名字？")
                .call()
                .content();

        long end = System.currentTimeMillis();
        System.out.println("耗时: " + (end - start) + "ms");
        return "r1: " + r1 + ", r2: " + r2 + ", r3: " + r3;
    }

    /**
     * 示例 5：手动预置历史 + 通过 Advisor 注入（对应 LangChain4j 的 memory.add(...)）。
     * 用 ChatMemory.add(conversationId, message) 按会话 ID 塞入历史消息（UserMessage / AssistantMessage），
     * 再用 MessageChatMemoryAdvisor 把这段历史注入本次请求：这里预置了"我叫皮皮鲁 / 我叫鲁西西"，
     * 之后直接问名字，模型基于预置上下文仍能答出。
     */
    public String example5() {
        ChatMemory memory = MessageWindowChatMemory.builder().maxMessages(20).build();
        String conversationId = "pipilu";

        // 手动往 memory 预置历史
        memory.add(conversationId, new UserMessage("你好，我叫皮皮鲁"));
        memory.add(conversationId, new AssistantMessage("你好啊，我叫鲁西西"));
        memory.add(conversationId, new UserMessage("很高兴和你成为朋友！"));
        memory.add(conversationId, new AssistantMessage("是的，让我们一起去冒险吧！"));

        MessageChatMemoryAdvisor advisor = MessageChatMemoryAdvisor.builder(memory).build();

        long start = System.currentTimeMillis();
        String content = chatClient.prompt()
                .advisors(a -> a.advisors(advisor)
                        .param(ChatMemory.CONVERSATION_ID, conversationId))
                .user("我叫什么名字？你的名字又是什么？")
                .call()
                .content();
        long end = System.currentTimeMillis();
        System.out.println("耗时: " + (end - start) + "ms");
        return content;
    }

    /**
     * 示例 6：按长度裁剪的对话记忆（对应原文 ConversationTokenBufferMemory）。
     * 内置 MessageWindowChatMemory 按"消息条数"裁剪；要按 token/字符 裁剪需自定义 ChatMemory，
     * 见 CharLimitedChatMemory（演示用字符数，生产应换成模型 tokenizer 算 token）。
     * 预置多轮历史、超过字符上限后最早的消息被丢弃，模型只记得未被裁掉的近期内容。
     */
    public String example6() {
        ChatMemory memory = new CharLimitedChatMemory(25);   // 字符上限，演示用
        String cid = "demo6";
        memory.add(cid, new UserMessage("我叫皮皮鲁"));
        memory.add(cid, new AssistantMessage("你好皮皮鲁"));
        memory.add(cid, new UserMessage("我最喜欢蓝色"));
        memory.add(cid, new AssistantMessage("好的"));
        memory.add(cid, new UserMessage("我的猫叫咪咪"));
        memory.add(cid, new AssistantMessage("咪咪真可爱"));

        // 超过 25 字符后，最早的"我叫皮皮鲁/蓝色"已被裁掉，只剩最近几条
        String retained = memory.get(cid).stream()
                .map(m -> m.getText())
                .collect(Collectors.joining(" | "));

        MessageChatMemoryAdvisor advisor = MessageChatMemoryAdvisor.builder(memory).build();
        String answer = chatClient.prompt()
                .advisors(a -> a.advisors(advisor).param(ChatMemory.CONVERSATION_ID, cid))
                .user("我叫什么名字？我的猫叫什么？")
                .call()
                .content();

        return "裁剪后保留的历史: [" + retained + "]\n模型回答: " + answer;
    }

    /**
     * 示例 7：对话摘要缓存（对应原文 ConversationSummaryBufferMemory）。
     * 与 example6 的"直接裁剪丢弃"不同：上下文超长时用 LLM 把旧对话压缩成摘要，
     * 早期信息以摘要形式保留、不会完全丢失。逻辑见 SummaryBufferMemory。
     */
    public String example7() {
        SummaryBufferMemory memory = new SummaryBufferMemory(chatClient, 80);  // 演示用小阈值
        memory.save("我叫皮皮鲁，是个作家", "你好皮皮鲁，很高兴认识你");
        memory.save("我最喜欢蓝色", "蓝色很沉静好看");
        memory.save("我养了一只猫叫咪咪", "咪咪一定很可爱");
        memory.save("我住在杭州", "杭州是个好地方");   // 累计超长，前面几轮被压成摘要
        memory.save("我在写一本新小说", "期待你的作品"); // 摘要后的新一轮，留在“最近对话”
        return memory.context();
    }

    /**
     * 示例 8：用自定义 Advisor 实现摘要记忆（example7 的"框架原生"版）。
     * 把 SummaryMemoryAdvisor 挂到 chatClient 上，多轮对话自动注入"摘要+最近"上下文、超长自动压缩；
     * 调用方只管 .advisors(...)，不像 example7 那样手动拼上下文。
     */
    public String example8() {
        // 用共享 chatClient 做摘要：它本身不挂这个 advisor，不会递归
        SummaryMemoryAdvisor advisor = new SummaryMemoryAdvisor(chatClient, 120);
        String cid = "demo8";
        chat8(advisor, cid, "我叫皮皮鲁，是个作家");
        chat8(advisor, cid, "我最喜欢蓝色");
        chat8(advisor, cid, "我养了一只猫叫咪咪");
        chat8(advisor, cid, "我住在杭州");
        return chat8(advisor, cid, "你还记得我叫什么、养了什么宠物吗？");
    }

    private String chat8(SummaryMemoryAdvisor advisor, String cid, String msg) {
        return chatClient.prompt()
                .advisors(a -> a.advisors(advisor).param(ChatMemory.CONVERSATION_ID, cid))
                .user(msg)
                .call()
                .content();
    }
}
