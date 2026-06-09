package com.sankuai.ai.springaidemo.prompt;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.stereotype.Service;

/**
 * Prompt 工程示例：翻译润色（example1）、从评价中抽取结构化 JSON（example2 / example3）。
 */
@Service
public class PromptDemoService {

    private final ChatClient chatClient;

    public PromptDemoService(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    public String example1() {
        String customerEmail = """
                嗯呐，我现在可是火冒三丈，我那个搅拌机盖子竟然飞了出去，把我厨房的墙壁都溅上了果汁！
                更糟糕的是，保修条款可不包括清理我厨房的费用。
                伙计，赶紧给我过来！
                """;

        String style = """
                正式普通话
                用一个平静、尊敬、有礼貌的语调
                """;

        long start = System.currentTimeMillis();
        String content = chatClient.prompt()
                .user(u -> u.text("""
                                把由三个反引号分隔的文本翻译成一种 {style} 风格。
                                文本: ```{text}```
                                """)
                        .param("style", style)
                        .param("text", customerEmail))
                .call()
                .content();
        long end = System.currentTimeMillis();
        System.out.println("耗时: " + (end - start) + "ms");
        return content;
    }

    /**
     * 示例 2：从评价中抽取结构化信息，输出 JSON（gift / deliveryDays / priceValue）。
     *
     * prompt 含字面量花括号（JSON 示例、"以 { 开头"等）。Spring AI 的
     * .user(u -> u.text(...).param(...)) 走 StringTemplate 渲染，花括号是它的占位符定界符，
     * 会被当占位符去解析并抛 "The template string is not valid"。
     * 故这里把 prompt 拼成最终字符串、用 UserMessage 直传，绕过模板引擎。
     */
    public String example2() {
        String review = """
                这款吹叶机非常神奇。两天后就到了，正好赶上我妻子的周年纪念礼物。
                它比其他吹叶机稍微贵一点，但我认为它的额外功能是值得的。
                """;

        String prompt = """
                你是信息抽取引擎。从评价中抽取信息，只输出 JSON，不要任何解释文字，不要用 markdown 代码块，直接以 { 开头、以 } 结尾。
                字段：
                gift: 是否作为礼物，"是"/"否"/"未知"
                deliveryDays: 到货天数（整数），没有则 -1
                priceValue: 关于价格或价值的描述，没有则空字符串 ""
                示例输出：{"gift":"未知","deliveryDays":-1,"priceValue":""}
                评价：
                """ + review;

        long start = System.currentTimeMillis();
        String content = chatClient.prompt()
                .messages(new UserMessage(prompt))
                .options(OpenAiChatOptions.builder().temperature(0.0).build())
                .call()
                .content();
        long end = System.currentTimeMillis();
        System.out.println("耗时: " + (end - start) + "ms");
        return content;
    }

    public String example3() {
        String review = """
        充满欢乐趣味的迪士尼，永远是我的最爱！就是人真的太多了……一定要7点前到啊，才能保证你玩的还可以，不至于一直排队。做好攻略，等项目时去看舞台剧，非常精彩！游戏我最喜欢的是加勒比海盗，虽怕不用通行证但异常精彩！吃的也还可以，价格能接受。
        """;

        String prompt = """
                你是信息抽取引擎。从评价中抽取信息，只输出 JSON，不要任何解释文字，不要用 markdown 代码块，直接以 { 开头、以 } 结尾。
                字段：
                feedback: 正负反馈，1=正面，0=负面，-1=中立
                project: 提到的项目，字符串数组
                示例输出：{"feedback":1,"project":["加勒比海盗"]}
                评价：
                """ + review;

        long start = System.currentTimeMillis();
        String content = chatClient.prompt()
                .messages(new UserMessage(prompt))
                .options(OpenAiChatOptions.builder().temperature(0.0).build())
                .call()
                .content();
        long end = System.currentTimeMillis();
        System.out.println("耗时: " + (end - start) + "ms");
        return content;
    }
}
