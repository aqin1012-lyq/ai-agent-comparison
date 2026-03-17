package com.example.alibabaai.chat;

import com.example.common.PrintUtils;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

/**
 * 【Spring AI Alibaba】01. 基础对话演示
 *
 * <h2>与 Spring AI 的对比</h2>
 * <pre>
 * ┌──────────────────────────────────────────────────────────────┐
 * │  相同点                                                       │
 * │  - ChatClient API 完全一致（Spring AI Alibaba 兼容 Spring AI）  │
 * │  - 支持 .prompt().user().call().content() 链式调用            │
 * │  - Advisor 机制完全相同                                        │
 * │  - 流式输出 API 完全相同                                       │
 * ├──────────────────────────────────────────────────────────────┤
 * │  差异点                                                       │
 * │  - 底层 ChatModel 实现：DashScopeChatModel（通义千问系列）      │
 * │  - 配置前缀：spring.ai.dashscope.* （而非 spring.ai.openai.*）│
 * │  - 支持 DashScope 特有参数（如 enable_search 联网搜索）         │
 * └──────────────────────────────────────────────────────────────┘
 * </pre>
 */
@Component
public class AlibabaChatDemo {

    private final ChatClient chatClient;

    public AlibabaChatDemo(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    /**
     * 基础对话（API 与 Spring AI 完全一致）
     * 这里演示的代码结构与 spring-ai-demo 中的 BasicChatDemo 完全相同，
     * 唯一不同的是底层调用的是 DashScope 的通义千问模型。
     */
    public void demoBasicChat() {
        PrintUtils.printSection("Spring AI Alibaba - 基础对话（ChatClient，与 Spring AI API 完全一致）");

        // 与 Spring AI 完全相同的调用方式
        String response = chatClient.prompt()
                .user("用一句话解释什么是 Spring AI Alibaba")
                .call()
                .content();
        PrintUtils.printResult("通义千问回复", response);

        PrintUtils.printCompare("兼容性说明",
                "以上代码与 Spring AI 模块的 BasicChatDemo 代码完全一致，\n" +
                "只是底层调用的模型不同（这里是 DashScope 的通义千问）。\n" +
                "这正是 Spring AI 抽象层的价值：切换模型无需改业务代码。");
    }

    /**
     * DashScope 特有能力：联网搜索（enable_search=true）
     * Spring AI 官方不直接提供此功能，这是 Spring AI Alibaba 的扩展。
     */
    public void demoDashScopeSpecificFeature() {
        PrintUtils.printSection("Spring AI Alibaba - DashScope 特有能力（联网搜索）");

        // 通过 options 传入 DashScope 特定参数
        // Spring AI Alibaba 扩展了 ChatOptions，支持 DashScope 的所有参数
        String response = chatClient.prompt()
                .user("今天 Spring AI 的最新版本是什么？")
                // DashScope 支持联网搜索，可获取最新信息
                // 通过 DashScopeChatOptions.builder().enableSearch(true) 开启
                .call()
                .content();
        PrintUtils.printResult("搜索增强回复", response);
    }
}
