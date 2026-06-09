package com.sankuai.ai.springaidemo.web;

import com.sankuai.ai.springaidemo.memory.MemoryDemoService;
import com.sankuai.ai.springaidemo.prompt.PromptDemoService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

@RestController
public class ChatController {

    private final ChatClient chatClient;
    private final PromptDemoService promptDemo;
    private final MemoryDemoService memoryDemo;

    public ChatController(ChatClient chatClient, PromptDemoService promptDemo, MemoryDemoService memoryDemo) {
        this.chatClient = chatClient;
        this.promptDemo = promptDemo;
        this.memoryDemo = memoryDemo;
    }

    /** 同步示例：/chat?type=1..8（1-3 prompt 工程，4-8 对话记忆） */
    @GetMapping(value = "/chat", produces = MediaType.TEXT_PLAIN_VALUE + ";charset=UTF-8")
    public String chat(@RequestParam(defaultValue = "1") int type) {
        return switch (type) {
            case 1 -> promptDemo.example1();
            case 2 -> promptDemo.example2();
            case 3 -> promptDemo.example3();
            case 4 -> memoryDemo.example4();
            case 5 -> memoryDemo.example5();
            case 6 -> memoryDemo.example6();
            case 7 -> memoryDemo.example7();
            case 8 -> memoryDemo.example8();
            default -> "参数错误：type 仅支持 1-8";
        };
    }

    /** 流式示例：/chat/stream?message=... （SSE，逐段返回） */
    @GetMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE + ";charset=UTF-8")
    public Flux<String> chatStream(@RequestParam(defaultValue = "写一首关于杭州西湖的五言绝句") String message,
                                   HttpServletResponse response) {
        // SSE 响应头默认不带 charset，显式声明 UTF-8
        response.setContentType("text/event-stream;charset=UTF-8");
        return chatClient.prompt().user(message).stream().content();
    }
}
